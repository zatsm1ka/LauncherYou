package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.app.ActivityOptions;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.Log;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

/** The home screen of the phone. */
public final class HomeActivity extends Activity implements Store.Listener {
    private static final int BIND = 1, CONFIGURE = 2, PICK = 3;

    private Store store;
    private AppWidgetHost host;
    private AppWidgetManager widgets;
    private final SparseArray<AppWidgetHostView> views = new SparseArray<>();
    private HomeView home;
    private String state = "", look = "";
    /** The widget that is being added, over the system dialogs. */
    private int pending = -1;
    private int left, right, bottom;
    private boolean away, resumed, reclaiming;
    /** The home button or a swipe home has brought the screen back, without asking where the icon is. */
    private boolean homeKey;
    private Gesture gesture;
    /** Exact quantized center of out_XX_YY so Launch card stays locked to the closing window. */
    float aimX = .5f, aimY = .5f;
    private Object backCallback;
    private long sentAt;
    private final Runnable reclaimRun = this::reclaim;

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        SwipeService.front(null);
        if (home != null) home.spin(false);
        if (next != null) {
            forget();
            lastLaunch = 0;
            lastKey = "";
            if (home != null) home.calm();
        } else if (abortUntil > 0 && android.os.SystemClock.uptimeMillis() < abortUntil && !isFinishing() && !isDestroyed()) {
            reclaiming = true;
            reclaim();
            later.removeCallbacks(reclaimRun);
            later.postDelayed(reclaimRun, 90);
        }
    }

    private void reclaim() {
        if (resumed || isFinishing() || isDestroyed() || abortUntil == 0 || android.os.SystemClock.uptimeMillis() >= abortUntil) {
            reclaiming = false;
            abortUntil = 0;
            return;
        }
        Intent back = homely
                ? new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                : new Intent(this, HomeActivity.class).putExtra("guest", true);
        back.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        try {
            startActivity(back, ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle());
        } catch (RuntimeException e) {
            reclaiming = false;
            Log.i("LauncherYou", "reclaim", e);
        }
    }

    void abortLaunch() {
        boolean hadNext = next != null;
        long now = android.os.SystemClock.uptimeMillis();
        forget();
        lastLaunch = 0;
        lastKey = "";
        if (!hadNext && (resumed && home != null && home.launching() || sentAt > 0 && now - sentAt < 900)) {
            abortUntil = now + 1500;
        }
        if (home != null && home.launching()) {
            if (home.drawer.open > 0 && !home.stays()) home.openDrawer(false);
            home.comeBack(null, false);
        }
    }

    /** Weak phones show 60 pictures a second to other apps than their own, also when the screen can do more. */
    private void frames() {
        android.view.WindowManager.LayoutParams p = getWindow().getAttributes();
        Cfg cfg = Cfg.load(this);
        // a phone that is at its limit has more time for every picture at the usual rate
        float best = cfg.fastest && !Cfg.light(this, cfg) ? best(this) : 0;
        if (p.preferredRefreshRate == best) return;
        p.preferredRefreshRate = best;
        getWindow().setAttributes(p);
    }

    /** @return 0 when the screen has only one rate */
    static float best(Activity a) {
        android.view.Display d = a.getWindowManager().getDefaultDisplay();
        android.view.Display.Mode now = d.getMode();
        float best = 0, least = 1000;
        for (android.view.Display.Mode m : d.getSupportedModes()) {
            if (m.getPhysicalWidth() != now.getPhysicalWidth() || m.getPhysicalHeight() != now.getPhysicalHeight()) continue;
            best = Math.max(best, m.getRefreshRate());
            least = Math.min(least, m.getRefreshRate());
        }
        return best - least < 5 ? 0 : best;
    }

    /** From a swipe at the lower edge, while this screen is in front. */
    void up() {
        if (next != null || home.launching()) {
            abortLaunch();
            return;
        }
        if (home.drawer.open == 0) home.openDrawer(true);
        else home.home();
    }

    /** The charger was put in. @return false when this screen is not in front */
    static boolean charged(int level) {
        HomeActivity a = alive.get();
        if (a == null || !a.resumed || a.home == null) return false;
        ChargeView.show(a.home, level);
        return true;
    }
    private int blurred = -1;
    /** The screen that is alive now, for a picture of it in a preset. */
    private static java.lang.ref.WeakReference<HomeActivity> alive = new java.lang.ref.WeakReference<>(null);
    /** Android started it as the home of the phone. It stays one even after another launcher was made the main one. */
    private boolean homely;

    /** Above another main launcher this screen must be an ordinary window: from a home screen the phone opens no recent apps. */
    static void plain() {
        HomeActivity a = alive.get();
        if (a != null && a.homely && !a.isFinishing() && !a.isDestroyed()) a.finishAndRemoveTask();
    }

    /** @return true when the window is of the wrong kind now and another one comes instead */
    private boolean wrong() {
        if (homely && SwipeService.guest()) {
            finishAndRemoveTask();
            SwipeService.open();
            return true;
        }
        // and back: the main one again, the phone starts it anew as its home
        if (!homely && getIntent() != null && getIntent().getBooleanExtra("guest", false) && WelcomeActivity.main(this)) {
            finishAndRemoveTask();
            return true;
        }
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) SwipeService.calm();
        return super.dispatchTouchEvent(e);
    }

    /** A widget another app asks to put here. */
    static LauncherApps.PinItemRequest pin;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Spring.pace = Log.isLoggable("LauncherSlow", Log.VERBOSE) ? 8 : 1;
        homely = getIntent() != null && getIntent().hasCategory(Intent.CATEGORY_HOME);
        gesture = Gesture.of(getIntent());
        // the screen of the other kind is of no use any more, see SwipeService.open()
        HomeActivity old = alive.get();
        if (old != null && old != this && old.homely != homely && !old.isFinishing() && !old.isDestroyed()) old.finishAndRemoveTask();
        store = Store.get(this);
        widgets = AppWidgetManager.getInstance(this);
        host = new Hosted.Host(this, 1024);
        if (b != null) pending = b.getInt("pending", -1);
        store.listener = this;
        alive = new java.lang.ref.WeakReference<>(this);
        // a tablet is held as one likes
        if (!Cfg.wide(this)) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        show();
        if (Build.VERSION.SDK_INT >= 33) {
            android.window.OnBackInvokedCallback cb = this::onBackPressed;
            backCallback = cb;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("pending", pending);
    }

    /** The power saver may switch turbo on and off. */
    private final android.content.BroadcastReceiver saver = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) { if (!state.equals(state())) show(); }
    };

    /** Asked on every way home, so it only compares numbers. */
    private String lookState() { return Look.hash(this) + " " + Cfg.load(this).turbo + " " + store.changes + " " + Cfg.version; }

    private String state() {
        Configuration c = getResources().getConfiguration();
        return lookState() + " " + c.orientation + " " + c.screenWidthDp + "x" + c.screenHeightDp;
    }

    private void show() {
        setRequestedOrientation(Cfg.wide(this) ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        state = state();
        look = lookState();
        Cfg cfg = Cfg.load(this);
        store.reflow(cfg.grid());
        for (int i = 0; i < views.size(); i++) {
            ViewGroup p = (ViewGroup) views.valueAt(i).getParent();
            if (p != null) p.removeView(views.valueAt(i));
        }
        home = new HomeView(this, cfg);
        home.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = in.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
                left = sys.left;
                right = sys.right;
                bottom = sys.bottom;
                home.insets(left, sys.top, right, bottom);
            } else {
                int low = in.getSystemWindowInsetBottom();
                // this much is the keyboard: it must not move the screen under the drawer
                if (low < 120 * getResources().getDisplayMetrics().density) bottom = low;
                left = in.getSystemWindowInsetLeft();
                right = in.getSystemWindowInsetRight();
                home.insets(left, in.getSystemWindowInsetTop(), right, bottom);
            }
            return in;
        });
        setContentView(home);
        if (!cfg.turbo && cfg.open != Fly.WINDOW) melt();
        frames();
        if (resumed) home.spin(true);
        // after the content: the theme is read there and would switch the strip under the buttons on again
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        home.bars();
        home.requestApplyInsets();
    }

    @Override
    protected void onStart() {
        super.onStart();
        store.awake(true);
        Dots.changed = () -> { if (home != null) home.dots(); };
        if (home != null && Cfg.load(this).dots) home.dots();
        if (!Dots.bound) Dots.wake(this);
        registerReceiver(saver, new android.content.IntentFilter(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
        later.removeCallbacks(deaf);
        // the way home comes first, news of the widgets half a second later
        if (!hears) {
            if (away) later.postDelayed(hear, 500);
            else hear.run();
        }
    }

    private final android.os.Handler later = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean hears;
    private final Runnable hear = () -> {
        hears = true;
        try {
            host.startListening();
        } catch (RuntimeException e) {
            // too many widgets at once for one message: they will come with their next update
            Log.w("LauncherYou", "widgets", e);
        }
    };
    /** Not at once: who only looks into an app for a moment would wait for all widgets again. */
    private final Runnable deaf = this::deaf;

    private void deaf() {
        if (!hears) return;
        hears = false;
        // another screen has taken over and listens itself
        if (alive.get() != this) return;
        try {
            host.stopListening();
        } catch (RuntimeException e) {
            Log.w("LauncherYou", "widgets", e);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        away = true;
        if (abortUntil > 0 && android.os.SystemClock.uptimeMillis() < abortUntil && !isFinishing() && !isDestroyed()) {
            reclaiming = true;
            reclaim();
        }
        forget();
        swiped = false;
        unregisterReceiver(saver);
        home.rest();
        // the rest belongs to the new screen already
        if (alive.get() != this) return;
        store.awake(false);
        Dots.changed = null;
        later.removeCallbacks(hear);
        later.postDelayed(deaf, 20000);
    }

    @Override
    protected void onResume() {
        super.onResume();
        later.removeCallbacks(reclaimRun);
        if (wrong()) return;
        if (reclaiming) {
            reclaiming = false;
            abortUntil = 0;
            sentAt = 0;
            gesture = null;
            homeKey = false;
            away = false;
            resumed = true;
            SwipeService.front(this);
            home.spin(true);
            lastLaunch = 0;
            lastKey = "";
            return;
        }
        abortUntil = 0;
        sentAt = 0;
        if (!state.equals(state())) {
            if (!look.equals(lookState())) store.rescan();
            show();
        }
        // also when the app has not covered the screen yet: a quick press on home turns the movement back
        swiped = gesture != null;
        boolean taken = Build.VERSION.SDK_INT >= 33 && (away || homeKey)
                || SwipeService.phone(this) && (homeKey || away);
        // a new start is already asked for: the screen does not come back in between
        if (home.getWidth() > 0 && next == null && (away || home.launching() || gesture != null)) home.comeBack(gesture, taken);
        gesture = null;
        homeKey = false;
        resumed = true;
        away = false;
        SwipeService.front(this);
        home.spin(true);
        lastLaunch = 0;
        lastKey = "";
        shownAt = android.os.SystemClock.uptimeMillis();
        if (WelcomeActivity.waits(this)) startActivity(new Intent(this, WelcomeActivity.class));
        LauncherApps.PinItemRequest r = pin;
        pin = null;
        AppWidgetProviderInfo info = r == null || !r.isValid() ? null : r.getAppWidgetProviderInfo(this);
        if (info != null) {
            asked = r;
            home.post(() -> bind(info.provider, info.getProfile()));
        }
    }

    /** The request behind the widget that is being added now. */
    private LauncherApps.PinItemRequest asked;

    /** Can this phone blur what is behind a window? Weak ones often switch it off. */
    boolean blurs() { return Build.VERSION.SDK_INT >= 31 && getWindowManager().isCrossWindowBlurEnabled(); }

    void blur(float v) {
        if (!blurs()) return;
        int r = Math.round(Math.min(1, v / .4f) * 4) * 16;
        if (r == blurred) return;
        blurred = r;
        android.view.WindowManager.LayoutParams p = getWindow().getAttributes();
        p.setBlurBehindRadius(r);
        if (r > 0) p.flags |= android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        else p.flags &= ~android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        getWindow().setAttributes(p);
    }

    /** A small picture of the first page, for the preset. */
    static Bitmap snapshot() {
        HomeActivity a = alive.get();
        return a == null || a.home == null ? null : a.home.snapshot();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (Build.VERSION.SDK_INT >= 33 && backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback) backCallback);
            backCallback = null;
        }
        later.removeCallbacksAndMessages(null);
        deaf();
        if (store.listener == this) store.listener = null;
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        setRequestedOrientation(Cfg.wide(this) ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if (!look.equals(lookState())) store.rescan();
        if (!state.equals(state())) show();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (reclaiming) return;
        gesture = Gesture.of(i);
        if (gesture != null) {
            if (next != null) {
                forget();
                lastLaunch = 0;
                lastKey = "";
            }
            // answered when the screen is ready
            if (resumed) {
                swiped = true;
                shownAt = android.os.SystemClock.uptimeMillis();
                home.comeBack(gesture, false);
                gesture = null;
            }
            return;
        }
        homeKey = away || home.launching();
        // some phones send "home" twice for one swipe: the second one must not throw the menu or the page away
        if (!homeKey && next == null && android.os.SystemClock.uptimeMillis() - shownAt < 450) return;
        if (next != null || (resumed && home.launching())) {
            abortLaunch();
            return;
        }
        forget();
        // only a press on the home button while the screen is already here
        if (!home.launching() && (hasWindowFocus() || home.drawer.open > 0)) home.home();
    }

    @Override
    public void onBackPressed() {
        if (next != null || (resumed && home.launching())) abortLaunch();
        else home.back();
    }

    @Override
    public void onApps(boolean all) {
        if (home.getChildCount() == 0) return;
        // the first start fills the screen, a removed app leaves it
        if (home.count() != store.items.size()) home.build();
        home.apps();
    }

    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // --- Apps

    private long lastLaunch, shownAt, readyAt, abortUntil;
    private String lastKey = "";

    void launch(App app, View from) {
        // only a double tap on the same app is dropped; switching to another app counts quickly
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastLaunch < (app.key.equals(lastKey) ? 350 : 90)) return;
        lastLaunch = now;
        lastKey = app.key;
        abortUntil = 0;
        Cfg cfg = Cfg.load(this);
        boolean turbo = cfg.turbo;
        final Rect r = new Rect();
        if (from != null) {
            int[] at = new int[2];
            from.getLocationOnScreen(at);
            RectF in = from instanceof Cell ? ((Cell) from).icon(app.key) : new RectF(0, 0, from.getWidth(), from.getHeight());
            r.set(at[0] + (int) in.left, at[1] + (int) in.top, at[0] + (int) in.right, at[1] + (int) in.bottom);
        }
        if (!turbo) home.launch(app, home.drawer.open > .5f, from);
        // while the last app is still leaving the system would show the next one without any movement
        long guard = turbo || shownAt == 0 ? 0 : Math.max(0, shownAt + (swiped ? 280 : SwipeService.phone(this) ? 260 : 180) - now);
        // the picture goes ahead: once the app is there many phones stop the launcher at once. By now it covers the screen,
        // earlier it would hang there unfinished
        long flyWait = !turbo && !r.isEmpty() && cfg.open != Fly.WINDOW
                ? Math.round((Cfg.light(this, cfg) ? 450 : 560) * cfg.opening() * Spring.pace) : 0;
        long wait = Math.max(guard, flyWait);
        readyAt = now + flyWait;
        forget();
        if (wait == 0) go(app, r, turbo);
        else {
            next = () -> {
                next = null;
                go(app, r, turbo);
            };
            home.postDelayed(next, wait);
        }
    }

    /** The start that waits for the last window to leave. Only a press on home calls it off. */
    private Runnable next;
    /** The system is still flying a window here after a swipe. */
    private boolean swiped;

    /** A start that has not been sent yet. */
    boolean waiting() { return next != null; }

    /** @return false when nothing waits: the app is already on its way or here */
    boolean callOff() {
        if (next == null) return false;
        forget();
        lastLaunch = 0;
        lastKey = "";
        return true;
    }

    private void forget() {
        if (next != null) home.removeCallbacks(next);
        next = null;
    }

    /** The window has landed: a waiting start goes as soon as its card is ready. */
    void landed() {
        swiped = false;
        shownAt = 0;
        if (next == null) return;
        long left = Math.max(16, readyAt - android.os.SystemClock.uptimeMillis());
        home.removeCallbacks(next);
        // the system needs a moment to put its own things away
        home.postDelayed(next, left);
    }

    float animScale() {
        try {
            float s = android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.TRANSITION_ANIMATION_SCALE, 1f);
            return Math.max(0f, Math.min(10f, s));
        } catch (RuntimeException e) {
            return 1f;
        }
    }

    private static final int COLS = 11, ROWS = 15;

    /** The next closing window only melts away: the launcher draws the way into the icon itself. */
    void melt() { getWindow().setWindowAnimations(R.style.FlyWindow); }

    /** The next closing window goes to this point of the screen. Android takes the movement from the style of our window. */
    void aim(float x, float y) {
        int cx = Math.max(0, Math.min(COLS - 1, Math.round((x - .06f) / .88f * (COLS - 1)))), cy = Math.max(0, Math.min(ROWS - 1, Math.round((y - .06f) / .88f * (ROWS - 1))));
        aimX = .06f + .88f * cx / (COLS - 1);
        aimY = .06f + .88f * cy / (ROWS - 1);
        android.content.res.TypedArray all = getResources().obtainTypedArray(R.array.windows);
        getWindow().setWindowAnimations(all.getResourceId(cy * COLS + cx, R.style.HomeWindow));
        all.recycle();
    }

    private void go(App app, Rect r, boolean turbo) {
        ActivityOptions how;
        Cfg cfg = Cfg.load(this);
        if (turbo) {
            how = ActivityOptions.makeCustomAnimation(this, 0, 0);
        } else if (r.isEmpty()) {
            how = ActivityOptions.makeCustomAnimation(this, R.anim.app_in, R.anim.hold);
        } else if (cfg.open != Fly.WINDOW) {
            // the picture of the launcher covers the screen already, the window appears on it in place.
            // Not a custom animation: since Android 13 the system refuses those for other apps
            how = ActivityOptions.makeScaleUpAnimation(home, 0, 0, home.getWidth(), home.getHeight());
        } else {
            // the window itself grows out of the icon, in its own proportions
            int[] me = new int[2];
            home.getLocationOnScreen(me);
            if (home.getWidth() > home.getHeight()) {
                int wide = Math.round(r.height() * home.getWidth() / (float) Math.max(1, home.getHeight()));
                how = ActivityOptions.makeScaleUpAnimation(home, r.centerX() - wide / 2 - me[0], r.top - me[1], wide, r.height());
            } else {
                int tall = Math.round(r.width() * home.getHeight() / (float) Math.max(1, home.getWidth()));
                how = ActivityOptions.makeScaleUpAnimation(home, r.left - me[0], r.centerY() - tall / 2 - me[1], r.width(), tall);
            }
        }
        try {
            ((LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE)).startMainActivity(app.name, app.user, r.isEmpty() ? null : r, how.toBundle());
            sentAt = android.os.SystemClock.uptimeMillis();
            store.used(app);
        } catch (RuntimeException e) {
            Log.w("LauncherYou", "launch " + app.key, e);
            home.rest();
            home.calm();
            say(Str.s(R.string.no_open_) + app.label + Str.s(R.string.quote));
            store.rescan();
        }
    }

    void info(App app) {
        abortUntil = 0;
        try {
            ((LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE)).startAppDetailsActivity(app.name, app.user, null, null);
        } catch (RuntimeException e) {
            say(Str.s(R.string.no_info));
        }
    }

    /** Out of the menu; it can be brought back in the settings. */
    void hide(App app) {
        Fix f = Fix.load(this, app.key);
        f.hidden = true;
        f.save(this, app.key);
        store.rescan();
        say(Str.s(R.string.hidden_now));
    }

    void share(App app) {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, app.own + "\nhttps://play.google.com/store/apps/details?id=" + app.name.getPackageName());
        start(Intent.createChooser(i, app.label), -1);
    }

    /** A screen of the phone; some phones do not have the first one. */
    void open(Intent i, Intent other) {
        abortUntil = 0;
        try {
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException e) {
            if (other != null) start(other, -1);
            else say(Str.s(R.string.not_here));
        }
    }

    /** When the menu is gone: it should not be in the picture. */
    void shot() {
        if (Build.VERSION.SDK_INT < 28 || !LockService.ready()) say(Str.s(R.string.turn_on_lock));
        else home.postDelayed(LockService::shot, 420);
    }

    void fix(App app) { start(new Intent(this, FixActivity.class).putExtra("key", app.key), -1); }

    /** The screen of a menu folder. @param key an app for a new one */
    void shelf(int n, String key) { start(new Intent(this, ShelvesActivity.class).putExtra("n", n).putExtra("key", key), -1); }

    void fixed(boolean on) {
        Cfg.prefs(this).edit().putBoolean("fixed", on).apply();
        show();
        say(Str.s(on ? R.string.fixed_now : R.string.unfixed_now));
    }

    void fixedHint() { say(Str.s(R.string.fixed_hint)); }

    void copy(String s) {
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("LauncherYou", s));
        say(Str.s(R.string.copied_) + s);
    }

    /** Two taps switch the screen off. */
    void lock() {
        if (!LockService.lock()) say(Str.s(R.string.turn_on_lock));
    }

    static final int NOTHING = 0, LOCK = 1, SHADE = 2, TILES = 3, MENU = 4, FIND = 5, SETUP = 6, APP = 7;

    /** What a gesture does. @param key where the chosen app is kept */
    void act(int what, String key) {
        switch (what) {
            case LOCK: lock(); break;
            case SHADE: bar("expandNotificationsPanel"); break;
            case TILES: bar("expandSettingsPanel"); break;
            case MENU: home.openDrawer(true); break;
            case FIND:
                home.openDrawer(true);
                home.postDelayed(() -> home.drawer.keyboard(true), 260);
                break;
            case SETUP: settings(); break;
            case APP:
                App app = store.byKey.get(Cfg.word(Cfg.prefs(this), key));
                if (app != null) launch(app, null);
                else say(Str.s(R.string.a_lost));
                break;
        }
    }

    /** Quick actions of an app, on top of its menu. Only the main launcher may see them. */
    void shortcuts(App app, MenuView to) {
        LauncherApps all = (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        try {
            if (!all.hasShortcutHostPermission()) return;
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery().setPackage(app.name.getPackageName()).setActivity(app.name)
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
            java.util.List<android.content.pm.ShortcutInfo> list = all.getShortcuts(q, app.user);
            if (list == null) return;
            java.util.Collections.sort(list, (a, b) -> a.isDeclaredInManifest() != b.isDeclaredInManifest() ? a.isDeclaredInManifest() ? -1 : 1 : Integer.compare(a.getRank(), b.getRank()));
            int n = 0;
            for (android.content.pm.ShortcutInfo s : list) {
                if (!s.isEnabled() || s.getShortLabel() == null || n++ == 4) continue;
                to.add(all.getShortcutIconDrawable(s, 0), String.valueOf(s.getShortLabel()), () -> {
                    abortUntil = 0;
                    try {
                        all.startShortcut(s, null, null);
                    } catch (RuntimeException e) {
                        say(Str.s(R.string.no_open_) + s.getShortLabel() + Str.s(R.string.quote));
                    }
                });
            }
            if (n > 0) to.line();
        } catch (RuntimeException e) {
            Log.i("LauncherYou", "shortcuts " + app.key, e);
        }
    }

    /** Came with the phone: without root it can not really be removed, and the phone may need it. */
    boolean system(App app) {
        try {
            for (android.content.pm.LauncherActivityInfo i : ((LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE)).getActivityList(app.name.getPackageName(), app.user))
                if ((i.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0) return true;
        } catch (RuntimeException e) {
            Log.i("LauncherYou", "system " + app.key, e);
        }
        return false;
    }

    void uninstall(App app) {
        abortUntil = 0;
        start(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.name.getPackageName(), null)).putExtra(Intent.EXTRA_USER, app.user), -1);
    }

    private boolean start(Intent i, int code) {
        abortUntil = 0;
        try {
            if (code < 0) startActivity(i);
            else startActivityForResult(i, code);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w("LauncherYou", "start " + i, e);
            say(Str.s(R.string.not_here));
            return false;
        }
    }

    void wallpaper() { start(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), Str.s(R.string.wallpaper)), -1); }

    void settings() { start(new Intent(this, SettingsActivity.class), -1); }

    /** The notification shade. There is no public call for it, so on some systems nothing happens. */
    private void bar(String what) {
        try {
            Object bar = getSystemService("statusbar");
            Class.forName("android.app.StatusBarManager").getMethod(what).invoke(bar);
        } catch (Exception e) {
            Log.i("LauncherYou", "shade", e);
        }
    }

    // --- Widgets

    void pickWidget() { start(new Intent(this, WidgetsActivity.class), PICK); }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == PICK) {
            if (result == RESULT_OK && data != null) bind(data.getParcelableExtra("provider"), data.getParcelableExtra("user"));
            else asked = null;
        } else if (pending >= 0) {
            if (code == BIND && result == RESULT_OK) configure();
            else if (code == CONFIGURE && result == RESULT_OK) place();
            else {
                host.deleteAppWidgetId(pending);
                pending = -1;
                asked = null;
            }
        }
    }

    private void bind(ComponentName provider, UserHandle user) {
        if (provider == null) return;
        pending = host.allocateAppWidgetId();
        if (widgets.bindAppWidgetIdIfAllowed(pending, user, provider, null)) {
            configure();
            return;
        }
        Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, user);
        if (!start(i, BIND)) {
            host.deleteAppWidgetId(pending);
            pending = -1;
        }
    }

    private void configure() {
        AppWidgetProviderInfo info = widgets.getAppWidgetInfo(pending);
        boolean later = info != null && Build.VERSION.SDK_INT >= 28 && (info.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0;
        if (info == null || info.configure == null || later) {
            place();
            return;
        }
        try {
            Bundle how = null;
            if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions o = ActivityOptions.makeBasic();
                o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                how = o.toBundle();
            }
            host.startAppWidgetConfigureActivityForResult(this, pending, 0, CONFIGURE, how);
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w("LauncherYou", "configure", e);
            place();
        }
    }

    private void place() {
        if (home.getChildCount() == 0 || home.getWidth() == 0) {
            home.post(this::place);
            return;
        }
        int id = pending;
        if (id < 0) return;
        pending = -1;
        AppWidgetProviderInfo info = widgets.getAppWidgetInfo(id);
        if (info == null) {
            host.deleteAppWidgetId(id);
            say(Str.s(R.string.widget_failed));
            return;
        }
        Grid grid = Cfg.load(this).grid();
        PageView page = home.pageView(home.page());
        int gap = 2 * Math.round(5 * getResources().getDisplayMetrics().density);
        int w = units((info.minWidth + gap) / page.unitX(), 2 * grid.cols, grid.half), h = units((info.minHeight + gap) / page.unitY(), 2 * grid.rows, grid.half);
        long serial = ((UserManager) getSystemService(USER_SERVICE)).getSerialNumberForUser(info.getProfile());
        Item i = Item.widget(App.key(serial, info.provider), String.valueOf(info.loadLabel(getPackageManager())), id, w, h);
        if (!grid.place(store.items, i, home.page())) {
            host.deleteAppWidgetId(id);
            say(Str.s(R.string.no_room_widget));
            return;
        }
        store.save();
        if (asked != null) {
            Bundle b = new Bundle();
            b.putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            try {
                asked.accept(b);
            } catch (RuntimeException e) {
                Log.i("LauncherYou", "pin", e);
            }
            asked = null;
        }
        home.build();
        home.goTo(i.page);
        home.post(() -> home.startResize(i));
    }

    private static int units(float v, int max, boolean half) {
        int n = (int) Math.ceil(v - .15f);
        if (!half) n = (n + 1) / 2 * 2;
        return Math.max(2, Math.min(max, n));
    }

    /** The view of a widget: made once, moved between pages as it is. */
    View widget(Item i) {
        AppWidgetHostView v = views.get(i.widgetId);
        if (v == null) {
            AppWidgetProviderInfo info = widgets.getAppWidgetInfo(i.widgetId);
            if (info == null) info = again(i);
            if (info == null) {
                TextView t = home.ui.text(i.label + Str.s(R.string.widget_gone), 14, home.ui.p.text2, false);
                t.setGravity(Gravity.CENTER);
                t.setBackground(home.ui.shape(home.ui.p.card, 24));
                t.setText(i.label + Str.s(R.string.widget_back));
                t.setOnClickListener(x -> {
                    ComponentName n = provider(i);
                    store.items.remove(i);
                    store.save();
                    home.build();
                    bind(n, android.os.Process.myUserHandle());
                });
                return t;
            }
            try {
                v = host.createView(getApplicationContext(), i.widgetId, info);
            } catch (RuntimeException e) {
                Log.w("LauncherYou", "widget " + i.key, e);
                return home.ui.text(i.label, 14, home.ui.p.text2, false);
            }
            v.setPadding(0, 0, 0, 0);
            final AppWidgetProviderInfo mine = info;
            if (v instanceof Hosted) ((Hosted) v).watch((bad, asked) -> broken(i, mine, bad, asked));
            views.put(i.widgetId, v);
        }
        if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
        v.setVisibility(View.VISIBLE);
        home.post(() -> sized(i));
        return v;
    }

    /** Widgets that were made in the second way already. */
    private final java.util.Set<Integer> second = new java.util.HashSet<>();

    /** A widget can not be shown. The first time it is made again inside our window: some need its theme. Later only when asked. */
    private void broken(Item i, AppWidgetProviderInfo info, Hosted bad, boolean asked) {
        if (views.get(i.widgetId) != bad || isDestroyed() || !asked && !second.add(i.widgetId)) return;
        Log.w("LauncherYou", "widget can not be shown: " + i.key + (asked ? ", asked again" : ""));
        ViewGroup p = (ViewGroup) bad.getParent();
        AppWidgetHostView v;
        try {
            v = host.createView(new android.view.ContextThemeWrapper(this, Build.VERSION.SDK_INT >= 29 ? android.R.style.Theme_DeviceDefault_DayNight : android.R.style.Theme_DeviceDefault), i.widgetId, info);
        } catch (RuntimeException e) {
            Log.w("LauncherYou", "widget " + i.key, e);
            return;
        }
        v.setPadding(0, 0, 0, 0);
        if (v instanceof Hosted) ((Hosted) v).watch((b, a) -> broken(i, info, b, a));
        views.put(i.widgetId, v);
        if (p != null) {
            int at = p.indexOfChild(bad);
            p.removeView(bad);
            v.setTag(i);
            p.addView(v, at);
        }
        home.post(() -> sized(i));
    }

    /** Tells the widget how much room it has now. */
    void sized(Item i) {
        AppWidgetHostView v = views.get(i.widgetId);
        if (v == null || v.getWidth() == 0) return;
        float dp = getResources().getDisplayMetrics().density;
        int w = Math.round(v.getWidth() / dp), h = Math.round(v.getHeight() / dp);
        v.updateAppWidgetSize(null, w, h, w, h);
    }

    private static ComponentName provider(Item i) {
        String[] p = i.key.split("/", 3);
        return p.length < 3 ? null : new ComponentName(p[1], p[2]);
    }

    /** A widget from a preset whose number is gone gets a new one. */
    private AppWidgetProviderInfo again(Item i) {
        ComponentName n = provider(i);
        if (n == null) return null;
        int id = host.allocateAppWidgetId();
        try {
            if (widgets.bindAppWidgetIdIfAllowed(id, n)) {
                AppWidgetProviderInfo info = widgets.getAppWidgetInfo(id);
                if (info != null) {
                    i.widgetId = id;
                    store.save();
                    return info;
                }
            }
        } catch (RuntimeException e) {
            Log.i("LauncherYou", "widget again", e);
        }
        host.deleteAppWidgetId(id);
        return null;
    }

    void forget(Item i) {
        views.remove(i.widgetId);
        if (Preset.uses(this, i.widgetId)) return;
        host.deleteAppWidgetId(i.widgetId);
    }
}

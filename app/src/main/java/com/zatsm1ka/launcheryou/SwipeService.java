package com.zatsm1ka.launcheryou;

import android.accessibilityservice.AccessibilityService;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * "Back", "home" and "recent apps" by swipes from the edges, for phones that leave only buttons to other launchers (Xiaomi, Tecno, Infinix).
 * It asks for no events and cannot read the screen: it only gets touches on its own narrow strips.
 */
public final class SwipeService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static final int LEFT = 0, RIGHT = 1, LOW = 2;
    private static SwipeService on;
    /** The launcher, while it is in front. */
    private static java.lang.ref.WeakReference<HomeActivity> front = new java.lang.ref.WeakReference<>(null);

    private static final int SCREEN = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;

    private WindowManager windows;
    private final Strip[] strips = new Strip[3];
    /** The main launcher of the phone that hands over to this one; empty when it does not. */
    private String host = "";
    private Hint hint;
    private ChargeView charge;

    static boolean ready() { return on != null; }

    /** The phone goes home by its own swipe now, not by a button or by ours. */
    static boolean phone(Context c) { return Build.VERSION.SDK_INT >= 29 && android.provider.Settings.Secure.getInt(c.getContentResolver(), "navigation_mode", 0) == 2 || (on == null || !on.host.isEmpty()) && bare(c); }

    /** The launcher that opens with the home button, when it is not this one. */
    static String other(Context c) {
        android.content.pm.ResolveInfo r = c.getPackageManager().resolveActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0);
        String s = r == null || r.activityInfo == null ? "" : r.activityInfo.packageName;
        // "android" is the question which one to take
        return s.equals(c.getPackageName()) || s.equals("android") ? "" : s;
    }

    /** May this app put the buttons of a Xiaomi away? Android gives this right only through a computer. */
    static boolean secure(Context c) { return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == android.content.pm.PackageManager.PERMISSION_GRANTED; }

    /** Puts the buttons away while the swipes work, and brings them back when they stop: nobody is left without a way home. */
    private void buttons(boolean stop) {
        // with the phone's own swipes its setting belongs to the phone
        if (!secure(this) || !host.isEmpty()) return;
        boolean want = Cfg.prefs(this).getBoolean("nobar", false), away = want && !stop;
        if (!want && !Cfg.state(this).getBoolean("barless", false) || away == bare(this)) return;
        try {
            android.provider.Settings.Global.putInt(getContentResolver(), "force_fsg_nav_bar", away ? 1 : 0);
            Cfg.state(this).edit().putBoolean("barless", away).apply();
        } catch (RuntimeException e) {
            Log.i("LauncherYou", "buttons", e);
        }
    }

    /** With the phone's own swipes the service hears of one app only, its main launcher, and of one thing only: that it has come to the front. */
    private void listen() {
        host = Cfg.load(this).relay ? other(this) : "";
        android.accessibilityservice.AccessibilityServiceInfo i = getServiceInfo();
        if (i == null) return;
        i.eventTypes = host.isEmpty() ? 0 : AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        i.packageNames = new String[]{host.isEmpty() ? getPackageName() : host};
        i.notificationTimeout = 0;
        setServiceInfo(i);
    }

    /** Xiaomi with the buttons put away. */
    static boolean bare(Context c) { return android.provider.Settings.Global.getInt(c.getContentResolver(), "force_fsg_nav_bar", 0) != 0; }

    static void front(HomeActivity a) {
        front = new java.lang.ref.WeakReference<>(a);
        if (on == null) return;
        // another main launcher, or the phone has brought its buttons back
        if (a != null) {
            if (Cfg.load(a).relay && !other(a).equals(on.host)) {
                on.listen();
                on.lay();
            }
            on.buttons(false);
        }
        // the buttons may have been put away or brought back meanwhile
        if (!java.util.Arrays.equals(on.laid, on.bar())) on.lay();
        else on.sides();
    }

    /** The line of the charger over any app. */
    static void charged(int level) {
        SwipeService s = on;
        if (s == null || s.charge != null) return;
        s.charge = ChargeView.make(s, level, () -> {
            s.drop(s.charge);
            s.charge = null;
        });
        if (!s.add(s.charge, s.over())) s.charge = null;
    }

    @Override
    protected void onServiceConnected() {
        on = this;
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        Cfg.prefs(this).registerOnSharedPreferenceChangeListener(this);
        listen();
        buttons(false);
        lay();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (key != null && !key.startsWith("edge") && !key.equals("relay") && !key.equals("nobar")) return;
        // nobody says who of the listeners hears it first
        Cfg.version++;
        listen();
        buttons(false);
        lay();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (windows != null) lay();
    }

    /** The swipe home has brought the main launcher: this one takes its place at once. */
    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (Log.isLoggable("LauncherRelay", Log.VERBOSE)) Log.v("LauncherRelay", "ours: " + (front.get() != null) + " " + e);
        if (host.isEmpty() || e.getPackageName() == null || !host.contentEquals(e.getPackageName())) return;
        // a part of its screen has gone, that says nothing
        if (Build.VERSION.SDK_INT >= 28 && (e.getContentChangeTypes() & GONE) != 0) return;
        calm();
        // the recent apps of Xiaomi and others live in the same app: they stay
        String what = (e.getClassName() + " " + e.getText() + " " + e.getContentDescription()).toLowerCase(java.util.Locale.ROOT);
        if (what.matches("(?s).*(recent|overview|taskview|недавн|останні|dialog|popup|toast).*")) return;
        if (front.get() == null) open();
        // the end of the swipe sometimes puts the main launcher on top once more
        late.postDelayed(again, 400);
        late.postDelayed(again, 1000);
    }

    /** AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED */
    private static final int GONE = 0x20;

    private final android.os.Handler late = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable again = () -> { if (front.get() == null) open(); };

    /** The screen is touched: whatever opens now, the user has opened it. */
    static void calm() { if (on != null) on.late.removeCallbacks(on.again); }

    /** Another launcher is the main one and hands over to this one. */
    static boolean guest() { return on != null && Cfg.load(on).relay && !other(on).isEmpty(); }

    static void open() {
        if (on == null) return;
        HomeActivity.plain();
        try {
            on.startActivity(new android.content.Intent(on, HomeActivity.class).putExtra("guest", true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (RuntimeException x) {
            Log.i("LauncherYou", "relay", x);
        }
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        if (on == this) on = null;
        late.removeCallbacks(again);
        buttons(true);
        if (windows != null) {
            Cfg.prefs(this).unregisterOnSharedPreferenceChangeListener(this);
            for (int i = 0; i < 3; i++) {
                drop(strips[i]);
                strips[i] = null;
            }
            drop(hint);
            drop(charge);
        }
        super.onDestroy();
    }

    // --- Windows

    private boolean add(View v, WindowManager.LayoutParams p) {
        try {
            windows.addView(v, p);
            return true;
        } catch (RuntimeException e) {
            Log.w("LauncherYou", "strip", e);
            return false;
        }
    }

    private void drop(View v) {
        if (v == null || !v.isAttachedToWindow() && v.getParent() == null) return;
        try {
            windows.removeViewImmediate(v);
        } catch (RuntimeException e) {
            Log.i("LauncherYou", "strip", e);
        }
    }

    private static WindowManager.LayoutParams window(int w, int h, int more) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | more, PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 28) p.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30 ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return p;
    }

    /** A window over everything that lets all touches through. */
    private WindowManager.LayoutParams over() {
        WindowManager.LayoutParams p = window(-1, -1, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        if (Build.VERSION.SDK_INT >= 30) p.setFitInsetsTypes(0);
        return p;
    }

    /** Left, right and lower side of the bar with the buttons; 0 where it is not or only a thin line is left. */
    private int[] bar() {
        int[] o = new int[3];
        if (bare(this)) return o;
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets i = windows.getMaximumWindowMetrics().getWindowInsets().getInsets(android.view.WindowInsets.Type.navigationBars());
            o[LEFT] = i.left;
            o[RIGHT] = i.right;
            o[LOW] = i.bottom;
        } else {
            android.view.Display d = windows.getDefaultDisplay();
            android.graphics.Point all = new android.graphics.Point(), free = new android.graphics.Point();
            d.getRealSize(all);
            d.getSize(free);
            if (all.x > free.x) o[d.getRotation() == android.view.Surface.ROTATION_270 ? LEFT : RIGHT] = all.x - free.x;
            int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android"), high = id == 0 ? 0 : getResources().getDimensionPixelSize(id);
            // the rest may be a cutout
            if (all.y - free.y >= high) o[LOW] = high;
        }
        float dp = getResources().getDisplayMetrics().density;
        for (int i = 0; i < 3; i++) if (o[i] < 30 * dp) o[i] = 0;
        return o;
    }

    private int[] laid;

    /** The system puts these strips over the buttons, so they are moved above them here. Without buttons they reach the edge. */
    private void lay() {
        laid = bar();
        Cfg c = Cfg.load(this);
        float dp = getResources().getDisplayMetrics().density;
        int wide = Math.round(c.edgeSize * dp);
        int tall = Build.VERSION.SDK_INT >= 30 ? windows.getMaximumWindowMetrics().getBounds().height() : getResources().getDisplayMetrics().heightPixels;
        for (int i = 0; i < 3; i++) {
            drop(strips[i]);
            strips[i] = null;
            if (!host.isEmpty() || (i == LOW ? !c.edgeHome : !c.edgeBack)) continue;
            WindowManager.LayoutParams p = i == LOW ? window(-1, wide, SCREEN) : window(wide, tall * 6 / 10, SCREEN);
            if (Build.VERSION.SDK_INT >= 30) p.setFitInsetsTypes(0);
            p.gravity = i == LOW ? Gravity.BOTTOM : Gravity.BOTTOM | (i == LEFT ? Gravity.LEFT : Gravity.RIGHT);
            if (i == LOW) p.y = laid[LOW];
            else p.x = laid[i];
            // the upper part stays free: menus of apps are there
            if (i != LOW) p.y = laid[LOW] + tall / 12;
            strips[i] = new Strip(this, i);
            if (!add(strips[i], p)) strips[i] = null;
        }
        sides();
    }

    /** On the home screen the pages are turned from the very edge. */
    private void sides() {
        boolean home = front.get() != null;
        for (int i = 0; i < 2; i++) if (strips[i] != null) strips[i].setVisibility(home ? View.GONE : View.VISIBLE);
    }

    private void act(int what, View v) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
        HomeActivity a = front.get();
        if (what == GLOBAL_ACTION_HOME && a != null) a.up();
        else performGlobalAction(what);
    }

    private Hint hint() {
        if (hint == null || hint.gone) {
            hint = new Hint(this);
            if (!add(hint, over())) hint.gone = true;
        }
        return hint;
    }

    // --- Touches

    @SuppressLint("ViewConstructor")
    private final class Strip extends View {
        private final int side;
        private final float dp = getResources().getDisplayMetrics().density;
        private float x, y, stillX, stillY;
        private boolean done, shown;
        private long since;
        private final Runnable still = this::still;

        Strip(Context c, int side) {
            super(c);
            this.side = side;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private float way(MotionEvent e) { return side == LEFT ? e.getRawX() - x : side == RIGHT ? x - e.getRawX() : y - e.getRawY(); }

        /** The finger went up and waits there: the recent apps. */
        private void still() {
            if (done) return;
            done = true;
            act(GLOBAL_ACTION_RECENTS, this);
            hint().leave(true);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float go = way(e) / dp;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x = stillX = e.getRawX();
                    y = stillY = e.getRawY();
                    since = e.getEventTime();
                    done = shown = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (done) break;
                    if (!shown && go > 6) {
                        shown = true;
                        hint().begin(side);
                    }
                    if (shown) hint().move(e.getRawX(), e.getRawY(), go / (side == LOW ? 90 : 44));
                    if (side != LOW) break;
                    if (Math.hypot(e.getRawX() - stillX, e.getRawY() - stillY) < 9 * dp) break;
                    stillX = e.getRawX();
                    stillY = e.getRawY();
                    removeCallbacks(still);
                    if (go > 70) postDelayed(still, 260);
                    break;
                case MotionEvent.ACTION_UP: {
                    removeCallbacks(still);
                    if (done) break;
                    float fast = go / Math.max(1, e.getEventTime() - since);
                    boolean yes;
                    if (side == LOW) {
                        yes = go > 60 || go > 22 && fast > .35f;
                        if (yes) act(GLOBAL_ACTION_HOME, this);
                    } else {
                        yes = Math.abs(e.getRawY() - y) < Math.max(40, go * 1.7f) * dp && (go > 40 || go > 18 && fast > .3f);
                        if (yes) act(GLOBAL_ACTION_BACK, this);
                    }
                    if (shown) hint().leave(yes);
                    break;
                }
                case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(still);
                    if (shown && !done) hint().leave(false);
                    break;
            }
            return true;
        }
    }

    /** What the finger does: a drop with an arrow comes out of the side, a pill rises from below. */
    @SuppressLint("ViewConstructor")
    private final class Hint extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float dp = getResources().getDisplayMetrics().density;
        private final Pal p = Look.pal(getContext());
        private int side;
        private float x, y, pull;
        private final int[] me = new int[2];
        boolean gone;
        private final Spring back = new Spring(.24f, 1, 0, v -> {
            pull = v;
            invalidate();
        });

        Hint(Context c) { super(c); }

        void begin(int side) {
            back.stop();
            this.side = side;
            pull = 0;
        }

        void move(float x, float y, float pull) {
            this.x = x;
            this.y = y;
            // the further, the harder
            this.pull = pull <= 0 ? 0 : pull < 1 ? pull : 1 + (1 - 1 / (1 + (pull - 1) * .5f)) * .5f;
            invalidate();
        }

        void leave(boolean yes) {
            back.value = pull;
            back.to(0, 0, () -> {
                gone = true;
                drop(this);
            });
        }

        @Override
        protected void onDraw(Canvas c) {
            if (pull <= 0) return;
            getLocationOnScreen(me);
            float w = getWidth(), h = getHeight(), y = this.y - me[1], k = Math.min(1, pull);
            boolean on = pull >= .9f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Art.fade(on ? p.primary : p.card, Math.round(245 * Math.min(1, k * 1.6f))));
            if (side == LOW) {
                int lowBar = laid != null ? laid[LOW] : 0;
                float wide = (70 + 46 * k) * dp, high = (6 + 6 * k) * dp, up = h - lowBar - 16 * dp - 54 * dp * pull;
                c.drawRoundRect(w / 2 - wide / 2, up - high / 2, w / 2 + wide / 2, up + high / 2, high, high, paint);
                return;
            }
            float out = 34 * dp * pull, tall = (52 + 26 * k) * dp, s = side == LEFT ? 1 : -1, x0 = side == LEFT ? 0 : w;
            path.rewind();
            path.moveTo(x0, y - tall);
            path.cubicTo(x0, y - tall * .45f, x0 + s * out, y - tall * .5f, x0 + s * out, y);
            path.cubicTo(x0 + s * out, y + tall * .5f, x0, y + tall * .45f, x0, y + tall);
            path.close();
            c.drawPath(path, paint);
            // the arrow points outside
            float a = 5.5f * dp * k, cx = x0 + s * out * .52f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(2.6f * dp);
            paint.setColor(Art.fade(on ? p.onPrimary : p.primary, Math.round(255 * k)));
            path.rewind();
            path.moveTo(cx + s * a * .5f, y - a);
            path.lineTo(cx - s * a * .5f, y);
            path.lineTo(cx + s * a * .5f, y + a);
            c.drawPath(path, paint);
        }
    }
}

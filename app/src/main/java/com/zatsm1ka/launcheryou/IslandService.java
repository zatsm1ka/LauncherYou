package com.zatsm1ka.launcheryou;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/** Keeps the island above all apps. It asks for no events and cannot read the screen: it only has its own small window. */
public final class IslandService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener, Island.Host {
    private static IslandService on;

    private WindowManager windows;
    private WindowManager.LayoutParams at;
    private Island island;

    static boolean ready() { return on != null; }

    /** @return false when there is no island to show it */
    static boolean charged(final int level) {
        IslandService s = on;
        if (s == null || s.island == null || !Cfg.load(s).islandCharge) return false;
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            s.later.post(() -> charged(level));
            return true;
        }
        s.island.charge(level);
        return true;
    }

    /** A new notification; its text is shown once and forgotten. Nothing is shown on the lock screen. */
    static void note(final String title, final String words, final Drawable icon, final PendingIntent tap) {
        IslandService s = on;
        if (s == null || s.island == null || ((KeyguardManager) s.getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked()) return;
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            s.later.post(() -> note(title, words, icon, tap));
            return;
        }
        s.island.note(title, words, icon, tap);
    }

    @Override
    protected void onServiceConnected() {
        on = this;
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        Cfg.prefs(this).registerOnSharedPreferenceChangeListener(this);
        build();
        Dots.wake(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (key != null && !key.startsWith("island") && !key.equals("turbo")) return;
        // nobody says who of the listeners hears it first
        Cfg.version++;
        build();
    }

    /** Access to notifications has just been given: now the player can be seen. */
    static void again() { if (on != null) on.build(); }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (windows != null) build();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {}

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        if (on == this) on = null;
        if (windows != null) Cfg.prefs(this).unregisterOnSharedPreferenceChangeListener(this);
        drop();
        super.onDestroy();
    }

    private void drop() {
        Music.stop();
        if (island != null) try {
            windows.removeViewImmediate(island);
        } catch (RuntimeException e) {
            Log.i("LauncherYou", "island", e);
        }
        island = null;
    }

    private final android.os.Handler later = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable check = this::check;
    private int tries;

    /** Some phones push every window under the status bar, whatever it asks for. Then it asks for a higher place, and if that does not help, the island is drawn higher inside. */
    private void check() {
        if (island == null || island.getVisibility() != View.VISIBLE || island.getHeight() < 2) return;
        int[] p = new int[2];
        island.getLocationOnScreen(p);
        if (p[1] == 0) return;
        Log.i("LauncherYou", "island stands at " + p[1] + ", asked for " + at.y);
        if (tries++ < 2) {
            at.y -= p[1];
            try {
                windows.updateViewLayout(island, at);
            } catch (RuntimeException e) {
                Log.i("LauncherYou", "island", e);
            }
            later.postDelayed(check, 300);
        } else if (p[1] > 0) {
            at.y = 0;
            try {
                windows.updateViewLayout(island, at);
            } catch (RuntimeException e) {
                Log.i("LauncherYou", "island", e);
            }
            island.shifted(p[1]);
            place();
        }
    }

    private int screenW() {
        if (Build.VERSION.SDK_INT >= 30 && windows != null) return windows.getMaximumWindowMetrics().getBounds().width();
        return getResources().getDisplayMetrics().widthPixels;
    }

    private void place() {
        int[] cut = camera();
        int bar = 0;
        if (Build.VERSION.SDK_INT >= 30 && windows != null) {
            bar = windows.getMaximumWindowMetrics().getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
        }
        if (bar == 0) {
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            bar = id == 0 ? 0 : getResources().getDimensionPixelSize(id);
        }
        island.camera(cut[0], cut[1], bar, screenW());
    }

    private void build() {
        drop();
        later.removeCallbacks(check);
        tries = 0;
        final Cfg c = Cfg.load(this);
        // on its side the phone shows films and games
        if (c.island == 0 || getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE && !Cfg.wide(this)) return;
        at = new WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        if (Build.VERSION.SDK_INT >= 28) at.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30 ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        if (Build.VERSION.SDK_INT >= 30) at.setFitInsetsTypes(0);
        at.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        island = new Island(this, c, c.island, false, this);
        try {
            windows.addView(island, at);
        } catch (RuntimeException e) {
            Log.w("LauncherYou", "island", e);
            island = null;
            return;
        }
        place();
        if ((c.islandNotes || c.islandMusic) && !Dots.bound) Dots.wake(this);
        if (c.islandMusic) {
            final Island mine = island;
            Music.start(this, () -> { if (island == mine) mine.music(); });
            mine.music();
        }
    }

    /** Upper and lower side of a camera in the middle of the upper edge; the lower side of any other one. */
    private int[] camera() {
        if (Build.VERSION.SDK_INT < 30) return new int[]{0, 0};
        return camera(windows.getMaximumWindowMetrics().getWindowInsets(), windows.getMaximumWindowMetrics().getBounds().width() / 2);
    }

    private static int[] camera(WindowInsets in, int mid) {
        int[] o = {0, 0};
        if (Build.VERSION.SDK_INT < 28 || in == null || in.getDisplayCutout() == null) return o;
        if (Build.VERSION.SDK_INT >= 31 && in.getDisplayCutout().getCutoutPath() != null) {
            // the exact outline of the hole: the frames around it often begin at the edge and end at the status bar
            android.graphics.RectF r = new android.graphics.RectF();
            in.getDisplayCutout().getCutoutPath().computeBounds(r, true);
            if (r.left < mid && r.right > mid && r.width() < mid && r.top < mid && r.height() > 2 && r.bottom < mid) {
                o[0] = Math.round(Math.max(0, r.top));
                o[1] = Math.round(r.bottom);
                return o;
            }
        }
        for (Rect r : in.getDisplayCutout().getBoundingRects()) if (r.left < mid && r.right > mid && r.top < mid) {
            o[0] = r.top;
            o[1] = r.bottom;
        }
        // many phones report a hole as a strip from the very edge down to the end of the status bar: the camera is in the middle of it
        return o;
    }

    @Override
    public void room(int w, int h) {
        if (island == null || at == null) return;
        boolean here = w > 0 && h > 0;
        if (here && at.width == w && at.height == h && island.getVisibility() == View.VISIBLE) return;
        island.setVisibility(here ? View.VISIBLE : View.GONE);
        if (here && tries < 3) {
            later.removeCallbacks(check);
            later.postDelayed(check, 250);
        }
        at.width = Math.max(1, Math.min(w, screenW()));
        at.height = Math.max(1, h);
        // without a size nothing may stand in the way of a finger
        if (here) at.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        else at.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        try {
            windows.updateViewLayout(island, at);
        } catch (RuntimeException e) {
            Log.i("LauncherYou", "island", e);
        }
    }

    /** Over a screen of the settings, without any permission. */
    static void show(View screen, Cfg c, int style) {
        if (on != null && on.island != null) {
            // the real one is here already: it shows itself
            final Island real = on.island;
            real.charge(64);
            real.postDelayed(() -> real.note("LauncherYou", Str.s(R.string.island_hello), screen.getContext().getDrawable(R.mipmap.icon), null), 3000);
            return;
        }
        // the whole window: the content itself begins under the status bar on many phones, and the island would hang too low there
        final android.widget.FrameLayout host = (android.widget.FrameLayout) screen.getRootView();
        for (int i = host.getChildCount() - 1; i >= 0; i--) if (host.getChildAt(i) instanceof Island) host.removeViewAt(i);
        final Island[] v = new Island[1];
        v[0] = new Island(host.getContext(), c, style, true, (w, h) -> { if (w == 0) host.post(() -> host.removeView(v[0])); });
        host.addView(v[0], new android.widget.FrameLayout.LayoutParams(-1, -1));
        // at the same place where the real one will be
        int[] cut = camera(host.getRootWindowInsets(), host.getWidth() / 2);
        int id = host.getResources().getIdentifier("status_bar_height", "dimen", "android");
        v[0].camera(cut[0], cut[1], id == 0 ? 0 : host.getResources().getDimensionPixelSize(id));
        v[0].play();
    }
}

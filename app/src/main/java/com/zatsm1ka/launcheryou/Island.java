package com.zatsm1ka.launcheryou;

import android.app.PendingIntent;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.Typeface;
import android.os.Build;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

/**
 * A black pill around the camera that grows when there is something to tell: an island that swims below the edge, or a peninsula
 * that grows out of it. Shows music, the charger and, when asked to, new notifications. It is one drawing, so it can change its
 * form without any parts that jump.
 */
final class Island extends View {
    static final int ISLAND = 1, PENINSULA = 2;
    private static final int NONE = 0, SONG = 1, PLAYER = 2, CHARGE = 3, NOTE = 4;

    interface Host {
        /** The island needs so much room from the middle of the upper edge; 0 when there is nothing to show. */
        void room(int w, int h);
    }

    private final Host host;
    private final float dp;
    private final boolean turbo, sample;
    private final int style;
    private final Cfg cfg;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF(), box = new RectF();

    /** Height of the small pill and its distance from the edge. */
    private float low, top;
    private int mode = NONE, was = NONE;
    private final Spring wide, high, change;
    private int level;
    private String title = "", words = "";
    private Drawable icon;
    private PendingIntent tap;
    private long lively;
    private final Runnable rest = this::rest;

    /** @param sample a picture for the settings: it plays its own example */
    Island(Context c, Cfg cfg, int style, boolean sample, Host host) {
        super(c);
        this.cfg = cfg;
        this.style = style;
        this.sample = sample;
        this.host = host;
        turbo = cfg.turbo;
        dp = getResources().getDisplayMetrics().density;
        low = 30 * dp;
        top = style == PENINSULA ? 0 : 5 * dp;
        wide = new Spring(.42f, .72f, 0, v -> invalidate());
        high = new Spring(.42f, .76f, 0, v -> invalidate());
        change = new Spring(.34f, 1, 1, v -> invalidate());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** The phone has put the window lower than it was asked to, by so many pixels. */
    private int shifted, screenW, winW, winH;

    void shifted(int by) { shifted = by; }

    /** The camera in the middle of the upper edge, if there is one: the pill goes around it. @param cut its upper and lower side, bar the height of the status bar */
    void camera(int cutTop, int cutLow, int bar) {
        camera(cutTop, cutLow, bar, getResources().getDisplayMetrics().widthPixels);
    }

    void camera(int cutTop, int cutLow, int bar, int screenW) {
        this.screenW = screenW > 0 ? screenW : getResources().getDisplayMetrics().widthPixels;
        if (cutLow > cutTop) {
            // as much above the camera as below it: where there is no room above, the pill gets lower, it does not slide down
            float y = (cutTop + cutLow) / 2f, h = Math.max(28 * dp, Math.min(44 * dp, cutLow - cutTop + 10 * dp));
            low = Math.max(24 * dp, Math.min(h, 2 * (y - 1.5f * dp)));
            top = y - low / 2;
        } else {
            // in the middle of the status bar
            low = Math.max(24 * dp, Math.min(36 * dp, bar - 3 * dp));
            top = (bar - low) / 2;
        }
        top = Math.max(0, top + cfg.islandDown * dp - shifted);
        if (style == PENINSULA) {
            low = Math.max(22 * dp, low + top);
            top = 0;
        }
        boolean active = starting != null || wide.running() || high.running();
        to(mode, active);
    }

    // --- What it shows

    /** News from the player. */
    void music() {
        if (mode == CHARGE || mode == NOTE) return;
        lively = android.os.SystemClock.uptimeMillis();
        to(mode == PLAYER && Music.here() ? PLAYER : quiet(), true);
    }

    /** What is there when nothing happens. */
    private int quiet() { return sample || cfg.islandMusic && Music.here() && Music.playing ? SONG : NONE; }

    void charge(int level) {
        this.level = level;
        to(CHARGE, true);
        later(3200);
    }

    void note(String title, String words, Drawable icon, PendingIntent tap) {
        this.title = title;
        this.words = words;
        this.icon = icon;
        this.tap = tap;
        if (mode == NOTE) {
            // the next one while the last is still here
            change.set(turbo ? 1 : 0);
            if (!turbo) change.to(1, 0);
        }
        to(NOTE, true);
        later(4500);
    }

    /** The settings show one after another. */
    void play() {
        charge(64);
        postDelayed(() -> {
            Context c = getContext();
            note("LauncherYou", Str.s(R.string.island_hello), c.getDrawable(R.mipmap.icon), null);
        }, 2600);
        postDelayed(() -> {
            removeCallbacks(rest);
            to(PLAYER, true);
        }, 5600);
        postDelayed(() -> to(SONG, true), 8200);
        postDelayed(() -> host.room(0, 0), 10400);
    }

    private void later(long ms) {
        removeCallbacks(rest);
        postDelayed(rest, ms);
    }

    private void rest() { to(quiet(), true); }

    /** A notification that is gone leaves nothing behind. */
    private void forget() {
        if (mode == NOTE) return;
        title = words = "";
        icon = null;
        tap = null;
    }

    private float most() {
        int sw = screenW > 0 ? screenW : getResources().getDisplayMetrics().widthPixels;
        return Math.min(sw - (style == PENINSULA ? 36 : 20) * dp, 372 * dp);
    }

    private float width(int m) {
        switch (m) {
            case SONG: return (128 + cfg.islandWide * 1.2f) * dp;
            case CHARGE: return Math.max(228 * dp, (128 + cfg.islandWide * 1.2f) * dp);
            case PLAYER: case NOTE: return most();
            default: return cfg.islandIdle || sample ? (92 + cfg.islandWide * 1.2f) * dp : 0;
        }
    }

    private float height(int m) { return m == NOTE ? low + 62 * dp : m == PLAYER ? low + 128 * dp : m == NONE && !cfg.islandIdle && !sample ? 0 : low; }

    private void to(int next, boolean move) {
        float w = width(next), h = height(next);
        if (next != mode) {
            was = mode;
            mode = next;
            change.set(turbo || !move ? 1 : 0);
            if (turbo || !move) forget();
        } else if (!change.running()) was = next;
        // room for the larger of the two and for the swing past the end
        starting = null;
        room(Math.max(w, wide.value) * 1.07f, Math.max(h, high.value) * 1.1f);
        if (turbo || !move) {
            wide.set(w);
            high.set(h);
            room(w, h);
            return;
        }
        if (wide.value <= 1) {
            // it comes out of the camera
            wide.value = low;
            high.value = style == PENINSULA ? 0 : low * .6f;
        }
        final Runnable go = () -> {
            // words and form set out together
            if (change.value < 1 && !change.running()) change.to(1, 0, this::forget);
            wide.to(w, wide.speed(), this::settled);
            high.to(h, high.speed(), this::settled);
        };
        // a window grows a few frames later than it is asked to, on a slow phone many: until then the island would be cut off
        if (sample || roomy()) {
            go.run();
            return;
        }
        starting = go;
        postDelayed(() -> start(go), 110);
    }

    private void settled() {
        if (starting == null && !wide.running() && !high.running()) room(width(mode), height(mode));
    }

    private Runnable starting;
    private int needW, needH;

    private boolean roomy() { return getVisibility() == VISIBLE && winW >= needW - 2 && winH >= needH - 2; }

    private void start(Runnable go) {
        if (starting != go || go == null) return;
        starting = null;
        go.run();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (getVisibility() == VISIBLE) {
            winW = r - l;
            winH = b - t;
            if (starting != null && roomy()) post(() -> start(starting));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (getVisibility() == VISIBLE) {
            winW = w;
            winH = h;
            if (starting != null && roomy()) post(() -> start(starting));
        }
    }

    private void room(float w, float h) {
        if (w <= 0 || h <= 0) {
            winW = winH = needW = needH = 0;
            host.room(0, 0);
        } else {
            int sw = screenW > 0 ? screenW : getResources().getDisplayMetrics().widthPixels;
            needW = Math.min(sw, Math.round(w + (style == PENINSULA ? 30 : 4) * dp));
            needH = Math.round(top + h + 2 * dp);
            host.room(needW, needH);
        }
    }

    // --- Touches

    private float downX, downY;
    private boolean done;

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (sample) return false;
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (x < r.left - 12 * dp || x > r.right + 12 * dp || y < r.top - 4 * dp || y > r.bottom + 14 * dp) return false;
                downX = x;
                downY = y;
                done = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (done) return true;
                if (y - downY < -18 * dp) {
                    done = true;
                    removeCallbacks(rest);
                    rest();
                } else if (y - downY > 18 * dp && mode == SONG) {
                    done = true;
                    grow();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!done && Math.hypot(x - downX, y - downY) < 18 * dp) tap(x, y);
                return true;
        }
        return true;
    }

    private void grow() {
        performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        to(PLAYER, true);
        later(6000);
    }

    private void tap(float x, float y) {
        if (mode == SONG || mode == NONE && cfg.islandMusic && Music.here()) {
            grow();
        } else if (mode == NOTE) {
            PendingIntent p = tap;
            removeCallbacks(rest);
            rest();
            if (p != null) send(getContext(), p);
        } else if (mode == PLAYER) {
            later(6000);
            if (y > r.bottom - 60 * dp) {
                performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                float from = (x - r.centerX()) / dp;
                Music.press(from < -32 ? -1 : from > 32 ? 1 : 0);
            } else {
                removeCallbacks(rest);
                rest();
                Music.open(getContext());
            }
        }
    }

    static void send(Context c, PendingIntent p) {
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic();
                o.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                p.send(c, 0, null, null, null, null, o.toBundle());
            } else p.send();
        } catch (PendingIntent.CanceledException | RuntimeException e) {
            Log.i("LauncherYou", "island", e);
        }
    }

    // --- The drawing

    @Override
    protected void onDraw(Canvas c) {
        float w = Math.max(0, wide.value), h = Math.max(0, high.value), cx = getWidth() / 2f;
        if (w < 2 || h < 2) return;
        r.set(cx - w / 2, top, cx + w / 2, top + h);
        float round = Math.min(h / 2, Math.min(34 * dp, low / 2 + (h - low) * .35f));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        if (style == PENINSULA) {
            // the edge of the screen flows into it
            float s = Math.min(14 * dp, h * .45f);
            round = Math.max(0, Math.min(Math.max(round, 15 * dp), Math.min(w / 2f, h - s)));
            path.rewind();
            path.moveTo(r.left - s, 0);
            path.cubicTo(r.left - s * .4f, 0, r.left, s * .4f, r.left, s);
            path.lineTo(r.left, r.bottom - round);
            path.cubicTo(r.left, r.bottom - round * .44f, r.left + round * .44f, r.bottom, r.left + round, r.bottom);
            path.lineTo(r.right - round, r.bottom);
            path.cubicTo(r.right - round * .44f, r.bottom, r.right, r.bottom - round * .44f, r.right, r.bottom - round);
            path.lineTo(r.right, s);
            path.cubicTo(r.right, s * .4f, r.right + s * .4f, 0, r.right + s, 0);
            path.close();
            c.drawPath(path, paint);
        } else c.drawRoundRect(r, round, round, paint);
        // nothing of the content outside of the black, also while it grows
        c.save();
        c.clipRect(r);
        float t = change.value;
        if (was != mode && t < 1) content(c, was, Math.max(0, 1 - t * 2.6f));
        content(c, mode, was == mode ? 1 : Math.max(0, Math.min(1, (t - .3f) / .7f)));
        c.restore();
    }

    private void say(Canvas c, String s, float x, float y, float size, float room, int color, boolean bold, Paint.Align how) {
        if (room <= 0) return;
        text.setTextSize(size * dp);
        text.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        text.setColor(color);
        text.setTextAlign(how);
        c.drawText(TextUtils.ellipsize(s, text, room, TextUtils.TruncateAt.END).toString(), x, y, text);
    }

    private void content(Canvas c, int m, float seen) {
        if (seen <= 0 || m == NONE) return;
        int a = Math.round(255 * seen), white = a << 24 | 0xFFFFFF, grey = a << 24 | 0xB4B4BC;
        float mid = top + low / 2, in = low * .5f;
        switch (m) {
            case SONG: {
                float s = low * .66f;
                cover(c, r.left + in * .42f, mid - s / 2, s, s * .32f, a);
                bars(c, r.right - in * .6f - 17 * dp, mid, low * .44f, a);
                break;
            }
            case CHARGE: {
                int green = a << 24 | 0x5BE584;
                say(c, Str.s(R.string.charge), r.left + in * .9f, mid + 4.8f * dp, 13.5f, r.width() / 2 - 24 * dp, white, true, Paint.Align.LEFT);
                say(c, level + "%", r.right - in * .9f - 30 * dp, mid + 4.8f * dp, 13.5f, 60 * dp, green, true, Paint.Align.RIGHT);
                // a battery that is as full as the real one
                float bw = 23 * dp, bh = 12 * dp, x = r.right - in * .9f - bw, y = mid - bh / 2;
                paint.setColor(a / 3 << 24 | 0x5BE584);
                c.drawRoundRect(x, y, x + bw, y + bh, 4 * dp, 4 * dp, paint);
                paint.setColor(green);
                c.drawRoundRect(x, y, x + Math.max(6 * dp, bw * level / 100f), y + bh, 4 * dp, 4 * dp, paint);
                c.drawRoundRect(x + bw + 1.2f * dp, mid - 2.2f * dp, x + bw + 3 * dp, mid + 2.2f * dp, dp, dp, paint);
                break;
            }
            case NOTE: {
                float y = top + low + 4 * dp, s = 40 * dp, x = r.left + 18 * dp;
                if (icon != null) {
                    icon.setBounds(Math.round(x), Math.round(y), Math.round(x + s), Math.round(y + s));
                    icon.setAlpha(a);
                    icon.draw(c);
                }
                float from = x + s + 12 * dp, room = r.right - 20 * dp - from;
                say(c, title, from, y + 16 * dp, 15, room, white, true, Paint.Align.LEFT);
                say(c, words, from, y + 35 * dp, 13.5f, room, grey, false, Paint.Align.LEFT);
                break;
            }
            case PLAYER: {
                float y = top + low + 2 * dp, s = 54 * dp, x = r.left + 20 * dp;
                cover(c, x, y, s, 13 * dp, a);
                float from = x + s + 14 * dp, room = r.right - 52 * dp - from;
                say(c, sample ? "LauncherYou" : Music.title, from, y + 23 * dp, 16, room, white, true, Paint.Align.LEFT);
                say(c, sample ? "zatsm1ka" : Music.artist, from, y + 43 * dp, 13.5f, room, grey, false, Paint.Align.LEFT);
                bars(c, r.right - 41 * dp, y + s / 2, 20 * dp, a);
                float by = r.bottom - 34 * dp, big = 36 * dp, small = 30 * dp;
                Art.icon(c, paint, Art.PREV, r.centerX() - 74 * dp - small / 2, by - small / 2, small, white);
                Art.icon(c, paint, Music.playing || sample ? Art.PAUSE : Art.PLAY, r.centerX() - big / 2, by - big / 2, big, white);
                Art.icon(c, paint, Art.NEXT, r.centerX() + 74 * dp - small / 2, by - small / 2, small, white);
                break;
            }
        }
    }

    private Bitmap shaded;
    private android.graphics.BitmapShader cloth;
    private final android.graphics.Matrix way = new android.graphics.Matrix();

    private void cover(Canvas c, float x, float y, float s, float round, int a) {
        Bitmap b = sample ? null : Music.art;
        box.set(x, y, x + s, y + s);
        if (b == null) {
            paint.setColor(a << 24 | 0x3A3A44);
            c.drawRoundRect(box, round, round, paint);
            Art.icon(c, paint, Art.NOTE, x + s * .2f, y + s * .2f, s * .6f, a << 24 | 0xFFFFFF);
            return;
        }
        if (shaded != b) {
            shaded = b;
            cloth = new android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
        }
        way.setScale(s / b.getWidth(), s / b.getHeight());
        way.postTranslate(x, y);
        cloth.setLocalMatrix(way);
        paint.setColor(a << 24);
        paint.setShader(cloth);
        c.drawRoundRect(box, round, round, paint);
        paint.setShader(null);
    }

    /** Four bars that dance for a few seconds after something has changed, then they stand: a dance without an end would eat the battery. */
    private void bars(Canvas c, float x, float mid, float tall, int a) {
        long now = android.os.SystemClock.uptimeMillis();
        boolean dance = (Music.playing || sample) && !turbo && (now - lively < 5000 || mode == PLAYER);
        double t = dance ? now / 1000.0 : .37;
        paint.setColor(a << 24 | 0xFFFFFF);
        float w = 3 * dp;
        for (int i = 0; i < 4; i++) {
            float h = Music.playing || sample ? tall * (float) (.3 + .7 * Math.abs(Math.sin(t * (3.1 + i * .7) + i * 1.9))) : w;
            c.drawRoundRect(x + i * 4.6f * dp, mid - h / 2, x + i * 4.6f * dp + w, mid + h / 2, w / 2, w / 2, paint);
        }
        if (dance && a == 255) postInvalidateDelayed(40);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(rest);
        wide.stop();
        high.stop();
        change.stop();
    }
}

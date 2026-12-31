package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.util.Log;
import android.util.TypedValue;

import java.util.concurrent.ConcurrentHashMap;

/**
 * How an app grows out of its icon and goes back into it: one picture for one moment. Who draws it decides about the time,
 * so the same code works for the screen and for the small samples in the settings.
 */
final class Fly {
    /** WINDOW is not drawn here: the system moves the real window. */
    static final int DROP = 0, CARD = 1, SHAPE = 2, MIST = 3, WINDOW = 4, COUNT = 5;

    private final int style, shape;
    private final Bitmap icon;
    /** The plate of the icon and the background of the app: one turns into the other on the way. 0 while it is not known. */
    private final int body;
    volatile int paper;
    /** One dp of the screen that is drawn. */
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF at = new RectF();
    private final Matrix turn = new Matrix();
    private final float[] x = new float[4], y = new float[4];

    Fly(int style, int shape, Bitmap icon, int other, float dp) {
        this.style = style;
        this.shape = shape == Art.NONE ? Art.COOKIE : shape;
        this.icon = icon;
        this.dp = dp;
        // the plate of the icon itself: the window turns into it without a seam
        int c = icon == null ? 0 : icon.getPixel(icon.getWidth() / 2, Math.round(icon.getHeight() * .09f));
        body = c >>> 24 < 200 ? other : c | 0xFF000000;
    }

    private static float clip(float v) { return Math.max(0, Math.min(1, v)); }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /** @param to the icon, @param w and h the whole screen, @param v 0 is the icon, 1 the open app, a bounce goes below 0
     *  @param lost there is no such icon here: the picture melts away at the end */
    void draw(Canvas c, RectF to, float w, float h, float v, boolean lost) {
        // a little ahead: the last hundredths of a spring take long
        float e = clip(v * 1.05f), cx = to.centerX(), cy = to.centerY(), size = to.width() * (1 + .18f * e), seen = 1 - clip((e - .72f) / .22f);
        if (v > 0) {
            float k = clip((e - .28f) / .5f);
            paint.setColor(Art.fade(paper == 0 ? body : Ui.blend(body, paper, k * k * (3 - 2 * k)), Math.round(255 * clip(v * 7))));
            switch (style) {
                case MIST: {
                    float s = .82f + .18f * e, r = 40 * dp * (1 - e);
                    paint.setAlpha(Math.round(255 * clip(e * 1.35f)));
                    at.set(w / 2 * (1 - s), h / 2 * (1 - s), w / 2 * (1 + s), h / 2 * (1 + s));
                    c.drawRoundRect(at, r, r, paint);
                    size = to.width() * (1 + .5f * e);
                    seen = 1 - clip(e * 1.7f);
                    break;
                }
                case SHAPE: {
                    cx = mix(cx, w / 2, e);
                    cy = mix(cy, h / 2, e);
                    // so large at the end that even the hollows between the petals are outside of the screen
                    float all = mix(to.width(), (float) Math.hypot(w, h) / .78f, (float) Math.pow(e, 1.25));
                    Bitmap m = mask(shape);
                    turn.setTranslate(-m.getWidth() / 2f, -m.getHeight() / 2f);
                    turn.postScale(all / m.getWidth(), all / m.getHeight());
                    turn.postRotate(130 * e);
                    turn.postTranslate(cx, cy);
                    c.drawBitmap(m, turn, paint);
                    break;
                }
                case WINDOW: {
                    float s = mix(to.width() / w, 1, e);
                    cx = mix(cx, w / 2, e);
                    cy = mix(cy, h / 2, e);
                    c.drawRect(cx - w * s / 2, cy - h * s / 2, cx + w * s / 2, cy + h * s / 2, paint);
                    break;
                }
                default: {
                    // the edge far from the icon goes ahead, the near one is still held by it
                    float place = cy / h * 2 - 1;
                    boolean up = place > -.1f;
                    float late = style == CARD ? e : (float) Math.pow(e, 1.5f + .8f * Math.max(.25f, Math.abs(place)));
                    float above = up ? e : late, below = up ? late : e, top = mix(to.top, 0, e), low = mix(to.bottom, h, e);
                    x[0] = mix(to.left, 0, above);
                    x[1] = mix(to.right, w, above);
                    x[2] = mix(to.right, w, below);
                    x[3] = mix(to.left, 0, below);
                    y[0] = y[1] = top;
                    y[2] = y[3] = low;
                    corners(e);
                    c.drawPath(path, paint);
                    cx = (x[0] + x[1] + x[2] + x[3]) / 4;
                    cy = (top + low) / 2;
                }
            }
        } else {
            size = to.width() * (1 + v * 1.1f);
        }
        if (icon == null) return;
        if (lost) seen = Math.min(seen, clip(v * 2.2f));
        if (seen <= 0) return;
        paint.setColor(Art.fade(0xFF000000, Math.round(255 * seen)));
        at.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
        c.drawBitmap(icon, null, at, paint);
    }

    /** Four points with round corners. A quarter of a circle where the sides are straight, softer where they lean. */
    private void corners(float e) {
        path.rewind();
        for (int i = 0; i < 4; i++) {
            int a = (i + 3) % 4, b = (i + 1) % 4;
            float side = Math.min(Math.abs(i < 2 ? x[1] - x[0] : x[2] - x[3]), y[2] - y[0]);
            float r = Math.min(side / 2, mix(side / 2, 50 * dp, e) * (1 - clip((e - .86f) / .14f)));
            float ax = x[a] - x[i], ay = y[a] - y[i], bx = x[b] - x[i], by = y[b] - y[i];
            float ka = r / Math.max(1, (float) Math.hypot(ax, ay)), kb = r / Math.max(1, (float) Math.hypot(bx, by));
            float px = x[i] + ax * ka, py = y[i] + ay * ka;
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
            path.cubicTo(x[i] + ax * ka * .45f, y[i] + ay * ka * .45f, x[i] + bx * kb * .45f, y[i] + by * kb * .45f, x[i] + bx * kb, y[i] + by * kb);
        }
        path.close();
    }

    private static Bitmap mask;
    private static int masked = -1;

    /** A shape as a ready picture: a big path with hollows is slow to draw in every frame, a picture is not. */
    private static synchronized Bitmap mask(int shape) {
        if (masked == shape) return mask;
        mask = Bitmap.createBitmap(512, 512, Bitmap.Config.ALPHA_8);
        // one empty line around keeps the edge smooth when it turns
        Canvas c = new Canvas(mask);
        c.translate(1, 1);
        c.drawPath(Art.plate(shape, 510), new Paint(Paint.ANTI_ALIAS_FLAG));
        masked = shape;
        return mask;
    }

    // --- The background an app starts with

    private static final ConcurrentHashMap<String, Integer> PAPERS = new ConcurrentHashMap<>();

    /** Finds the color aside; the window has it long before it needs it. */
    void learn(Context c, App app) {
        final String key = app.key + (Look.dark(c) ? " dark" : "");
        Integer now = PAPERS.get(key);
        if (now != null) {
            paper = now;
            return;
        }
        final Context all = c.getApplicationContext();
        new Thread(() -> {
            int color = 0;
            try {
                color = paper(all, app);
            } catch (PackageManager.NameNotFoundException | RuntimeException | OutOfMemoryError e) {
                // someone else's resources may be anything
                Log.i("LauncherYou", "paper " + app.key + ": " + e);
            }
            PAPERS.put(key, color);
            paper = color;
        }, "paper").start();
    }

    private static int paper(Context c, App app) throws PackageManager.NameNotFoundException {
        ActivityInfo i = c.getPackageManager().getActivityInfo(app.name, 0);
        Context it = c.createPackageContext(app.name.getPackageName(), 0);
        it.setTheme(i.getThemeResource());
        Resources.Theme t = it.getTheme();
        int color = Build.VERSION.SDK_INT >= 31 ? color(it, t, android.R.attr.windowSplashScreenBackground) : 0;
        return color != 0 ? color : color(it, t, android.R.attr.windowBackground);
    }

    /** @return 0 when it is not one solid color */
    private static int color(Context c, Resources.Theme t, int attr) {
        TypedValue v = new TypedValue();
        if (!t.resolveAttribute(attr, v, true)) return 0;
        int color = 0;
        if (v.type >= TypedValue.TYPE_FIRST_COLOR_INT && v.type <= TypedValue.TYPE_LAST_COLOR_INT) color = v.data;
        else if (v.resourceId != 0 && v.string != null && v.string.toString().endsWith(".xml")) {
            Drawable d = c.getDrawable(v.resourceId);
            if (d instanceof LayerDrawable && ((LayerDrawable) d).getNumberOfLayers() > 0) d = ((LayerDrawable) d).getDrawable(0);
            if (d instanceof ColorDrawable) color = ((ColorDrawable) d).getColor();
        }
        return color >>> 24 == 255 ? color : 0;
    }
}

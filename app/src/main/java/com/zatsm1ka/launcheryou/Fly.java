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
    /** Darker while a newer card lies above it. */
    float dim;
    /** One dp of the screen that is drawn. */
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF at = new RectF();
    private final Matrix turn = new Matrix();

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
        // a little ahead: the last hundredths of a spring take long. And a soft beginning: a spring leaves at full strength
        float e = soft(clip(v * 1.06f)), cx = to.centerX(), cy = to.centerY(), size = to.width() * (1 + .18f * e), seen = 1 - clip((e - .72f) / .22f);
        if (v > 0) {
            float k = clip((e - .28f) / .5f);
            int color = paper == 0 ? body : Ui.blend(body, paper, k * k * (3 - 2 * k));
            paint.setColor(Art.fade(dim > 0 ? Ui.blend(color, 0xFF000000, dim) : color, Math.round(255 * clip(v * 7))));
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
                    // a path with hollows is painted by the processor, pixel by pixel, in every frame. Triangles go straight to the graphics chip
                    mesh = Build.VERSION.SDK_INT >= 29 && c.isHardwareAccelerated();
                    body(to, w, h, e, style == CARD ? 0 : 1);
                    if (e > .999f) c.drawRect(0, 0, w, h, paint);
                    else if (mesh) {
                        int color2 = paint.getColor();
                        for (int i = 0; i < ROWS * 4; i++) shades[i] = i >= 4 && i < ROWS * 4 - 4 && (i % 4 == 1 || i % 4 == 2) ? color2 : color2 & 0xFFFFFF;
                        paint.setColor(0xFFFFFFFF);
                        c.drawVertices(Canvas.VertexMode.TRIANGLES, ROWS * 8, points, 0, null, 0, shades, 0, LACES, 0, LACES.length, paint);
                    } else c.drawPath(path, paint);
                    cx = mx;
                    cy = my;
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

    /** Flat at the icon, so that it lets go without a jerk; the end stays as it is. */
    private static float soft(float e) { return e * e * (1.9f - .9f * e) * .55f + e * .45f; }

    /** The middle of the last outline: the sign stands there. */
    private float mx, my;

    /**
     * From the icon to the whole screen. The end far from the icon runs ahead as a round dome, the one next to it is still narrow and
     * held back, and the sides between them are one soft line: a drop that is pulled out. An icon in the middle grows evenly.
     * @param pull 0 for a plain card, 1 for a drop
     */
    private void body(RectF to, float w, float h, float e, float pull) {
        float place = to.centerY() / h * 2 - 1, held = pull * 1.25f * Math.abs(place);
        float late = (float) Math.pow(e, 1 + held * (1 - .35f * e)), up = place > 0 ? e : late, low = place > 0 ? late : e;
        float t = mix(to.top, 0, e), b = mix(to.bottom, h, e);
        float tl = mix(to.left, 0, up), tr = mix(to.right, w, up), bl = mix(to.left, 0, low), br = mix(to.right, w, low);
        // first a pill, then the corners of a window, at the very end the whole screen is covered
        float k = clip(e * 1.25f), out = clip((e - .74f) / .26f), most = (1 - out * out * (3 - 2 * out)) * 46 * dp;
        k = k * k * (3 - 2 * k);
        float a = mix((tr - tl) * .5f, Math.min(most, (tr - tl) * .5f), k), c = mix((br - bl) * .5f, Math.min(most, (br - bl) * .5f), k);
        // at the icon itself it is as round as the icon
        float flat = .72f + .28f * clip(e * 5), fit = Math.min(1, (b - t) / Math.max(1, a + c));
        a *= Math.min(flat, fit);
        c *= Math.min(flat, fit);
        float q = .4477f, mid = (t + a + b - c) / 2;
        mx = (tl + tr + bl + br) / 4;
        my = (t + b) / 2;
        if (mesh) {
            int n = 0;
            for (int i = 0; i <= ROUND; i++) lace(n++, tl + a, tl + a * q, tl, tl, tr - a, tr - a * q, tr, tr, t, t, t + a * q, t + a, i / (float) ROUND);
            for (int i = 1; i < SIDE; i++) lace(n++, tl, tl, bl, bl, tr, tr, br, br, t + a, mid, mid, b - c, i / (float) SIDE);
            for (int i = 0; i <= ROUND; i++) lace(n++, bl, bl, bl + c * q, bl + c, br, br, br - c * q, br - c, b - c, b - c * q, b, b, i / (float) ROUND);
            // the flat ends are soft too
            for (int i = 0; i < 4; i++) {
                int x = i < 2 ? 1 : 2, last = (ROWS - 1) * 8;
                points[i * 2] = points[8 + x * 2];
                points[i * 2 + 1] = t - .6f;
                points[last + i * 2] = points[last - 8 + x * 2];
                points[last + i * 2 + 1] = b + .6f;
            }
            return;
        }
        path.rewind();
        path.moveTo(tl + a, t);
        path.lineTo(tr - a, t);
        path.cubicTo(tr - a * q, t, tr, t + a * q, tr, t + a);
        path.cubicTo(tr, mid, br, mid, br, b - c);
        path.cubicTo(br, b - c * q, br - c * q, b, br - c, b);
        path.lineTo(bl + c, b);
        path.cubicTo(bl + c * q, b, bl, b - c * q, bl, b - c);
        path.cubicTo(bl, mid, tl, mid, tl, t + a);
        path.cubicTo(tl, t + a * q, tl + a * q, t, tl + a, t);
        path.close();
    }

    /** The same outline as rows of points from the top to the bottom: outside, inside, inside, outside. The outer ones are clear, so the edge is smooth. */
    private static final int ROUND = 9, SIDE = 14, ROWS = (ROUND + 1) * 2 + SIDE - 1 + 2;
    private static final short[] LACES = new short[(ROWS - 1) * 18];
    private final float[] points = new float[ROWS * 8];
    private final int[] shades = new int[ROWS * 8];
    private boolean mesh;

    static {
        int n = 0;
        for (int r = 0; r < ROWS - 1; r++) for (int i = 0; i < 3; i++) {
            int a = r * 4 + i;
            for (int p : new int[]{a, a + 1, a + 4, a + 1, a + 5, a + 4}) LACES[n++] = (short) p;
        }
    }

    private static float curve(float a, float b, float c, float d, float t) {
        float s = 1 - t;
        return s * s * s * a + 3 * s * s * t * b + 3 * s * t * t * c + t * t * t * d;
    }

    private static float slope(float a, float b, float c, float d, float t) {
        float s = 1 - t;
        return 3 * s * s * (b - a) + 6 * s * t * (c - b) + 3 * t * t * (d - c);
    }

    /** One row: the same moment of the left and of the right side, both have the same heights. */
    private void lace(int row, float l0, float l1, float l2, float l3, float r0, float r1, float r2, float r3, float y0, float y1, float y2, float y3, float t) {
        float y = curve(y0, y1, y2, y3, t), dy = slope(y0, y1, y2, y3, t);
        int at = (row + 1) * 8;
        for (int side = 0; side < 2; side++) {
            float x = side == 0 ? curve(l0, l1, l2, l3, t) : curve(r0, r1, r2, r3, t), dx = side == 0 ? slope(l0, l1, l2, l3, t) : slope(r0, r1, r2, r3, t);
            float n = (float) Math.hypot(dx, dy), ox = n < .001f ? 1 : Math.abs(dy) / n, oy = n < .001f ? 0 : Math.abs(dx) / n;
            // outwards: to the left or to the right, and up or down with the corner it belongs to
            if (side == 0) ox = -ox;
            oy *= side == 0 ? (dx < 0 ? -1 : 1) : (dx > 0 ? -1 : 1);
            int out = at + (side == 0 ? 0 : 6), in = at + (side == 0 ? 2 : 4);
            points[out] = x + ox * .6f;
            points[out + 1] = y + oy * .6f;
            points[in] = x - ox * .6f;
            points[in + 1] = y - oy * .6f;
        }
    }

    private static Bitmap mask;
    private static String masked = "";

    /** A shape as a ready picture: a big path with hollows is slow to draw in every frame, a picture is not. */
    static synchronized Bitmap mask(int shape) {
        String key = Art.key(shape);
        if (masked.equals(key)) return mask;
        mask = Bitmap.createBitmap(512, 512, Bitmap.Config.ALPHA_8);
        // one empty line around keeps the edge smooth when it turns
        Canvas c = new Canvas(mask);
        c.translate(1, 1);
        c.drawPath(Art.plate(shape, 510), new Paint(Paint.ANTI_ALIAS_FLAG));
        masked = key;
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

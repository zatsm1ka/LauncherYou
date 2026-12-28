package com.zatsm1ka.launcheryou;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/** Draws one icon on the common plate: as it is or in the colors of the wallpaper. */
final class Picture {
    private Picture() {}

    static Bitmap draw(Drawable d, int size, int shape, int kind, Fix fix, Pal p) {
        Bitmap full = kind == Fix.OWN ? own(d, size, fix, p) : colored(d, size, fix, kind == Fix.ACCENT ? p.primary : p.card, kind == Fix.ACCENT ? p.onPrimary : p.primary);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setShader(new BitmapShader(full, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(out).drawPath(Art.plate(shape, size), paint);
        full.recycle();
        return out;
    }

    private static Bitmap blank(int size) { return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); }

    /** A layer of an adaptive icon is a half wider than the visible part. */
    private static void layer(Canvas c, Drawable d, int size, float scale, float up) {
        if (d == null) return;
        int half = Math.round(size * .75f * scale), y = Math.round(size / 2f - up * size / 100);
        d.setBounds(size / 2 - half, y - half, size / 2 + half, y + half);
        d.draw(c);
    }

    private static Bitmap own(Drawable d, int size, Fix fix, Pal p) {
        Bitmap b = blank(size);
        Canvas c = new Canvas(b);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            c.drawColor(p.card2);
            layer(c, a.getBackground(), size, 1, 0);
            layer(c, a.getForeground(), size, fix.scale / 100f, fix.up);
            return b;
        }
        // an old icon: transparent margins are cut off, a filled one covers the whole plate, a free drawing lies on it
        Bitmap one = blank(size);
        d.setBounds(0, 0, size, size);
        d.draw(new Canvas(one));
        int[] px = pixels(one);
        int[] box = box(px, size);
        if (box == null) return b;
        int w = box[2] - box[0] + 1, h = box[3] - box[1] + 1;
        boolean filled = box[4] > .72 * w * h && Math.max(w, h) < 1.25 * Math.min(w, h);
        c.drawColor(filled ? Mono.edge(px, size, box[0], box[1], box[2], box[3]) : p.card2);
        float k = size * (filled ? 1.02f : .64f) / Math.max(w, h) * fix.scale / 100f;
        c.translate(size / 2f, size / 2f - fix.up * size / 100f);
        c.scale(k, k);
        c.translate(-(box[0] + box[2] + 1) / 2f, -(box[1] + box[3] + 1) / 2f);
        c.drawBitmap(one, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        one.recycle();
        return b;
    }

    private static Bitmap colored(Drawable d, int size, Fix fix, int plate, int glyph) {
        Bitmap b = blank(size);
        Canvas c = new Canvas(b);
        c.drawColor(plate);
        Drawable mono = null;
        if (d instanceof AdaptiveIconDrawable && Build.VERSION.SDK_INT >= 33) mono = ((AdaptiveIconDrawable) d).getMonochrome();
        if (mono != null) {
            mono = mono.mutate();
            mono.setTint(glyph);
            layer(c, mono, size, fix.scale / 100f, fix.up);
            return b;
        }
        int[] mask;
        int cx = size / 2, cy = size / 2;
        float k = fix.scale / 100f;
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            Bitmap back = blank(size), full = blank(size);
            Canvas c1 = new Canvas(back), c2 = new Canvas(full);
            c1.drawColor(0xFFFFFFFF);
            c2.drawColor(0xFFFFFFFF);
            layer(c1, a.getBackground(), size, 1, 0);
            layer(c2, a.getBackground(), size, 1, 0);
            layer(c2, a.getForeground(), size, 1, 0);
            mask = Mono.layers(pixels(full), pixels(back));
            back.recycle();
            full.recycle();
        } else {
            Bitmap one = blank(size);
            d.setBounds(0, 0, size, size);
            d.draw(new Canvas(one));
            int[] px = pixels(one);
            one.recycle();
            mask = Mono.flat(px, size);
            int[] box = box(px, size);
            if (box != null) {
                boolean filled = box[4] > .72 * (box[2] - box[0] + 1) * (box[3] - box[1] + 1);
                k *= size * (filled ? .92f : .56f) / Math.max(1, Math.max(box[2] - box[0], box[3] - box[1]));
                cx = (box[0] + box[2]) / 2;
                cy = (box[1] + box[3]) / 2;
            }
        }
        int[] px = new int[mask.length];
        for (int i = 0; i < px.length; i++) px[i] = mask[i] << 24 | glyph & 0xFFFFFF;
        Bitmap g = Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888);
        c.translate(size / 2f, size / 2f - fix.up * size / 100f);
        c.scale(k, k);
        c.translate(-cx, -cy);
        c.drawBitmap(g, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        g.recycle();
        return b;
    }

    private static int[] pixels(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }

    /** Left, top, right, bottom of what is visible and how many pixels it has. */
    private static int[] box(int[] p, int n) {
        int[] o = {n, n, -1, -1, 0};
        for (int i = 0; i < p.length; i++) {
            if (p[i] >>> 24 < 128) continue;
            o[0] = Math.min(o[0], i % n);
            o[1] = Math.min(o[1], i / n);
            o[2] = Math.max(o[2], i % n);
            o[3] = Math.max(o[3], i / n);
            o[4]++;
        }
        return o[2] < 0 ? null : o;
    }
}

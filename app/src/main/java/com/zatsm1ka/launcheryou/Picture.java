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

    static Bitmap draw(Drawable d, int size, int shape, int kind, Fix fix, Pal p) { return draw(d, null, size, shape, kind, fix, p); }

    /** @param sign a ready one-color sign for this app, null when there is none */
    static Bitmap draw(Drawable d, Drawable sign, int size, int shape, int kind, Fix fix, Pal p) {
        int plate = kind == Fix.ACCENT ? p.primary : p.card, glyph = kind == Fix.ACCENT ? p.onPrimary : p.primary;
        if (shape == Art.NONE) {
            Bitmap b = bare(d, sign, size, kind, fix, p, plate, glyph);
            if (b != null) return b;
        }
        // the corners of a diamond leave less room
        float room = shape == Art.DIAMOND ? .8f : 1;
        Bitmap full = kind == Fix.OWN ? own(d, size, fix, p, room) : colored(d, sign, size, fix, plate, glyph, room, p.grad == 0 ? null : flow(p.grad, size, plate, kind == Fix.ACCENT ? p.primary3 : p.card3));
        if (kind == Fix.OWN && p.grad > 0) {
            // a picture of its own only gets a breath of the color, from nothing to a third
            Paint over = new Paint();
            over.setShader(flow(p.grad, size, p.primary3 & 0xFFFFFF, Art.fade(p.primary3, 120)));
            new Canvas(full).drawRect(0, 0, size, size, over);
        }
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setShader(new BitmapShader(full, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(out).drawPath(Art.plate(shape, size), paint);
        full.recycle();
        return out;
    }

    /** From one color to the other: 1 across, 2 down, 3 from the middle. */
    static Shader flow(int how, float size, int a, int b) {
        if (how == 3) return new android.graphics.RadialGradient(size * .5f, size * .42f, size * .68f, a, b, Shader.TileMode.CLAMP);
        return new android.graphics.LinearGradient(how == 1 ? size * .08f : 0, how == 1 ? size * .08f : 0, how == 1 ? size * .92f : 0, how == 1 ? size * .92f : size, a, b, Shader.TileMode.CLAMP);
    }

    /** The drawing alone, without a plate, with a soft edge that keeps it readable on any wallpaper. @return null when there is nothing but a plate */
    private static Bitmap bare(Drawable d, Drawable sign, int size, int kind, Fix fix, Pal p, int plate, int glyph) {
        int n = size * 2;
        Bitmap one;
        if (kind != Fix.OWN) {
            one = colored(d, sign, n, fix.detail ? new Fix().detailed() : new Fix(), plate, glyph, 1, null, true);
        } else {
            one = blank(n);
            if (d instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
                layer(new Canvas(one), a.getForeground(), n, 1, 0);
                // long shadows of new icons end at the edge of the plate: without it they look like a pale square
                int[] px = pixels(one);
                for (int i = 0; i < px.length; i++) px[i] = px[i] & 0xFFFFFF | Math.max(0, ((px[i] >>> 24) - 90) * 255 / 165) << 24;
                one.setPixels(px, 0, n, 0, 0, n, n);
                tint(one, a.getBackground(), n);
            } else {
                d.setBounds(0, 0, n, n);
                d.draw(new Canvas(one));
            }
        }
        int[] box = box(pixels(one), n);
        // a picture over the whole square is a plate itself
        if (box == null || d instanceof AdaptiveIconDrawable && box[4] > .93f * n * n) {
            one.recycle();
            return null;
        }
        Bitmap out = blank(size);
        Canvas c = new Canvas(out);
        float k = size * .88f / Math.max(box[2] - box[0] + 1, box[3] - box[1] + 1) * fix.scale / 100f;
        c.translate(size / 2f, size / 2f - fix.up * size / 100f);
        c.scale(k, k);
        c.translate(-(box[0] + box[2] + 1) / 2f, -(box[1] + box[3] + 1) / 2f);
        Paint soft = new Paint(Paint.ANTI_ALIAS_FLAG);
        soft.setMaskFilter(new android.graphics.BlurMaskFilter(Math.max(1, size * .035f / k), android.graphics.BlurMaskFilter.Blur.NORMAL));
        int[] at = new int[2];
        Bitmap edge = one.extractAlpha(soft, at);
        Paint color = new Paint(Paint.FILTER_BITMAP_FLAG);
        color.setColor(kind == Fix.OWN ? 0x55000000 : plate);
        for (int i = 0; i < (kind == Fix.OWN ? 1 : 3); i++) c.drawBitmap(edge, at[0], at[1], color);
        c.drawBitmap(one, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        edge.recycle();
        one.recycle();
        return out;
    }

    /** A white sign gets the color of the plate it stood on. */
    private static void tint(Bitmap one, Drawable back, int n) {
        if (back == null) return;
        int[] px = pixels(one);
        int all = 0, white = 0;
        for (int v : px) if (v >>> 24 > 200) {
            all++;
            if (light(v) > 215) white++;
        }
        if (all == 0 || white < .9f * all) return;
        Bitmap b = blank(n);
        layer(new Canvas(b), back, n, 1, 0);
        int[] under = pixels(b);
        b.recycle();
        long r = 0, g = 0, l = 0, count = 0;
        for (int i = 0; i < under.length; i += 7) if (under[i] >>> 24 > 200) {
            r += under[i] >> 16 & 255;
            g += under[i] >> 8 & 255;
            l += under[i] & 255;
            count++;
        }
        if (count == 0) return;
        int color = 0xFF000000 | (int) (r / count) << 16 | (int) (g / count) << 8 | (int) (l / count);
        if (light(color) > 200) return;
        for (int i = 0; i < px.length; i++) px[i] = px[i] & 0xFF000000 | color & 0xFFFFFF;
        one.setPixels(px, 0, n, 0, 0, n, n);
    }

    /** An icon that can be drawn into a square of any size: a new one shows its middle only. */
    static Drawable whole(Drawable d) {
        if (!(d instanceof AdaptiveIconDrawable)) return d;
        Bitmap b = blank(192);
        Canvas c = new Canvas(b);
        layer(c, ((AdaptiveIconDrawable) d).getBackground(), 192, 1, 0);
        layer(c, ((AdaptiveIconDrawable) d).getForeground(), 192, 1, 0);
        return new android.graphics.drawable.BitmapDrawable(null, b);
    }

    private static Bitmap blank(int size) { return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); }

    /** A layer of an adaptive icon is a half wider than the visible part. */
    private static void layer(Canvas c, Drawable d, int size, float scale, float up) {
        if (d == null) return;
        int half = Math.round(size * .75f * scale), y = Math.round(size / 2f - up * size / 100);
        d.setBounds(size / 2 - half, y - half, size / 2 + half, y + half);
        d.draw(c);
    }

    private static Bitmap own(Drawable d, int size, Fix fix, Pal p, float room) {
        Bitmap b = blank(size);
        Canvas c = new Canvas(b);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            c.drawColor(p.card2);
            layer(c, a.getBackground(), size, 1, 0);
            layer(c, a.getForeground(), size, room * fix.scale / 100f, fix.up);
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
        float k = size * (filled ? 1.02f : .64f * room) / Math.max(w, h) * fix.scale / 100f;
        c.translate(size / 2f, size / 2f - fix.up * size / 100f);
        c.scale(k, k);
        c.translate(-(box[0] + box[2] + 1) / 2f, -(box[1] + box[3] + 1) / 2f);
        c.drawBitmap(one, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        one.recycle();
        return b;
    }

    private static Bitmap colored(Drawable d, Drawable mono, int size, Fix fix, int plate, int glyph, float room, Shader back) { return colored(d, mono, size, fix, plate, glyph, room, back, false); }

    /** @param back a gradient for the plate, null for one color */
    private static Bitmap colored(Drawable d, Drawable mono, int size, Fix fix, int plate, int glyph, float room, Shader back, boolean bare) {
        Bitmap b = blank(size);
        Canvas c = new Canvas(b);
        if (!bare) c.drawColor(plate);
        if (back != null) {
            Paint q = new Paint();
            q.setShader(back);
            c.drawRect(0, 0, size, size, q);
        }
        if (mono != null && !fix.detail) {
            mono.setTint(glyph);
            layer(c, mono, size, room * fix.scale / 100f, fix.up);
            return b;
        }
        // drawn twice as large: the edges of the sign come out soft
        int n = size * 2;
        boolean layer = d instanceof AdaptiveIconDrawable;
        Bitmap full = blank(n), front = layer ? blank(n) : full;
        Canvas one = new Canvas(full);
        if (layer) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            one.drawColor(0xFFFFFFFF);
            layer(one, a.getBackground(), n, 1, 0);
            layer(one, a.getForeground(), n, 1, 0);
            layer(new Canvas(front), a.getForeground(), n, 1, 0);
        } else {
            d.setBounds(0, 0, n, n);
            d.draw(one);
        }
        int[] px = pixels(full), mine = layer ? pixels(front) : px.clone();
        full.recycle();
        front.recycle();
        for (int i = 0; i < mine.length; i++) mine[i] >>>= 24;
        boolean[] sign = fix.detail ? null : Mono.sign(px, mine, n, layer);
        if (sign == null) {
            // nothing to cut out: the whole picture in the two colors, so it can still be recognized
            boolean dark = Tone.lch(plate)[0] < 50;
            int lo = 255, hi = 0;
            for (int i = 0; i < px.length; i++) if (mine[i] > 200) { lo = Math.min(lo, light(px[i])); hi = Math.max(hi, light(px[i])); }
            for (int i = 0; i < px.length; i++) {
                float t = Math.max(0, Math.min(1, (light(px[i]) - lo) / (float) Math.max(1, hi - lo)));
                px[i] = Ui.blend(dark ? plate : glyph, dark ? glyph : plate, t) & 0xFFFFFF | mine[i] << 24;
            }
            Bitmap g = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
            float half = size * fix.scale / 200f, mid = size / 2f - fix.up * size / 100f;
            c.drawBitmap(g, null, new android.graphics.RectF(size / 2f - half, mid - half, size / 2f + half, mid + half), new Paint(Paint.FILTER_BITMAP_FLAG));
            g.recycle();
            return b;
        }
        int[] soft = Mono.soft(sign, n);
        for (int i = 0; i < px.length; i++) px[i] = glyph & 0xFFFFFF | soft[i] << 24;
        int[] box = box(px, n);
        if (box == null) return b;
        // all signs get the same size on the plate
        float k = size * .54f * room / Math.max(box[2] - box[0] + 1, box[3] - box[1] + 1) * fix.scale / 100f;
        Bitmap g = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
        c.translate(size / 2f, size / 2f - fix.up * size / 100f);
        c.scale(k, k);
        c.translate(-(box[0] + box[2] + 1) / 2f, -(box[1] + box[3] + 1) / 2f);
        c.drawBitmap(g, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        g.recycle();
        return b;
    }

    /** The best sign there is: from the app itself, then a drawn one. @param set the drawn ones are wanted. @return null when it has to be cut out of the icon */
    static Drawable sign(android.content.Context c, android.content.ComponentName name, Drawable d, boolean set) {
        Drawable mono = d instanceof AdaptiveIconDrawable && Build.VERSION.SDK_INT >= 33 ? ((AdaptiveIconDrawable) d).getMonochrome() : null;
        if (mono == null || empty(mono)) mono = Signs.official(c, name);
        if (mono != null && !empty(mono)) return mono.mutate();
        return set ? Signs.drawn(c, name) : null;
    }

    /** Some apps give a plain disc or a full square as their one-color sign. */
    private static boolean empty(Drawable mono) {
        int n = 96;
        Bitmap b = blank(n);
        layer(new Canvas(b), mono, n, 1, 0);
        int[] px = pixels(b);
        b.recycle();
        boolean[] v = new boolean[n * n];
        for (int i = 0; i < px.length; i++) v[i] = px[i] >>> 24 > 110;
        return Mono.blank(v, n);
    }

    private static int light(int c) { return ((c >> 16 & 255) * 30 + (c >> 8 & 255) * 59 + (c & 255) * 11) / 100; }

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

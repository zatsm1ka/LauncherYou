package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import java.util.List;

/** An app or a folder with its name. One view, ready pictures, one line of text: nothing to measure while scrolling. */
final class Cell extends View {
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF(), small = new RectF();
    private final float dp;
    private final boolean labels, menu;
    private final int size, plate, shape;
    private final Spring press;
    private final boolean turbo, dots;
    private int dot;
    App app;
    /** Stands in the bottom row. */
    boolean dock;
    private List<App> folder;
    private String label = "", shown = "";
    private float cut = -1;

    /** @param color of the name; on the wallpaper it also gets a soft shadow
     *  @param menu pictures of the drawer, they may have another style */
    Cell(Context c, Cfg cfg, boolean labels, int color, boolean wall, boolean menu, int plate) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        this.labels = labels && cfg.labels;
        this.menu = menu;
        this.plate = plate;
        turbo = cfg.turbo;
        dots = cfg.dots;
        if (dots) dot = Look.pal(c).primary;
        shape = cfg.shape;
        size = cfg.iconPx(c);
        text.setTextSize(cfg.text * dp);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(color);
        if (wall && !cfg.turbo && Tone.lch(color)[0] > 50) text.setShadowLayer(3 * dp, 0, dp, 0x90000000);
        press = new Spring(.32f, .55f, 1, v -> {
            setScaleX(v);
            setScaleY(v);
        });
    }

    void set(App app, String label) { set(app, null, app == null ? label : app.label); }

    void folder(List<App> apps, String label) { set(null, apps, label); }

    private void set(App app, List<App> folder, String label) {
        this.app = app;
        this.folder = folder;
        this.label = label;
        setContentDescription(folder == null ? label : Str.s(R.string.folder_) + label);
        cut = -1;
        invalidate();
    }

    int need() { return Math.round(size + (labels ? text.getTextSize() * 1.35f + 5 * dp : 0)); }

    /** Where the icon is drawn, in this view. */
    RectF icon() {
        float line = labels ? text.getTextSize() * 1.35f + 5 * dp : 0;
        float s = Math.max(1, Math.min(size, Math.min(getWidth() * .94f, getHeight() - line)));
        float x = (getWidth() - s) / 2, y = Math.max(0, (getHeight() - s - line) / 2);
        rect.set(x, y, x + s, y + s);
        return rect;
    }

    private boolean news() {
        if (app != null) return Dots.on(app.pack);
        if (folder != null) for (App a : folder) if (Dots.on(a.pack)) return true;
        return false;
    }

    private Bitmap of(App a) { return a == null ? null : menu ? a.menu : a.icon; }

    @Override
    protected void onDraw(Canvas c) {
        RectF r = icon();
        Bitmap b = of(app);
        if (folder != null) {
            paint.setColor(plate);
            c.save();
            c.translate(r.left, r.top);
            c.drawPath(Art.plate(shape == 2 ? 1 : shape, r.width()), paint);
            c.restore();
            paint.setColor(0xFF000000);
            float s = r.width() * .29f, gap = r.width() * .055f;
            for (int i = 0; i < Math.min(4, folder.size()); i++) {
                Bitmap one = of(folder.get(i));
                if (one == null) continue;
                float x = r.centerX() + (i % 2 == 0 ? -s - gap / 2 : gap / 2), y = r.centerY() + (i < 2 ? -s - gap / 2 : gap / 2);
                small.set(x, y, x + s, y + s);
                c.drawBitmap(one, null, small, paint);
            }
        } else if (b != null) {
            c.drawBitmap(b, null, r, paint);
        } else {
            paint.setColor(0x55808080);
            c.drawCircle(r.centerX(), r.centerY(), r.width() / 2, paint);
            paint.setColor(0xFF000000);
        }
        if (dots && news()) {
            float s = Math.max(4.5f * dp, r.width() * .11f);
            paint.setColor(dot);
            c.drawCircle(r.right - s * 1.1f, r.top + s * 1.1f, s, paint);
            paint.setColor(0xFF000000);
        }
        if (!labels) return;
        float w = getWidth() - 4 * dp;
        if (cut != w) {
            cut = w;
            shown = TextUtils.ellipsize(label, text, w, TextUtils.TruncateAt.END).toString();
        }
        c.drawText(shown, getWidth() / 2f, r.bottom + 5 * dp + text.getTextSize() * .95f, text);
    }

    @Override
    public void setPressed(boolean on) {
        boolean was = isPressed();
        super.setPressed(on);
        if (was == on || turbo) return;
        press.value = getScaleX();
        press.to(on ? .86f : 1, 0);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (press.running()) press.set(1);
    }
}

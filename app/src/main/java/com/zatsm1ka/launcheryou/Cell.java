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

/** An app icon with its name. One view, one bitmap, one line of text: nothing to measure while scrolling. */
final class Cell extends View {
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float dp;
    private final boolean labels;
    private final int size;
    App app;
    private String label = "", shown = "";
    private float cut = -1;

    /** @param color of the name; on the wallpaper it also gets a soft shadow */
    Cell(Context c, Cfg cfg, boolean labels, int color, boolean wall) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        this.labels = labels && cfg.labels;
        size = cfg.iconPx(c);
        text.setTextSize(cfg.text * dp);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(color);
        if (wall && !cfg.turbo && Tone.lch(color)[0] > 50) text.setShadowLayer(3 * dp, 0, dp, 0x90000000);
    }

    void set(App app, String label) {
        this.app = app;
        this.label = app == null ? label : app.label;
        setContentDescription(this.label);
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

    @Override
    protected void onDraw(Canvas c) {
        RectF r = icon();
        Bitmap b = app == null ? null : app.icon;
        if (b != null) {
            c.drawBitmap(b, null, r, paint);
        } else {
            paint.setColor(0x55808080);
            c.drawCircle(r.centerX(), r.centerY(), r.width() / 2, paint);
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
        if (was != on) animate().scaleX(on ? .92f : 1).scaleY(on ? .92f : 1).setDuration(90).start();
    }
}

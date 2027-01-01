package com.zatsm1ka.launcheryou;

import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small card with actions next to the finger. A touch outside closes it. */
final class MenuView extends FrameLayout {
    private final Ui ui;
    private final LinearLayout card;
    private LinearLayout rounds;
    private int count;
    private static final int WIDE = 252, ROW = 4;
    private final Spring spring;
    private boolean leaving;

    MenuView(Ui ui) {
        super(ui.a);
        this.ui = ui;
        card = ui.column();
        card.setBackground(ui.shape(ui.p.card, 24));
        card.setPadding(0, ui.px(8), 0, ui.px(8));
        card.setElevation(ui.px(8));
        card.setClickable(true);
        addView(card, new LayoutParams(ui.px(WIDE), -2));
        Cfg cfg = Cfg.load(ui.a);
        turbo = cfg.turbo;
        spring = new Spring(cfg.motion == 2 ? .20f : .27f, 1, 0, this::step);
    }

    private final boolean turbo;

    private void step(float v) {
        card.setScaleX(.5f + .5f * v);
        card.setScaleY(.5f + .5f * v);
        card.setAlpha(Math.max(0, Math.min(1, v * 3)));
        HomeView.fast(card, v != 1);
    }

    boolean leaving() { return leaving; }

    MenuView add(String icon, String name, Runnable run) { return add(new Ui.IconView(ui.a, icon, ui.p.primary), 24, name, run); }

    /** A line with a picture of an app. */
    MenuView add(android.graphics.drawable.Drawable icon, String name, Runnable run) {
        android.widget.ImageView v = new android.widget.ImageView(ui.a);
        v.setImageDrawable(icon);
        return add(v, 36, name, run);
    }

    /** A round button on top of the card, four in a row. Together they come before all lines. */
    Round round(String icon, String name, Runnable run) {
        if (count % ROW == 0) {
            rounds = ui.row();
            rounds.setPadding(ui.px(10), ui.px(count == 0 ? 8 : 2), ui.px(10), ui.px(2));
            card.addView(rounds, count / ROW, new LinearLayout.LayoutParams(-1, -2));
        }
        count++;
        final Round r = new Round(icon, name);
        ui.soft(r).setOnClickListener(v -> {
            close();
            run.run();
        });
        rounds.addView(r, new LinearLayout.LayoutParams(0, ui.px(72), 1));
        return r;
    }

    /** The buttons stand, lines follow. An unfinished row stays as wide as a full one. */
    void rounded() {
        if (count == 0) return;
        for (; count % ROW != 0; count++) rounds.addView(new View(ui.a), new LinearLayout.LayoutParams(0, 1, 1));
        line();
    }

    /** A sign in a circle with its name under it. */
    final class Round extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final String icon, name;
        private String shown;
        private boolean on;

        Round(String icon, String name) {
            super(ui.a);
            this.icon = icon;
            this.name = name;
            setContentDescription(name);
        }

        void on(boolean now) {
            on = now;
            setSelected(now);
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float x = getWidth() / 2f, r = ui.px(22), y = r + ui.px(2);
            paint.setColor(on ? ui.p.primary : ui.p.second);
            c.drawCircle(x, y, r, paint);
            Art.icon(c, paint, icon, x - ui.px(11), y - ui.px(11), ui.px(22), on ? ui.p.onPrimary : ui.p.onSecond);
            paint.setColor(ui.p.text2);
            paint.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
            paint.setTextAlign(android.graphics.Paint.Align.CENTER);
            if (shown == null) shown = android.text.TextUtils.ellipsize(name, new android.text.TextPaint(paint), getWidth() - ui.px(2), android.text.TextUtils.TruncateAt.END).toString();
            c.drawText(shown, x, y + r + ui.px(15), paint);
        }
    }

    /** Parts the quick actions from the rest. */
    void line() {
        View v = new View(ui.a);
        v.setBackgroundColor(ui.p.card2);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ui.px(2));
        lp.setMargins(ui.px(18), ui.px(4), ui.px(18), ui.px(4));
        card.addView(v, lp);
    }

    /** @param size of the picture: big and small ones have their middles in one line and nothing is cut off */
    private MenuView add(View icon, int size, String name, Runnable run) {
        LinearLayout r = ui.row();
        r.setMinimumHeight(ui.px(52));
        r.setPadding(ui.px(30 - size / 2f), 0, ui.px(18), 0);
        r.addView(icon, new LinearLayout.LayoutParams(ui.px(size), ui.px(size)));
        TextView t = ui.text(name, 16, ui.p.text, false);
        t.setPadding(ui.px(28 - size / 2f), 0, 0, 0);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(t);
        r.setOnClickListener(v -> {
            close();
            run.run();
        });
        card.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return this;
    }

    void show(FrameLayout to, float x, float y, int top, int bottom) {
        to.addView(this, new LayoutParams(-1, -1));
        card.measure(MeasureSpec.makeMeasureSpec(ui.px(WIDE), MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
        int w = ui.px(WIDE), h = card.getMeasuredHeight(), m = ui.px(12);
        float left = Math.max(m, Math.min(to.getWidth() - w - m, x - w / 2f));
        float up = y - h - ui.px(36);
        if (up < top + m) up = Math.min(y + ui.px(36), to.getHeight() - bottom - h - m);
        card.setTranslationX(left);
        card.setTranslationY(up);
        card.setPivotX(Math.max(0, Math.min(w, x - left)));
        card.setPivotY(up > y ? 0 : h);
        if (turbo) return;
        step(0);
        spring.to(1, 0);
    }

    void close() {
        if (leaving || getParent() == null) return;
        leaving = true;
        if (turbo) {
            ((FrameLayout) getParent()).removeView(this);
            return;
        }
        spring.tune(.2f, 1);
        spring.to(0, 0, () -> { if (getParent() != null) ((FrameLayout) getParent()).removeView(this); });
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (leaving) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) close();
        return true;
    }
}

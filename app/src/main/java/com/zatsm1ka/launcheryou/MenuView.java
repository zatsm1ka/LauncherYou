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

    MenuView(Ui ui) {
        super(ui.a);
        this.ui = ui;
        card = ui.column();
        card.setBackground(ui.shape(ui.p.card, 24));
        card.setPadding(0, ui.px(8), 0, ui.px(8));
        card.setElevation(ui.px(8));
        card.setClickable(true);
        addView(card, new LayoutParams(ui.px(236), -2));
    }

    MenuView add(String icon, String name, Runnable run) {
        LinearLayout r = ui.row();
        r.setMinimumHeight(ui.px(52));
        r.setPadding(ui.px(18), 0, ui.px(18), 0);
        r.addView(new Ui.IconView(ui.a, icon, ui.p.primary), new LinearLayout.LayoutParams(ui.px(24), ui.px(24)));
        TextView t = ui.text(name, 16, ui.p.text, false);
        t.setPadding(ui.px(16), 0, 0, 0);
        t.setGravity(Gravity.CENTER_VERTICAL);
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
        card.measure(MeasureSpec.makeMeasureSpec(ui.px(236), MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
        int w = ui.px(236), h = card.getMeasuredHeight(), m = ui.px(12);
        float left = Math.max(m, Math.min(to.getWidth() - w - m, x - w / 2f));
        float up = y - h - ui.px(36);
        if (up < top + m) up = Math.min(y + ui.px(36), to.getHeight() - bottom - h - m);
        card.setTranslationX(left);
        card.setTranslationY(up);
        card.setAlpha(0);
        card.animate().alpha(1).setDuration(110).start();
    }

    void close() {
        if (getParent() != null) ((FrameLayout) getParent()).removeView(this);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) close();
        return true;
    }
}

package com.zatsm1ka.launcheryou;

import android.graphics.RectF;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.List;

/** An open folder: a card that grows out of its icon and goes back into it. */
final class FolderView extends FrameLayout {
    final Item item;
    private final HomeView home;
    private final LinearLayout card;
    private final GridLayout grid;
    private final RectF from;
    private final Spring spring;
    private final Spring.Step told;
    private final boolean turbo;
    private final EditText title;
    private final String before;
    float open;

    /** @param told gets every value of the opening and -1 when the folder is gone */
    FolderView(HomeView home, HomeActivity a, Ui ui, Cfg cfg, Item item, RectF from, int top, int bottom, Spring.Step told) {
        super(a);
        this.home = home;
        this.item = item;
        this.from = from;
        this.told = told;
        turbo = cfg.turbo;
        before = item.label;
        setClickable(true);
        card = ui.column();
        card.setBackground(ui.shape(ui.p.card, 32));
        card.setPadding(ui.px(14), ui.px(16), ui.px(14), ui.px(14));
        card.setClickable(true);
        card.setFocusableInTouchMode(true);
        card.setElevation(ui.px(6));
        title = new EditText(a);
        title.setText(item.label);
        title.setTextSize(21);
        title.setTextColor(ui.p.text);
        title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setSingleLine();
        title.setBackground(null);
        title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        title.setSelectAllOnFocus(true);
        title.setContentDescription(Str.s(R.string.folder_name));
        card.addView(title, new LinearLayout.LayoutParams(-1, ui.px(48)));
        grid = new GridLayout(a);
        List<App> apps = home.apps(item);
        boolean tablet = Cfg.wide(a);
        int cols = tablet ? Math.min(5, Math.max(3, apps.size() > 12 ? 5 : apps.size() > 6 ? 4 : 3)) : Math.min(4, Math.max(3, apps.size() > 9 ? 4 : 3));
        int availW = a.getResources().getDisplayMetrics().widthPixels;
        int wide = Math.min(availW - ui.px(40), ui.px(tablet ? 480 : 380));
        grid.setColumnCount(cols);
        for (App x : apps) {
            Cell c = new Cell(a, cfg, true, ui.p.text, false, false, 0);
            c.set(x, "");
            c.setOnClickListener(v -> a.launch(x, v));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = (wide - ui.px(28)) / cols;
            lp.height = c.need() + ui.px(20);
            grid.addView(c, lp);
        }
        int maxH = Math.min(ui.px(tablet ? 460 : 380), Math.max(ui.px(160), a.getResources().getDisplayMetrics().heightPixels - top - bottom - ui.px(150)));
        ScrollView s = new ScrollView(a) {
            @Override
            protected void onMeasure(int w, int h) { super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST)); }
        };
        s.setVerticalScrollBarEnabled(false);
        s.addView(grid);
        card.addView(s, new LinearLayout.LayoutParams(-1, -2));
        LayoutParams lp = new LayoutParams(wide, -2, Gravity.CENTER);
        addView(card, lp);
        card.setAlpha(0);
        spring = new Spring(cfg.motion == 2 ? .24f : .32f, cfg.motion == 1 ? .88f : 1, 0, this::step);
    }

    private void step(float v) {
        open = Math.max(0, Math.min(1, v));
        if (card.getWidth() > 0) {
            float k = from.width() / card.getWidth(), s = k + (1 - k) * v;
            card.setScaleX(s);
            card.setScaleY(s);
            card.setTranslationX((from.centerX() - card.getLeft() - card.getWidth() / 2f) * (1 - v));
            card.setTranslationY((from.centerY() - card.getTop() - card.getHeight() / 2f) * (1 - v));
        }
        card.setAlpha(Math.min(1, open * 3.5f));
        HomeView.fast(card, v != 1);
        told.to(open);
    }

    void show(boolean on) {
        if (!on) keep();
        if (turbo) {
            post(() -> {
                step(on ? 1 : 0);
                if (!on) gone();
            });
            return;
        }
        // the card has to know its size before it grows
        post(() -> spring.to(on ? 1 : 0, 0, on ? null : this::gone));
    }

    /** The name is saved when the folder closes. */
    private void keep() {
        String now = title.getText().toString().trim();
        if (title.hasFocus()) {
            ((android.view.inputmethod.InputMethodManager) getContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(getWindowToken(), 0);
            title.clearFocus();
        }
        if (now.isEmpty() || now.equals(before) || !item.folder) return;
        item.label = now;
        Store.get(getContext()).save();
    }

    void gone() {
        if (getParent() == null) return;
        keep();
        spring.stop();
        open = 0;
        ((ViewGroup) getParent()).removeView(this);
        told.to(-1);
    }

    /** The app under this point of the screen. */
    Cell under(float x, float y) {
        int[] me = new int[2];
        home.getLocationInWindow(me);
        for (int i = 0; i < grid.getChildCount(); i++) if (HomeView.on(grid.getChildAt(i), x + me[0], y + me[1])) return (Cell) grid.getChildAt(i);
        return null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) show(false);
        return true;
    }
}

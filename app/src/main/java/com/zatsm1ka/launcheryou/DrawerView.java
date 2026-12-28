package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** All apps with search. Always laid out and only moved, so opening it costs nothing. */
final class DrawerView extends FrameLayout {
    private final HomeActivity a;
    private final Ui ui;
    private final Cfg cfg;
    private final GridView grid;
    private final EditText search;
    private final TextView empty;
    private final LinearLayout column;
    private List<App> shown = Collections.emptyList();
    /** 0 closed, 1 open. */
    float open;

    DrawerView(HomeActivity a, Ui ui, Cfg cfg) {
        super(a);
        this.a = a;
        this.ui = ui;
        this.cfg = cfg;
        setBackgroundColor(Art.fade(ui.page(), 238));
        setClickable(true);
        // the sheet takes the focus itself, so the keyboard waits for a touch on the search
        setFocusableInTouchMode(true);
        setDescendantFocusability(FOCUS_BEFORE_DESCENDANTS);
        setDefaultFocusHighlightEnabled(false);
        column = ui.column();
        addView(column, new LayoutParams(-1, -1));

        LinearLayout bar = ui.row();
        bar.setBackground(ui.shape(ui.p.card, 28));
        bar.setPadding(ui.px(18), 0, ui.px(8), 0);
        bar.addView(new Ui.IconView(a, Art.SEARCH, ui.p.primary), new LinearLayout.LayoutParams(ui.px(24), ui.px(24)));
        search = new EditText(a);
        search.setHint("Найти приложение");
        search.setTextSize(17);
        search.setTextColor(ui.p.text);
        search.setHintTextColor(ui.p.text2);
        search.setBackground(null);
        search.setSingleLine();
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setPadding(ui.px(14), 0, ui.px(8), 0);
        bar.addView(search, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ui.px(56));
        lp.setMargins(ui.px(16), ui.px(12), ui.px(16), ui.px(8));
        column.addView(bar, lp);

        grid = new GridView(a);
        grid.setNumColumns(cfg.drawerCols);
        grid.setSelector(new ColorDrawable(0));
        grid.setVerticalScrollBarEnabled(false);
        grid.setOverScrollMode(OVER_SCROLL_NEVER);
        grid.setClipToPadding(false);
        grid.setAdapter(adapter);
        grid.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView v, int state) { if (state == SCROLL_STATE_TOUCH_SCROLL) keyboard(false); }

            @Override
            public void onScroll(AbsListView v, int first, int count, int total) {}
        });
        FrameLayout box = new FrameLayout(a);
        box.addView(grid, new LayoutParams(-1, -1));
        empty = ui.text("Ничего не нашлось", 17, ui.onPage(), false);
        empty.setGravity(Gravity.CENTER_HORIZONTAL);
        empty.setPadding(0, ui.px(48), 0, 0);
        empty.setVisibility(GONE);
        box.addView(empty, new LayoutParams(-1, -2));
        column.addView(box, new LinearLayout.LayoutParams(-1, 0, 1));

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int b, int c, int d) {}

            @Override
            public void onTextChanged(CharSequence s, int b, int c, int d) {}

            @Override
            public void afterTextChanged(Editable s) { fill(); }
        });
        search.setOnEditorActionListener((v, action, event) -> {
            if (!shown.isEmpty() && search.length() > 0) a.launch(shown.get(0), grid.getChildAt(0));
            return true;
        });
    }

    void insets(int top, int bottom) {
        column.setPadding(0, top, 0, 0);
        grid.setPadding(ui.px(cfg.side), ui.px(4), ui.px(cfg.side), bottom + ui.px(16));
    }

    void fill() {
        String q = Search.plain(search.getText().toString());
        List<App> all = Store.get(a).apps;
        if (q.isEmpty()) {
            shown = all;
        } else {
            List<App> out = new ArrayList<>();
            for (int rank = 0; rank < 6; rank++) for (App x : all) if (Search.best(x.search, q) == rank) out.add(x);
            shown = out;
        }
        empty.setVisibility(shown.isEmpty() && !all.isEmpty() ? VISIBLE : GONE);
        adapter.notifyDataSetChanged();
        if (!q.isEmpty()) grid.setSelection(0);
    }

    /** Moves the sheet: called for every frame of the gesture. */
    void open(float v) {
        open = Math.max(0, Math.min(1, v));
        setTranslationY((1 - open) * getHeight());
        int now = open > 0 ? VISIBLE : INVISIBLE;
        if (getVisibility() != now) {
            if (now == INVISIBLE) keyboard(false);
            setVisibility(now);
            if (now == VISIBLE) requestFocus();
        }
        if (open == 0) {
            if (search.length() > 0) search.setText("");
            grid.setSelection(0);
        }
    }

    void keyboard(boolean on) {
        InputMethodManager m = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (on) {
            search.requestFocus();
            m.showSoftInput(search, 0);
        } else if (search.hasFocus()) {
            m.hideSoftInputFromWindow(getWindowToken(), 0);
            requestFocus();
        }
    }

    boolean atTop() { return grid.getChildCount() == 0 || grid.getFirstVisiblePosition() == 0 && grid.getChildAt(0).getTop() >= grid.getPaddingTop(); }

    /** The app under this point of the window. */
    Cell under(float x, float y) {
        int[] at = new int[2];
        grid.getLocationInWindow(at);
        for (int i = 0; i < grid.getChildCount(); i++) {
            View v = grid.getChildAt(i);
            float a = x - at[0], b = y - at[1];
            if (b >= 0 && a >= v.getLeft() && a < v.getRight() && b >= v.getTop() && b < v.getBottom()) return (Cell) v;
        }
        return null;
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override
        public int getCount() { return shown.size(); }

        @Override
        public Object getItem(int n) { return shown.get(n); }

        @Override
        public long getItemId(int n) { return n; }

        @Override
        public View getView(int n, View old, ViewGroup to) {
            Cell v = (Cell) old;
            if (v == null) {
                v = new Cell(a, cfg, true, ui.onPage(), false);
                v.setLayoutParams(new AbsListView.LayoutParams(-1, v.need() + ui.px(22)));
                v.setOnClickListener(x -> a.launch(((Cell) x).app, x));
            }
            v.set(shown.get(n), "");
            return v;
        }
    };
}

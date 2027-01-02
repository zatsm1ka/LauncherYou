package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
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
    private final LinearLayout bar;
    private final EditText search;
    private final TextView empty;
    private final LinearLayout column;
    private final LinearLayout often;
    private final TextView answer;
    private final android.widget.HorizontalScrollView belt;
    private final LinearLayout pills;
    private String drawn = "";
    /** The open folder, null for all apps; the one marked in the row of folders, which waits until a swipe is over. */
    private Shelf shelf, marked;
    /** Everything under the row of folders, and a picture of it that leaves while the next folder comes. */
    private final LinearLayout sheet;
    private final Ghost ghost;
    private final Letters letters;
    private List<App> shown = Collections.emptyList();
    private int left, right, bottom, cols;
    private final int shade;
    /** 0 closed, 1 open. */
    float open;

    DrawerView(HomeActivity a, Ui ui, Cfg cfg) {
        super(a);
        this.a = a;
        this.ui = ui;
        this.cfg = cfg;
        shade = cfg.back == Cfg.SOLID ? 255 : cfg.back == Cfg.BLUR && a.blurs() && !cfg.turbo ? Math.min(150, cfg.veil * 255 / 100) : cfg.veil * 255 / 100;
        // the sheet takes the focus itself, so the keyboard waits for a touch on the search
        setFocusableInTouchMode(true);
        setDescendantFocusability(FOCUS_BEFORE_DESCENDANTS);
        setDefaultFocusHighlightEnabled(false);
        column = ui.column();
        addView(column, new LayoutParams(-1, -1));

        bar = ui.row();
        bar.setBackground(ui.shape(ui.p.card, 28));
        bar.setPadding(ui.px(18), 0, ui.px(8), 0);
        bar.addView(new Ui.IconView(a, Art.SEARCH, ui.p.primary), new LinearLayout.LayoutParams(ui.px(24), ui.px(24)));
        search = new EditText(a);
        search.setHint(Str.s(R.string.find_app));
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

        answer = ui.text("", 26, ui.p.primary, true);
        answer.setBackground(ui.shape(ui.p.card, 24));
        answer.setPadding(ui.px(20), ui.px(14), ui.px(20), ui.px(14));
        answer.setVisibility(GONE);
        answer.setOnClickListener(v -> a.copy(answer.getTag().toString()));
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(-1, -2);
        la.setMargins(ui.px(16), 0, ui.px(16), ui.px(8));
        column.addView(answer, la);

        belt = new android.widget.HorizontalScrollView(a);
        belt.setHorizontalScrollBarEnabled(false);
        belt.setOverScrollMode(OVER_SCROLL_NEVER);
        belt.setClipToPadding(false);
        belt.setPadding(ui.px(16), 0, ui.px(10), 0);
        pills = ui.row();
        belt.addView(pills);
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(-1, -2);
        lb.bottomMargin = ui.px(8);
        column.addView(belt, lb);

        often = ui.row();
        often.setPadding(ui.px(8), ui.px(10), ui.px(8), ui.px(6));
        often.setBackground(ui.shape(Art.fade(ui.p.card, 170), 26));
        LinearLayout.LayoutParams lo = new LinearLayout.LayoutParams(-1, -2);
        lo.setMargins(ui.px(10), 0, ui.px(10), ui.px(6));
        sheet = ui.column();
        sheet.addView(often, lo);
        ghost = new Ghost();
        ghost.setVisibility(GONE);
        FrameLayout stack = new FrameLayout(a);
        stack.addView(sheet, new LayoutParams(-1, -1));
        stack.addView(ghost, new LayoutParams(-1, -1));
        column.addView(stack, new LinearLayout.LayoutParams(-1, 0, 1));

        cols = cfg.drawerCols;
        grid = new GridView(a);
        grid.setNumColumns(cols);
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
        LayoutParams lg = new LayoutParams(-1, -1);
        letters = new Letters();
        if (cfg.letters) lg.rightMargin = ui.px(26);
        box.addView(grid, lg);
        if (cfg.letters) box.addView(letters, new LayoutParams(ui.px(110), -1, Gravity.RIGHT));
        empty = ui.text(Str.s(R.string.nothing_found), 17, ui.onPage(), false);
        empty.setGravity(Gravity.CENTER_HORIZONTAL);
        empty.setPadding(0, ui.px(48), 0, 0);
        empty.setVisibility(GONE);
        box.addView(empty, new LayoutParams(-1, -2));
        sheet.addView(box, new LinearLayout.LayoutParams(-1, 0, 1));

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
            else if (answer.getVisibility() == VISIBLE) answer.performClick();
            return true;
        });
    }

    void insets(int left, int top, int right, int bottom) {
        this.left = left;
        this.right = right;
        this.bottom = bottom;
        column.setPadding(left, top, right, 0);
        int availW = Math.max(1, a.getResources().getDisplayMetrics().widthPixels - left - right);
        int availH = Math.max(1, a.getResources().getDisplayMetrics().heightPixels);
        int tabletMargin = Cfg.wide(a) && availW > ui.px(760) ? Math.min(ui.px(96), (availW - ui.px(720)) / 4) : 0;
        int nextCols = Cfg.wide(a) && availW > availH
                ? Math.min(Cfg.MOST, Math.max(cfg.drawerCols, Math.round((availW - 2 * tabletMargin) / (float) ui.px(108))))
                : cfg.drawerCols;
        if (nextCols != cols) {
            cols = nextCols;
            grid.setNumColumns(cols);
            habits(search.length() == 0 && shelf == null);
        }
        int barMargin = tabletMargin > 0 ? Math.max(ui.px(16) + tabletMargin, (availW - ui.px(640)) / 2) : ui.px(16);
        LinearLayout.LayoutParams bLp = (LinearLayout.LayoutParams) bar.getLayoutParams();
        bLp.setMargins(barMargin, ui.px(12), barMargin, ui.px(8));
        bar.setLayoutParams(bLp);
        LinearLayout.LayoutParams aLp = (LinearLayout.LayoutParams) answer.getLayoutParams();
        aLp.setMargins(barMargin, 0, barMargin, ui.px(8));
        answer.setLayoutParams(aLp);
        belt.setPadding(ui.px(16) + tabletMargin, 0, ui.px(10) + tabletMargin, 0);
        LinearLayout.LayoutParams oLp = (LinearLayout.LayoutParams) often.getLayoutParams();
        oLp.setMargins(ui.px(10) + tabletMargin, 0, ui.px(10) + tabletMargin, ui.px(6));
        often.setLayoutParams(oLp);
        grid.setPadding(ui.px(cfg.side) + tabletMargin, ui.px(4), ui.px(cfg.side) + tabletMargin, bottom + ui.px(16));
    }

    void fill() {
        String q = Search.plain(search.getText().toString());
        List<App> all = new ArrayList<>();
        for (App x : Store.get(a).apps) if (!x.hidden) all.add(x);
        String sum = Calc.count(search.getText().toString());
        answer.setVisibility(sum == null ? GONE : VISIBLE);
        answer.setText(sum == null ? "" : "= " + sum);
        answer.setTag(sum);
        belt(q.isEmpty());
        Shelf in = q.isEmpty() ? shelf : null;
        habits(q.isEmpty() && in == null);
        letters.setVisibility(q.isEmpty() && in == null ? VISIBLE : GONE);
        if (in != null) {
            shown = Store.get(a).on(in);
        } else if (q.isEmpty()) {
            shown = all;
            if (cfg.shelves && cfg.shelfOnly) {
                shown = new ArrayList<>();
                for (App x : all) if (!shelved(x)) shown.add(x);
            }
        } else {
            List<App> out = new ArrayList<>();
            for (int rank = 0; rank < 6; rank++) for (App x : all) if (Search.best(x.search, q) == rank) out.add(x);
            shown = out;
        }
        empty.setText(Str.s(in == null ? R.string.nothing_found : R.string.shelf_empty));
        empty.setVisibility(shown.isEmpty() && !all.isEmpty() && sum == null && (in != null || !q.isEmpty()) ? VISIBLE : GONE);
        letters.collect();
        adapter.notifyDataSetChanged();
        if (!q.isEmpty()) grid.setSelection(0);
    }

    private boolean shelved(App x) {
        for (Shelf s : Store.get(a).shelves) if (s.has(x.key, x.group)) return true;
        return false;
    }

    /** The folders. Made again only when something in them is different. */
    private void belt(boolean on) {
        belt.setVisibility(on && cfg.shelves ? VISIBLE : GONE);
        if (!on || !cfg.shelves) return;
        List<Shelf> all = Store.get(a).shelves;
        List<List<App>> in = new ArrayList<>();
        StringBuilder now = new StringBuilder().append(all.indexOf(marked));
        for (Shelf s : all) {
            List<App> four = Store.get(a).on(s);
            if (four.size() > 4) four = four.subList(0, 4);
            in.add(four);
            now.append('\n').append(ShelvesActivity.title(s));
            for (App x : four) now.append(' ').append(System.identityHashCode(x.menu));
        }
        if (now.toString().equals(drawn)) return;
        drawn = now.toString();
        pills.removeAllViews();
        if (!all.isEmpty()) pill(Str.s(R.string.shelf_all), null, marked == null, null, () -> go(null));
        for (int i = 0; i < all.size(); i++) {
            Shelf s = all.get(i);
            pill(ShelvesActivity.title(s), in.get(i), marked == s, s, () -> go(shelf == s ? null : s));
        }
        pill(all.isEmpty() ? "+ " + Str.s(R.string.new_shelf) : "+", null, false, null, () -> a.shelf(ShelvesActivity.NEW, null)).setContentDescription(Str.s(R.string.new_shelf));
    }

    private TextView pill(String name, List<App> in, boolean on, Shelf s, Runnable run) {
        TextView t = ui.chip(name, on, v -> run.run());
        t.setSingleLine();
        t.setMinWidth(ui.px(48));
        t.setPadding(ui.px(16), 0, ui.px(16), 0);
        t.setTag(s);
        if (in != null && !in.isEmpty()) {
            int w = ui.px(28);
            float one = w * .47f;
            android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, w, android.graphics.Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            for (int i = 0; i < in.size(); i++) {
                if (in.get(i).menu == null) continue;
                // two stand across, larger than four
                float size = in.size() == 1 ? w : in.size() == 2 ? w * .62f : one, x = i % 2 * (w - size), y = (in.size() == 2 ? i : i / 2) * (w - size);
                c.drawBitmap(in.get(i).menu, null, new android.graphics.RectF(x, y, x + size, y + size), p);
            }
            t.setCompoundDrawablesWithIntrinsicBounds(new android.graphics.drawable.BitmapDrawable(getResources(), b), null, null, null);
            t.setCompoundDrawablePadding(ui.px(8));
            t.setPadding(ui.px(12), 0, ui.px(16), 0);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, ui.px(48));
        lp.rightMargin = ui.px(6);
        pills.addView(t, lp);
        return t;
    }

    private void go(Shelf to) {
        settle();
        if (to == shelf) return;
        List<Shelf> all = Store.get(a).shelves;
        if (cfg.turbo || getWidth() == 0) {
            shelf = marked = to;
            fill();
            grid.setSelection(0);
            return;
        }
        // it comes from the side where its name stands
        turn(to, all.indexOf(to) > all.indexOf(shelf) ? 1 : -1);
        marked = to;
        fill();
        reveal();
        slide.to(1, 0, this::settled);
    }

    // --- From folder to folder by a swipe, as in Telegram

    /** 0 the old folder, 1 the new one. */
    private final Spring slide = new Spring(.36f, 1, 0, this::slid);
    private int way;
    private Shelf before;

    /** Can a sideways swipe that begins here change the folder? */
    boolean swipes(float y) {
        if (!cfg.shelves || search.length() > 0 || Store.get(a).shelves.isEmpty()) return false;
        int[] at = new int[2];
        sheet.getLocationInWindow(at);
        return y >= at[1];
    }

    /** @param way 1 to the next folder, -1 to the one before. @return false at the end of the row */
    boolean turn(int way) {
        settle();
        List<Shelf> all = Store.get(a).shelves;
        int to = all.indexOf(shelf) + way;
        if (to < -1 || to >= all.size()) return false;
        turn(to < 0 ? null : all.get(to), way);
        return true;
    }

    private void turn(Shelf to, int way) {
        keyboard(false);
        this.way = way;
        before = shelf;
        ghost.take(sheet);
        shelf = to;
        fill();
        grid.setSelection(0);
        slide.set(0);
    }

    /** The finger has gone so far since the swipe began. */
    void drag(float dx) { slide.set(Math.max(0, Math.min(1, -dx * way / Math.max(1, getWidth())))); }

    /** The finger is lifted. @param speed of the finger in pixels a second */
    void drop(float speed) {
        if (ghost.getVisibility() != VISIBLE) return;
        float v = -speed * way / Math.max(1, getWidth());
        boolean on = Math.abs(v) > .6f ? v > 0 : slide.value > .32f;
        if (on) {
            marked = shelf;
            fill();
            reveal();
            slide.to(1, Math.max(0, v), this::settled);
        } else slide.to(0, Math.min(0, v), () -> {
            shelf = before;
            fill();
            settled();
        });
    }

    private void slid(float v) {
        float w = getWidth();
        ghost.setTranslationX(-way * v * w);
        sheet.setTranslationX(way * (1 - v) * w);
    }

    private void settled() {
        ghost.leave();
        before = null;
        sheet.setTranslationX(0);
    }

    /** Ends a movement at once, where it was going. */
    void settle() {
        if (ghost.getVisibility() != VISIBLE) return;
        slide.stop();
        if (shelf != marked) {
            shelf = marked;
            fill();
        }
        settled();
    }

    /** The marked name comes into view. */
    private void reveal() {
        belt.post(() -> {
            for (int i = 0; i < pills.getChildCount(); i++) {
                View v = pills.getChildAt(i);
                if (v.isSelected()) belt.smoothScrollTo(v.getLeft() - (belt.getWidth() - v.getWidth()) / 2, 0);
            }
        });
    }

    /** The folder that leaves, as one picture. */
    private final class Ghost extends View {
        private android.graphics.Bitmap picture;

        Ghost() { super(DrawerView.this.a); }

        void take(View v) {
            if (v.getWidth() == 0 || v.getHeight() == 0) return;
            if (picture == null || picture.getWidth() != v.getWidth() || picture.getHeight() != v.getHeight()) picture = android.graphics.Bitmap.createBitmap(v.getWidth(), v.getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
            else picture.eraseColor(0);
            v.draw(new Canvas(picture));
            setVisibility(VISIBLE);
            invalidate();
        }

        /** Nothing is kept in memory for the next time. */
        void leave() {
            setVisibility(GONE);
            picture = null;
        }

        @Override
        protected void onDraw(Canvas c) { if (picture != null) c.drawBitmap(picture, 0, 0, null); }
    }

    Shelf shelf() { return search.length() > 0 ? null : shelf; }

    /** @return false when no folder is open */
    boolean closeShelf() {
        if (shelf() == null) return false;
        go(null);
        return true;
    }

    /** The folder under this point of the window. */
    Shelf shelf(float x, float y) {
        if (belt.getVisibility() != VISIBLE) return null;
        int[] at = new int[2];
        for (int i = 0; i < pills.getChildCount(); i++) {
            View v = pills.getChildAt(i);
            v.getLocationInWindow(at);
            if (x >= at[0] && x < at[0] + v.getWidth() && y >= at[1] && y < at[1] + v.getHeight()) return (Shelf) v.getTag();
        }
        return null;
    }

    /** The row of apps that are opened most. */
    private void habits(boolean on) {
        int nCols = cols > 0 ? cols : cfg.drawerCols;
        List<App> list = on && cfg.often ? Store.get(a).often(nCols) : Collections.<App>emptyList();
        often.setVisibility(list.size() < 3 ? GONE : VISIBLE);
        if (list.size() < 3) return;
        while (often.getChildCount() > nCols) often.removeViewAt(0);
        for (int i = 0; i < nCols; i++) {
            Cell c = (Cell) often.getChildAt(i);
            if (c == null) {
                c = new Cell(a, cfg, true, ui.onPage(), false, true, 0);
                c.setOnClickListener(x -> a.launch(((Cell) x).app, x));
                often.addView(c, new LinearLayout.LayoutParams(0, c.need() + ui.px(8), 1));
            }
            c.setVisibility(i < list.size() ? VISIBLE : INVISIBLE);
            if (i < list.size()) c.set(list.get(i), "");
        }
    }

    /** Moves the sheet: called for every frame of the gesture. */
    void open(float v) {
        open = Math.max(0, Math.min(1, v));
        // the shade comes first, over the home screen, then the apps appear on their way up
        setBackgroundColor(Art.fade(ui.page(), Math.round(shade * Math.max(0, Math.min(1, (open - .117f) / .283f)))));
        column.setTranslationY((1 - open) * getHeight());
        column.setAlpha(Math.max(0, Math.min(1, (open - .4f) / .4f)));
        HomeView.fast(column, open > 0 && open < 1);
        setClickable(open > .5f);
        int now = open > 0 ? VISIBLE : INVISIBLE;
        if (getVisibility() != now) {
            if (now == INVISIBLE) keyboard(false);
            setVisibility(now);
            if (now == VISIBLE) requestFocus();
        }
        if (open == 0) {
            settle();
            if (shelf != null) {
                shelf = marked = null;
                fill();
            }
            belt.scrollTo(0, 0);
            if (search.length() > 0) search.setText("");
            grid.setSelection(0);
            habits(true);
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

    void dots() {
        for (int i = 0; i < grid.getChildCount(); i++) grid.getChildAt(i).invalidate();
        for (int i = 0; i < often.getChildCount(); i++) often.getChildAt(i).invalidate();
    }

    boolean atTop() { return grid.getChildCount() == 0 || grid.getFirstVisiblePosition() == 0 && grid.getChildAt(0).getTop() >= grid.getPaddingTop(); }

    /** The icon of this app that can be seen now. @param first the one to prefer: an app may stand here twice */
    Cell cell(String key, Cell first) {
        if (shows(first, key)) return first;
        for (ViewGroup g : new ViewGroup[]{often, grid}) {
            if (g.getVisibility() != VISIBLE) continue;
            for (int i = 0; i < g.getChildCount(); i++) if (shows((Cell) g.getChildAt(i), key)) return (Cell) g.getChildAt(i);
        }
        return null;
    }

    private boolean shows(Cell c, String key) {
        return c != null && c.app != null && c.app.key.equals(key) && c.getVisibility() == VISIBLE && (c.getParent() == grid || c.getParent() == often && often.getVisibility() == VISIBLE);
    }

    /** The app under this point of the window. */
    Cell under(float x, float y) {
        int[] at = new int[2];
        grid.getLocationInWindow(at);
        if (often.getVisibility() == VISIBLE) for (int i = 0; i < often.getChildCount(); i++) {
            Cell v = (Cell) often.getChildAt(i);
            if (v.getVisibility() == VISIBLE && HomeView.on(v, x, y)) return v;
        }
        for (int i = 0; i < grid.getChildCount(); i++) {
            View v = grid.getChildAt(i);
            float a = x - at[0], b = y - at[1];
            if (b >= 0 && a >= v.getLeft() && a < v.getRight() && b >= v.getTop() && b < v.getBottom()) return (Cell) v;
        }
        return null;
    }

    /** The alphabet at the side: a finger on a letter goes straight to it. */
    private final class Letters extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<String> names = new ArrayList<>();
        private final List<Integer> places = new ArrayList<>();
        private int now = -1;

        Letters() {
            super(DrawerView.this.a);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        }

        void collect() {
            names.clear();
            places.clear();
            for (int i = 0; i < shown.size(); i++) {
                String s = shown.get(i).label.trim();
                String l = s.isEmpty() || !Character.isLetter(s.charAt(0)) ? "#" : s.substring(0, 1).toUpperCase(java.util.Locale.getDefault());
                if (names.contains(l)) continue;
                names.add(l);
                places.add(i);
            }
            invalidate();
        }

        private float step() { return Math.min(ui.px(24), (getHeight() - bottom - ui.px(24)) / (float) Math.max(1, names.size())); }

        private float first() { return (getHeight() - bottom - step() * names.size()) / 2; }

        @Override
        protected void onDraw(Canvas c) {
            if (names.size() < 2) return;
            float step = step(), y = first(), x = getWidth() - ui.px(15);
            paint.setColor(ui.p.card);
            c.drawRoundRect(x - ui.px(11), y - ui.px(6), x + ui.px(11), y + step * names.size() + ui.px(6), ui.px(11), ui.px(11), paint);
            paint.setTextSize(Math.min(ui.px(12), step * .8f));
            for (int i = 0; i < names.size(); i++) {
                float cy = y + step * (i + .5f);
                if (i == now) {
                    paint.setColor(ui.p.primary);
                    c.drawCircle(x, cy, Math.min(ui.px(11), step / 2 + ui.px(1)), paint);
                }
                paint.setColor(i == now ? ui.p.onPrimary : ui.p.text2);
                c.drawText(names.get(i), x, cy + paint.getTextSize() * .36f, paint);
            }
            if (now < 0 || now >= names.size()) return;
            float r = ui.px(32), cx = ui.px(34), cy = Math.max(r, Math.min(getHeight() - r, y + step * (now + .5f)));
            paint.setColor(ui.p.primary);
            c.drawCircle(cx, cy, r, paint);
            paint.setColor(ui.p.onPrimary);
            paint.setTextSize(ui.px(32));
            c.drawText(names.get(now), cx, cy + ui.px(11), paint);
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            boolean down = e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN;
            if (down && e.getX() < getWidth() - ui.px(28) || names.isEmpty()) return false;
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP || e.getActionMasked() == android.view.MotionEvent.ACTION_CANCEL) {
                now = -1;
                invalidate();
                return true;
            }
            getParent().requestDisallowInterceptTouchEvent(true);
            int n = Math.max(0, Math.min(names.size() - 1, (int) ((e.getY() - first()) / step())));
            if (n != now) {
                now = n;
                grid.setSelection(places.get(n));
                performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                invalidate();
            }
            return true;
        }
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
                v = new Cell(a, cfg, true, ui.onPage(), false, true, 0);
                v.setLayoutParams(new AbsListView.LayoutParams(-1, v.need() + ui.px(22)));
                v.setOnClickListener(x -> a.launch(((Cell) x).app, x));
            }
            v.set(shown.get(n), "");
            return v;
        }
    };
}

package com.zatsm1ka.launcheryou;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** The home screen: pages, dock and drawer, all gestures and dragging. */
final class HomeView extends FrameLayout {
    private static final int NONE = 0, PAGES = 1, DRAWER = 2, CHILD = 3;

    private final HomeActivity a;
    private final Store store;
    private final Cfg cfg;
    private final Grid grid;
    final Ui ui;
    final DrawerView drawer;
    private final Plain pager;
    private FolderView folder;
    private final List<PageView> pages = new ArrayList<>();
    private PageView dock;
    private final Over over;
    private final int slop, fling, name;
    private int top, bottom;

    /** Page number, with a fraction while scrolling. */
    private float at;
    /** Pages, the drawer, icons on the way to new places, everything coming back from an app. */
    private final Spring paging, sheet, shuffle, arrival;
    private final List<View> movers = new ArrayList<>();
    private final List<float[]> ways = new ArrayList<>();
    private Item landed;
    private float landX, landY;
    private Launch launch;
    private long lastTap;

    private int mode;
    private float downX, downY, fromAt, fromOpen;
    private VelocityTracker speed;
    private boolean longWaits;
    private final Runnable longPress = this::longPress;

    // dragging
    private Item item;
    private App app;
    private View source;
    private boolean fresh, moved;
    private Bitmap picture;
    private float dragX, dragY, grabX, grabY;
    private int goalPage, goalX, goalY;
    private boolean goal;
    private Item swap;
    /** The icon lies right on another one: they become a folder. */
    private boolean join;
    /** The folder this icon is taken from. */
    private Item origin;
    private Spring lift;
    private int flip;
    private final Runnable flipper = this::flip;
    private ResizeView resize;

    HomeView(HomeActivity a, Cfg cfg) {
        super(a);
        this.a = a;
        this.cfg = cfg;
        store = Store.get(a);
        grid = cfg.grid();
        ui = new Ui(a);
        ViewConfiguration v = ViewConfiguration.get(a);
        slop = v.getScaledTouchSlop();
        fling = v.getScaledMinimumFlingVelocity() * 4;
        name = Look.lightWall(a) ? 0xFF1B1A1F : 0xFFFFFFFF;
        pager = new Plain(a);
        pager.setClipChildren(false);
        drawer = new DrawerView(a, ui, cfg);
        over = new Over();
        drawer.setVisibility(INVISIBLE);
        paging = cfg.spring(0, this::move);
        sheet = cfg.spring(0, this::open);
        shuffle = cfg.spring(0, this::shuffled);
        arrival = new Spring(cfg.swing() * 1.25f, Math.min(1, cfg.damping() + .02f), 1, this::arrived);
        lift = new Spring(.3f, .6f, 1, k -> over.invalidate());
    }

    /** Fades without an extra picture in memory: nothing overlaps inside. */
    private static final class Plain extends FrameLayout {
        Plain(android.content.Context c) { super(c); }

        @Override
        public boolean hasOverlappingRendering() { return false; }
    }

    private int px(float v) { return ui.px(v); }

    private int dockHeight() { return new Cell(a, cfg, false, name, true, false, 0).need() + px(24); }

    void insets(int top, int bottom) {
        if (this.top == top && this.bottom == bottom && getChildCount() > 0) return;
        this.top = top;
        this.bottom = bottom;
        drawer.insets(top, bottom);
        build();
    }

    // --- Views

    void build() {
        HashMap<Item, float[]> before = places();
        shuffle.stop();
        movers.clear();
        ways.clear();
        Grid.closeDock(store.items);
        cancelDrag();
        closeResize();
        for (PageView p : pages) p.removeAllViews();
        if (dock != null) dock.removeAllViews();
        pages.clear();
        pager.removeAllViews();
        if (drawer.getParent() == null) {
            addView(pager);
            addView(drawer, new LayoutParams(-1, -1));
            // above the drawer: an icon taken from it stays visible while the sheet goes down
            addView(over, new LayoutParams(-1, -1));
        }
        int h = dockHeight(), dots = px(22);
        LayoutParams lp = new LayoutParams(-1, -1);
        lp.setMargins(0, top + px(6), 0, bottom + h + dots + (cfg.card ? px(8) : 0));
        pager.setLayoutParams(lp);
        if (dock != null) removeView(dock);
        dock = new PageView(a, Item.DOCK, grid, px(cfg.card ? 22 : cfg.side), px(5));
        if (cfg.card) dock.card(Art.fade(ui.p.card, 225), px(12), px(32));
        LayoutParams d = new LayoutParams(-1, h, android.view.Gravity.BOTTOM);
        d.bottomMargin = bottom + (cfg.card ? px(8) : 0);
        addView(dock, 1, d);
        int n = Math.min(Grid.MAX_PAGES, Grid.pages(store.items));
        for (int i = 0; i < n; i++) addPage();
        for (Item i : store.items) {
            PageView p = i.page == Item.DOCK ? dock : i.page < pages.size() ? pages.get(i.page) : null;
            if (p != null) p.addView(view(i));
        }
        paging.stop();
        move(Math.max(0, Math.min(at, n - 1)));
        paging.value = at;
        depth();
        drawer.fill();
        if (!cfg.turbo && !before.isEmpty()) travel(before);
        landed = null;
    }

    private HashMap<Item, float[]> places() {
        HashMap<Item, float[]> out = new HashMap<>();
        if (dock == null || pages.isEmpty() || getWidth() == 0) return out;
        for (PageView p : new PageView[]{dock, pages.get(page())}) {
            for (int i = 0; i < p.getChildCount(); i++) {
                View v = p.getChildAt(i);
                out.put((Item) v.getTag(), new float[]{v.getLeft() + p.getTranslationX() + v.getTranslationX(), v.getTop() + v.getTranslationY() + (p == dock ? dock.getTop() : pager.getTop())});
            }
        }
        if (landed != null) out.put(landed, new float[]{landX, landY});
        return out;
    }

    /** Icons do not jump to their new places, they fly there. */
    private void travel(final HashMap<Item, float[]> before) {
        getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                getViewTreeObserver().removeOnPreDrawListener(this);
                HashMap<Item, float[]> now = places();
                for (PageView p : new PageView[]{dock, pages.get(page())}) {
                    for (int i = 0; i < p.getChildCount(); i++) {
                        View v = p.getChildAt(i);
                        float[] a = before.get(v.getTag()), b = now.get(v.getTag());
                        if (a == null && b != null && !before.isEmpty() && pop(v)) continue;
                        if (a == null || b == null || Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) < 2) continue;
                        movers.add(v);
                        ways.add(new float[]{a[0] - b[0], a[1] - b[1]});
                    }
                }
                if (!movers.isEmpty()) {
                    shuffle.set(1);
                    shuffle.to(0, 0);
                }
                return true;
            }
        });
    }

    /** Something new on the screen pops up. */
    private boolean pop(View v) {
        Spring s = new Spring(cfg.swing(), Math.min(.72f, cfg.damping()), .4f, k -> {
            v.setScaleX(k);
            v.setScaleY(k);
            v.setAlpha(Math.max(0, Math.min(1, (k - .4f) * 3)));
        });
        s.set(.4f);
        s.to(1, 0);
        return true;
    }

    private void shuffled(float v) {
        for (int i = 0; i < movers.size(); i++) {
            movers.get(i).setTranslationX(ways.get(i)[0] * v);
            movers.get(i).setTranslationY(ways.get(i)[1] * v);
        }
    }

    private void addPage() {
        PageView p = new PageView(a, pages.size(), grid, px(cfg.side), px(5));
        pages.add(p);
        pager.addView(p, new FrameLayout.LayoutParams(-1, -1));
    }

    private View view(Item i) {
        View v;
        if (i.widget) {
            v = a.widget(i);
        } else {
            Cell c = new Cell(a, cfg, i.page != Item.DOCK, name, true, false, Art.fade(ui.p.card, 215));
            show(c, i);
            c.setOnClickListener(x -> {
                App app = store.byKey.get(i.key);
                if (i.folder) openFolder(i, x);
                else if (app != null) a.launch(app, x);
            });
            v = c;
        }
        v.setTag(i);
        return v;
    }

    private void show(Cell c, Item i) {
        if (i.folder) c.folder(apps(i), i.label);
        else c.set(store.byKey.get(i.key), i.label);
    }

    List<App> apps(Item folder) {
        List<App> out = new ArrayList<>();
        for (String k : folder.keys()) if (store.byKey.get(k) != null) out.add(store.byKey.get(k));
        return out;
    }

    /** New names or pictures of apps: the views stay. */
    void apps() {
        for (int n = -1; n < pages.size(); n++) {
            PageView p = n < 0 ? dock : pages.get(n);
            if (p == null) continue;
            for (int i = 0; i < p.getChildCount(); i++) {
                if (p.getChildAt(i) instanceof Cell) show((Cell) p.getChildAt(i), (Item) p.getChildAt(i).getTag());
            }
        }
        drawer.fill();
    }

    int count() {
        int n = dock == null ? 0 : dock.getChildCount();
        for (PageView p : pages) n += p.getChildCount();
        return n;
    }

    int page() { return Math.max(0, Math.min(pages.size() - 1, Math.round(at))); }

    PageView pageView(int n) { return n == Item.DOCK ? dock : pages.get(n); }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (changed) {
            move(at);
            drawer.open(drawer.open);
        }
    }

    // --- Movement

    private void move(float to) {
        at = to;
        int w = getWidth();
        for (int i = 0; i < pages.size(); i++) {
            PageView p = pages.get(i);
            float x = (i - at) * w;
            p.setTranslationX(x);
            if (!cfg.turbo) {
                float off = w == 0 ? 0 : Math.min(1, Math.abs(x) / w);
                p.setScaleX(1 - .10f * off);
                p.setScaleY(1 - .10f * off);
                p.setAlpha(1 - .55f * off);
            }
            int now = Math.abs(x) < w || w == 0 ? VISIBLE : INVISIBLE;
            if (p.getVisibility() != now) p.setVisibility(now);
        }
        over.invalidate();
    }

    private void open(float v) {
        boolean was = drawer.open > .5f;
        drawer.open(v);
        // nothing is drawn under the open sheet
        int now = drawer.open == 1 ? INVISIBLE : VISIBLE;
        if (pager.getVisibility() != now) {
            pager.setVisibility(now);
            dock.setVisibility(now);
        }
        depth();
        over.invalidate();
        a.blur(cfg.back == Cfg.BLUR && !cfg.turbo ? drawer.open : 0);
        if (was != drawer.open > .5f) bars();
    }

    /** The home screen goes a little away while something lies above it. */
    private void depth() {
        float far = Math.max(drawer.open, Math.max(folder == null ? 0 : folder.open, launch == null ? 0 : launch.value()));
        if (cfg.turbo) far = 0;
        float k = 1 - .075f * far, alpha = Math.max(0, 1 - 1.25f * far);
        for (View v : new View[]{pager, dock}) {
            if (v == null) continue;
            v.setScaleX(k);
            v.setScaleY(k);
            v.setAlpha(alpha);
        }
    }

    /** Coming back from an app: the icons gather from the edges, the middle ones first. */
    void arrive() {
        if (cfg.turbo || pages.isEmpty()) return;
        arrival.set(0);
        arrival.to(1, 0);
    }

    private void arrived(float v) {
        if (pages.isEmpty() || dock == null) return;
        float cx = getWidth() / 2f, cy = getHeight() / 2f, all = Math.max(1, (float) Math.hypot(cx, cy));
        for (PageView p : new PageView[]{pages.get(page()), dock}) {
            float top = p == dock ? dock.getTop() : pager.getTop();
            for (int i = 0; i < p.getChildCount(); i++) {
                View c = p.getChildAt(i);
                float dx = (c.getLeft() + c.getRight()) / 2f - cx, dy = top + (c.getTop() + c.getBottom()) / 2f - cy;
                float d = (float) Math.hypot(dx, dy) / all, f = v == 1 ? 1 : Math.max(0, Math.min(1.08f, v * (1 + .5f * d) - .5f * d));
                c.setScaleX(.8f + .2f * f);
                c.setScaleY(.8f + .2f * f);
                c.setTranslationX(dx * .22f * (1 - f));
                c.setTranslationY(dy * .22f * (1 - f));
                c.setAlpha(c == hidden ? 0 : Math.max(0, Math.min(1, f * 1.4f)));
            }
        }
    }

    /** Dark or light system icons, whichever is readable now. */
    void bars() {
        boolean light = drawer.open > .5f ? Tone.lch(ui.page())[0] >= 55 : name != 0xFFFFFFFF;
        setSystemUiVisibility(SYSTEM_UI_FLAG_LAYOUT_STABLE | SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | (light ? SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
    }

    void openDrawer(boolean on) { openDrawer(on, 0); }

    private void openDrawer(boolean on, float speed) {
        if (cfg.turbo) sheet.set(on ? 1 : 0);
        else {
            sheet.value = drawer.open;
            sheet.to(on ? 1 : 0, speed);
        }
    }

    void goTo(int page) { goTo(page, 0); }

    private void goTo(int page, float speed) {
        int to = Math.max(0, Math.min(pages.size() - 1, page));
        if (cfg.turbo) paging.set(to);
        else {
            paging.value = at;
            paging.to(to, speed);
        }
    }

    /** The home button. */
    void home() {
        closeMenu();
        closeResize();
        if (folder != null) {
            closeFolder();
            return;
        }
        if (drawer.open > 0) openDrawer(false);
        else goTo(0);
    }

    /** The phone shows something else now: next time it starts from the page. */
    void rest() {
        closeMenu();
        closeResize();
        endLaunch();
        if (folder != null) folder.gone();
        sheet.stop();
        if (drawer.open > 0) open(0);
        depth();
    }

    // --- Starting an app: a card grows out of its icon. Coming back: the card goes into the same icon

    /** The app that lies over this screen, opened from here. */
    private String above;
    private Bitmap aboveIcon;
    private View hidden;

    /** @param r the icon in this view */
    void launch(App app, RectF r, boolean menu) {
        endLaunch();
        above = app.key;
        aboveIcon = menu ? app.menu : app.icon;
        launch = new Launch(aboveIcon, r);
        addView(launch, new LayoutParams(-1, -1));
        launch.spring.to(1, 0);
        // the app did not come: show the screen again
        final Launch mine = launch;
        postDelayed(() -> { if (launch == mine && !mine.closing) comeBack(); }, 3500);
    }

    boolean launching() { return launch != null; }

    /** The home screen is visible again. Called before its first frame. */
    void comeBack() {
        if (cfg.turbo || pages.isEmpty() || getWidth() == 0) {
            endLaunch();
            above = null;
            return;
        }
        String key = above;
        above = null;
        if (key == null) {
            endLaunch();
            arrive();
            return;
        }
        if (launch == null) {
            launch = new Launch(aboveIcon, new RectF());
            launch.spring.value = 1;
            addView(launch, new LayoutParams(-1, -1));
        }
        launch.close(home(key));
        arrive();
    }

    /** The icon of this app on the screen now, alone or in a folder. */
    private Cell home(String key) {
        Cell in = null;
        for (PageView p : new PageView[]{pages.get(page()), dock}) {
            for (int i = 0; i < p.getChildCount(); i++) {
                Item it = (Item) p.getChildAt(i).getTag();
                if (it.widget || !(p.getChildAt(i) instanceof Cell)) continue;
                if (it.key.equals(key)) return (Cell) p.getChildAt(i);
                if (it.folder && (" " + it.key + " ").contains(" " + key + " ")) in = (Cell) p.getChildAt(i);
            }
        }
        return in;
    }

    private void endLaunch() {
        if (hidden != null) hidden.setAlpha(1);
        hidden = null;
        if (launch == null) return;
        launch.spring.stop();
        removeView(launch);
        launch = null;
        depth();
    }

    /** Never takes touches: the icons under it answer at once, also in the middle of the movement. */
    private final class Launch extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Bitmap icon;
        private final RectF from, now = new RectF(), at = new RectF();
        private boolean closing, lost;
        private final Spring spring = new Spring(.36f, 1, 0, v -> {
            invalidate();
            depth();
        });

        Launch(Bitmap icon, RectF from) {
            super(a);
            this.icon = icon;
            this.from = new RectF(from);
        }

        float value() { return Math.max(0, Math.min(1, spring.value)); }

        void close(Cell to) {
            closing = true;
            if (to != null) {
                View p = (View) to.getParent();
                from.set(to.icon());
                from.offset(to.getLeft() + p.getLeft(), to.getTop() + (p == dock ? dock.getTop() : pager.getTop()));
                // a folder stays: the app melts into it
                lost = ((Item) to.getTag()).folder;
                if (!lost) {
                    hidden = to;
                    to.setAlpha(0);
                }
            } else {
                // not on this page: it goes down to where the drawer lives
                lost = true;
                float s = cfg.iconPx(a), x = getRootView().getWidth() / 2f, y = HomeView.this.getHeight() - s * 1.2f;
                from.set(x - s / 2, y - s / 2, x + s / 2, y + s / 2);
            }
            depth();
            spring.tune(cfg.swing() * .95f, cfg.motion == 1 ? .82f : 1);
            spring.to(0, 0, HomeView.this::endLaunch);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            // while closing the spring may go a little past the icon: the icon answers with a small squeeze
            float raw = spring.value, v = value(), w = getWidth(), h = getHeight();
            now.set(from.left * (1 - v), from.top * (1 - v), from.right + (w - from.right) * v, from.bottom + (h - from.bottom) * v);
            float r = Math.min(now.width(), now.height()) / 2 * (1 - v) + px(30) * v;
            float body = closing ? Math.min(1, v * 3.2f) : Math.min(1, v * 5);
            paint.setColor(Art.fade(ui.page(), Math.round(255 * body)));
            c.drawRoundRect(now, r, r, paint);
            if (icon == null) return;
            float s = from.width() + (px(104) - from.width()) * v;
            if (raw < 0) s *= 1 + raw * 1.6f;
            paint.setColor(Art.fade(0xFF000000, lost ? Math.round(255 * Math.min(1, v * 2)) : 255));
            at.set(now.centerX() - s / 2, now.centerY() - s / 2, now.centerX() + s / 2, now.centerY() + s / 2);
            c.drawBitmap(icon, null, at, paint);
        }
    }

    // --- Folders

    private void openFolder(Item i, View from) {
        if (folder != null) return;
        int[] me = new int[2], it = new int[2];
        getLocationInWindow(me);
        from.getLocationInWindow(it);
        RectF r = new RectF(((Cell) from).icon());
        r.offset(it[0] - me[0], it[1] - me[1]);
        folder = new FolderView(this, a, ui, cfg, i, r, top, bottom, v -> {
            if (v < 0) {
                folder = null;
                apps();
            }
            depth();
        });
        addView(folder, new LayoutParams(-1, -1));
        folder.show(true);
    }

    void closeFolder() { if (folder != null) folder.show(false); }

    /** The app has left its folder for the screen or for good. */
    private void leave(Item folder, String key) {
        if (!folder.leave(key, false)) {
            store.items.remove(folder);
        } else if (!folder.folder && store.byKey.get(folder.key) != null) {
            folder.label = store.byKey.get(folder.key).label;
        }
    }

    /** @return false when there is nothing to close */
    boolean back() {
        if (closeMenu()) return true;
        if (folder != null) {
            closeFolder();
            return true;
        }
        if (resize != null) {
            closeResize();
            return true;
        }
        if (drawer.open > 0) {
            openDrawer(false);
            return true;
        }
        return false;
    }

    // --- Touches

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (item != null) {
            drag(e);
            return true;
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                if (menu() == null && resize == null && (drawer.open == 0 || drawer.open == 1)) {
                    longWaits = true;
                    postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (longWaits && Math.hypot(e.getX() - downX, e.getY() - downY) > slop) stopLong();
                break;
            default:
                stopLong();
        }
        return super.dispatchTouchEvent(e);
    }

    private void stopLong() {
        longWaits = false;
        removeCallbacks(longPress);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (menu() != null || resize != null || folder != null) return false;
        track(e);
        return mode == PAGES || mode == DRAWER;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (menu() != null || resize != null || folder != null) return false;
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) track(e);
        return true;
    }

    private void track(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (speed == null) speed = VelocityTracker.obtain();
                speed.clear();
                speed.addMovement(e);
                // a finger on a moving page takes it over at once
                boolean moving = paging.running() && Math.abs(at - paging.target()) > .06f || sheet.running() && Math.abs(drawer.open - sheet.target()) > .06f;
                paging.stop();
                sheet.stop();
                if (!moving) {
                    if (drawer.open != 0 && drawer.open != 1) open(Math.round(drawer.open));
                    if (at != Math.round(at)) move(Math.round(at));
                }
                fromAt = at;
                fromOpen = drawer.open;
                mode = !moving ? NONE : drawer.open > 0 ? DRAWER : PAGES;
                break;
            case MotionEvent.ACTION_MOVE:
                if (speed != null) speed.addMovement(e);
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (mode == NONE && Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
                    mode = choose(dx, dy);
                    // no jump by the distance that was needed to understand the gesture
                    downX = e.getX();
                    downY = e.getY();
                    dx = dy = 0;
                }
                if (mode == PAGES) {
                    float to = fromAt - dx / Math.max(1, getWidth());
                    if (to < 0) to = -rubber(-to);
                    if (to > pages.size() - 1) to = pages.size() - 1 + rubber(to - pages.size() + 1);
                    move(to);
                } else if (mode == DRAWER) {
                    open(fromOpen - dy / Math.max(1, getHeight()));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (speed == null) break;
                speed.addMovement(e);
                speed.computeCurrentVelocity(1000);
                float vx = speed.getXVelocity(), vy = speed.getYVelocity();
                if (mode == PAGES) {
                    // a slow phone loses the speed of the finger, so the way it went counts too
                    float went = at - fromAt;
                    int way = Math.abs(vx) > fling ? vx < 0 ? 1 : -1 : Math.abs(went) > .15f ? went > 0 ? 1 : -1 : 0;
                    goTo(way > 0 ? (int) Math.floor(at) + 1 : way < 0 ? (int) Math.ceil(at) - 1 : Math.round(at), -vx / Math.max(1, getWidth()));
                } else if (mode == DRAWER) {
                    float moved = drawer.open - fromOpen;
                    openDrawer(Math.abs(vy) > fling ? vy < 0 : Math.abs(moved) > .08f ? moved > 0 : fromOpen > .5f, -vy / Math.max(1, getHeight()));
                } else if (mode == NONE && e.getActionMasked() == MotionEvent.ACTION_UP && drawer.open == 0 && cfg.lock) {
                    boolean twice = e.getEventTime() - lastTap < 320;
                    lastTap = twice ? 0 : e.getEventTime();
                    if (twice) a.lock();
                }
                mode = NONE;
                break;
        }
    }

    /** The further past the edge, the harder it goes. */
    private static float rubber(float v) { return (1 - 1 / (v * .55f + 1)) * .5f; }

    private int choose(float dx, float dy) {
        if (drawer.open > 0) return dy > Math.abs(dx) && drawer.atTop() ? DRAWER : CHILD;
        if (Math.abs(dx) > Math.abs(dy)) return PAGES;
        if (scrolls(this, dy < 0 ? 1 : -1, downX, downY)) return CHILD;
        if (dy < 0) return DRAWER;
        if (cfg.shade) a.shade();
        return CHILD;
    }

    /** A list inside a widget scrolls by itself. */
    private static boolean scrolls(View v, int way, float x, float y) {
        if (v.getVisibility() != VISIBLE || v instanceof DrawerView || v instanceof FolderView) return false;
        if (v.canScrollVertically(way)) return true;
        if (!(v instanceof ViewGroup)) return false;
        ViewGroup g = (ViewGroup) v;
        for (int i = g.getChildCount() - 1; i >= 0; i--) {
            View k = g.getChildAt(i);
            float a = x - k.getX() + g.getScrollX(), b = y - k.getY() + g.getScrollY();
            if (a >= 0 && b >= 0 && a < k.getWidth() && b < k.getHeight() && scrolls(k, way, a, b)) return true;
        }
        return false;
    }

    // --- Long press

    private void longPress() {
        longWaits = false;
        View found;
        Item it = null;
        App one = null;
        boolean isNew = false;
        Item parent = null;
        if (folder != null) {
            Cell c = folder.under(downX, downY);
            if (c == null || c.app == null) return;
            found = c;
            one = c.app;
            it = Item.app(one.key, one.label);
            isNew = true;
            parent = folder.item;
        } else if (drawer.open == 1) {
            Cell c = drawer.under(downX, downY);
            if (c == null || c.app == null) return;
            found = c;
            one = c.app;
            it = Item.app(one.key, one.label);
            isNew = true;
        } else if (drawer.open == 0 && mode == NONE) {
            PageView p = downY >= dock.getTop() ? dock : pages.get(page());
            found = p.under(downX, downY - (p == dock ? dock.getTop() : pager.getTop()));
            if (found != null) {
                it = (Item) found.getTag();
                one = store.byKey.get(it.key);
            }
        } else {
            return;
        }
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        MotionEvent stop = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, downX, downY, 0);
        super.dispatchTouchEvent(stop);
        stop.recycle();
        if (it == null) {
            new MenuView(ui).add(Art.WIDGETS, "Виджеты", a::pickWidget).add(Art.WALL, "Обои", a::wallpaper).add(Art.TUNE, "Настройки", a::settings)
                    .show(this, downX, downY, top, bottom);
            return;
        }
        item = it;
        app = one;
        source = found;
        fresh = isNew;
        origin = parent;
        moved = false;
        goal = false;
        swap = null;
        int[] me = new int[2], her = new int[2];
        getLocationInWindow(me);
        found.getLocationInWindow(her);
        grabX = downX - (her[0] - me[0]);
        grabY = downY - (her[1] - me[1]);
        dragX = downX;
        dragY = downY;
    }

    private MenuView menu() {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View v = getChildAt(i);
            if (v instanceof MenuView && !((MenuView) v).leaving()) return (MenuView) v;
        }
        return null;
    }

    private boolean closeMenu() {
        MenuView m = menu();
        if (m != null) m.close();
        return m != null;
    }

    private void itemMenu(Item it, App one, boolean isNew, Item parent) {
        MenuView m = new MenuView(ui);
        if (it.widget) m.add(Art.RESIZE, "Изменить размер", () -> startResize(it));
        if (isNew) m.add(Art.HOME, "На главный экран", () -> {
            if (!grid.place(store.items, it, page())) return;
            if (parent != null) leave(parent, it.key);
            store.save();
            if (folder != null) folder.gone();
            openDrawer(false);
            build();
            goTo(it.page);
        });
        else m.add(Art.REMOVE, "Убрать с экрана", () -> remove(it));
        if (one != null) {
            m.add(Art.TUNE, "Настроить иконку", () -> a.fix(one));
            m.add(Art.INFO, "О приложении", () -> a.info(one));
            m.add(Art.DELETE, "Удалить с телефона", () -> a.uninstall(one));
        }
        m.show(this, dragX, dragY, top, bottom);
    }

    private void remove(Item it) {
        View v = null;
        for (PageView p : new PageView[]{dock, pages.get(page())}) for (int i = 0; i < p.getChildCount(); i++) if (p.getChildAt(i).getTag() == it) v = p.getChildAt(i);
        final View gone = v;
        if (gone == null || cfg.turbo) {
            drop(it);
            return;
        }
        new Spring(.22f, 1, 1, k -> {
            gone.setScaleX(k);
            gone.setScaleY(k);
            gone.setAlpha(Math.max(0, Math.min(1, k)));
        }).to(0, 0, () -> drop(it));
    }

    private void drop(Item it) {
        if (!store.items.contains(it)) return;
        store.items.remove(it);
        if (it.widget) a.forget(it);
        Grid.closeDock(store.items);
        Grid.closeGaps(store.items);
        store.save();
        build();
    }

    /** The first page as a picture on a drawn background: the wallpaper itself may not be read. */
    Bitmap snapshot() {
        if (getWidth() == 0 || pages.isEmpty()) return null;
        float k = Math.min(1, 540f / getWidth());
        Bitmap b = Bitmap.createBitmap(Math.round(getWidth() * k), Math.round(getHeight() * k), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Preset.wall(c, b.getWidth(), b.getHeight(), ui.p.primaryC, ui.p.second, ui.p.card2);
        c.scale(k, k);
        for (PageView p : new PageView[]{pages.get(0), dock}) {
            for (int i = 0; i < p.getChildCount(); i++) {
                View v = p.getChildAt(i);
                c.save();
                c.translate(v.getLeft(), v.getTop() + (p == dock ? dock.getTop() : pager.getTop()));
                try {
                    v.draw(c);
                } catch (RuntimeException e) {
                    // a widget with pictures that live only in the graphics memory
                    Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
                    q.setColor(ui.p.card);
                    c.drawRoundRect(0, 0, v.getWidth(), v.getHeight(), px(24), px(24), q);
                }
                c.restore();
            }
        }
        return b;
    }

    // --- Dragging

    private int zone() { return top + px(76); }

    private void drag(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                dragX = e.getX();
                dragY = e.getY();
                if (!moved && Math.hypot(dragX - downX, dragY - downY) > slop) lift();
                if (moved) aim();
                break;
            case MotionEvent.ACTION_UP:
                if (moved) {
                    drop();
                } else {
                    Item it = item;
                    App one = app;
                    boolean isNew = fresh;
                    Item parent = origin;
                    cancelDrag();
                    itemMenu(it, one, isNew, parent);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelDrag();
                break;
        }
    }

    private void lift() {
        moved = true;
        over.bringToFront();
        source.setPressed(false);
        if (!cfg.turbo) {
            lift.value = 1;
            lift.to(1.12f, 0);
        }
        source.setScaleX(1);
        source.setScaleY(1);
        picture = Bitmap.createBitmap(Math.max(1, source.getWidth()), Math.max(1, source.getHeight()), Bitmap.Config.ARGB_8888);
        if (fresh) {
            // from the drawer the icon is taken alone: names there have another color
            RectF r = ((Cell) source).icon();
            if (app.icon != null) new Canvas(picture).drawBitmap(app.icon, null, r, new Paint(Paint.FILTER_BITMAP_FLAG));
            if (folder != null) folder.show(false);
            openDrawer(false);
        } else {
            source.draw(new Canvas(picture));
            source.setVisibility(INVISIBLE);
        }
        over.invalidate();
    }

    private void aim() {
        goal = false;
        swap = null;
        join = false;
        int turn = 0;
        boolean over = drawer.open < .3f && dragY >= zone();
        if (over) {
            boolean low = dragY >= dock.getTop() && !item.widget;
            PageView p = low ? dock : pages.get(page());
            int y0 = low ? dock.getTop() : pager.getTop();
            float ux = p.unitX(), uy = p.unitY();
            // the middle of the picture decides
            float x = (dragX - grabX + picture.getWidth() / 2f - p.side() - p.shift()) / ux - item.w / 2f;
            float y = (dragY - grabY + picture.getHeight() / 2f - y0) / uy - item.h / 2f;
            Item under = item.widget ? null : Grid.at(store.items, item, p.page, Math.round(x + 1), Math.round(y + 1), 1, 1);
            if (under != null && !under.widget) {
                swap = under;
                // right on the icon: a folder; closer to its edge: they change places
                float ox = Math.abs(x - under.x) * ux, oy = Math.abs(y - under.y) * uy;
                join = !item.folder && (under.folder || !under.key.equals(item.key)) && Math.hypot(ox, oy) < px(19);
                set(p.page, under.x, under.y);
            } else {
                int[] to = grid.nearest(store.items, item, p.page, x, y);
                if (to != null) set(p.page, to[0], to[1]);
            }
            if (!low) turn = dragX < px(26) ? -1 : dragX > getWidth() - px(26) ? 1 : 0;
        }
        if (turn != flip) {
            flip = turn;
            removeCallbacks(flipper);
            if (turn != 0) postDelayed(flipper, 550);
        }
        this.over.invalidate();
    }

    private void set(int page, int x, int y) {
        goal = true;
        goalPage = page;
        goalX = x;
        goalY = y;
    }

    private void flip() {
        int to = page() + flip;
        if (item == null || flip == 0 || to < 0 || to >= Grid.MAX_PAGES) return;
        if (to == pages.size()) {
            boolean used = false;
            for (Item i : store.items) used |= i != item && i.page == to - 1;
            if (!used) return;
            addPage();
            move(at);
        }
        goTo(to);
        postDelayed(flipper, 900);
    }

    private void drop() {
        Item it = item, other = swap;
        boolean isNew = fresh, ok = goal, out = dragY < zone() && drawer.open < .5f;
        int page = goalPage, x = goalX, y = goalY;
        boolean together = join;
        Item left = origin;
        if (out && !isNew) {
            cancelDrag();
            remove(it);
            return;
        }
        if (ok && other != null && together) {
            other.join(it);
            store.items.remove(it);
            if (left != null && left != other) leave(left, it.key);
            Grid.closeDock(store.items);
            Grid.closeGaps(store.items);
            store.save();
            cancelDrag();
            build();
            return;
        }
        if (ok && other != null) {
            if (!isNew && it.w == other.w && it.h == other.h) {
                other.at(it.page, it.x, it.y);
            } else {
                // a new icon takes the place, the one that was there moves next to it
                it.at(page, x, y);
                store.items.add(it);
                int[] free = grid.nearest(store.items, other, page, x, y);
                ok = free != null;
                if (ok) other.at(page, free[0], free[1]);
                else store.items.remove(it);
            }
        }
        if (ok) {
            it.at(page, x, y);
            if (!store.items.contains(it)) store.items.add(it);
            if (left != null) leave(left, it.key);
            Grid.closeDock(store.items);
            Grid.closeGaps(store.items);
            if (it.page != Item.DOCK) {
                paging.stop();
                at = it.page;
            }
            store.save();
        }
        landed = it;
        landX = dragX - grabX;
        landY = dragY - grabY;
        cancelDrag();
        build();
    }

    private void cancelDrag() {
        removeCallbacks(flipper);
        flip = 0;
        if (source != null) source.setVisibility(VISIBLE);
        item = null;
        app = null;
        source = null;
        picture = null;
        swap = null;
        origin = null;
        join = false;
        moved = goal = false;
        lift.stop();
        lift.value = 1;
        over.invalidate();
    }

    // --- Widget size

    void startResize(Item it) {
        closeResize();
        resize = new ResizeView(it);
        addView(resize, new LayoutParams(-1, -1));
        if (!cfg.turbo) resize.grow.to(1, 0);
        else resize.grow.set(1);
    }

    private void closeResize() {
        if (resize == null) return;
        removeView(resize);
        resize = null;
    }

    /** A frame around the widget with four handles; a touch elsewhere finishes. */
    private final class ResizeView extends View {
        private final Item it;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        /** 1 left, 2 top, 4 right, 8 bottom. */
        private int edge;
        private final Spring grow = new Spring(.36f, .6f, 0, v -> invalidate());

        ResizeView(Item it) {
            super(a);
            this.it = it;
        }

        private Rect frame() {
            Rect r = pages.get(it.page).place(it);
            r.offset(0, pager.getTop());
            return r;
        }

        @Override
        protected void onDraw(Canvas c) {
            Rect r = frame();
            int in = Math.round((1 - grow.value) * px(26));
            r.inset(in, in);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(px(3));
            paint.setColor(ui.p.primary);
            c.drawRoundRect(r.left, r.top, r.right, r.bottom, px(24), px(24), paint);
            paint.setStyle(Paint.Style.FILL);
            int[][] dots = {{r.left, r.centerY()}, {r.centerX(), r.top}, {r.right, r.centerY()}, {r.centerX(), r.bottom}};
            for (int[] d : dots) {
                paint.setColor(ui.p.primary);
                c.drawCircle(d[0], d[1], Math.max(0, px(10) * grow.value), paint);
                paint.setColor(ui.p.onPrimary);
                c.drawCircle(d[0], d[1], Math.max(0, px(4) * grow.value), paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            Rect r = frame();
            float x = e.getX(), y = e.getY();
            int near = px(30);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    int[][] dots = {{r.left, r.centerY()}, {r.centerX(), r.top}, {r.right, r.centerY()}, {r.centerX(), r.bottom}};
                    edge = 0;
                    double min = near;
                    for (int i = 0; i < 4; i++) {
                        double d = Math.hypot(x - dots[i][0], y - dots[i][1]);
                        if (d < min) {
                            min = d;
                            edge = 1 << i;
                        }
                    }
                    if (edge == 0 && !r.contains((int) x, (int) y)) closeResize();
                    break;
                }
                case MotionEvent.ACTION_MOVE: {
                    if (edge == 0) break;
                    PageView p = pages.get(it.page);
                    int s = grid.step(it);
                    int ux = Math.round((x - p.side()) / p.unitX() / s) * s, uy = Math.round((y - pager.getTop()) / p.unitY() / s) * s;
                    int nx = it.x, ny = it.y, right = it.x + it.w, low = it.y + it.h;
                    if (edge == 1) nx = Math.min(ux, right - 2);
                    if (edge == 2) ny = Math.min(uy, low - 2);
                    if (edge == 4) right = Math.max(ux, it.x + 2);
                    if (edge == 8) low = Math.max(uy, it.y + 2);
                    if (nx == it.x && ny == it.y && right == it.x + it.w && low == it.y + it.h) break;
                    if (!grid.fits(store.items, it, it.page, nx, ny, right - nx, low - ny)) break;
                    it.at(it.page, nx, ny);
                    it.w = right - nx;
                    it.h = low - ny;
                    p.requestLayout();
                    invalidate();
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (edge != 0) {
                        store.save();
                        a.sized(it);
                    }
                    edge = 0;
                    break;
            }
            return true;
        }
    }

    /** Page dots, the picture under the finger and the place for it. */
    private final class Over extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        Over() { super(a); }

        @Override
        protected void onDraw(Canvas c) {
            int n = pages.size();
            float y = pager.getBottom() + px(11);
            if (n > 1 && drawer.open < 1) {
                float gap = px(7), small = px(6), wide = px(20), all = small * (n - 1) + wide + gap * (n - 1), x = (getWidth() - all) / 2;
                for (int i = 0; i < n; i++) {
                    float on = Math.max(0, 1 - Math.abs(i - at)), w = small + (wide - small) * on;
                    paint.setColor(Art.fade(name, Math.round((110 + 145 * on) * (1 - drawer.open))));
                    c.drawRoundRect(x, y - small / 2, x + w, y + small / 2, small, small, paint);
                    x += w + gap;
                }
            }
            if (item == null || !moved || picture == null) return;
            if (goal && (goalPage == Item.DOCK || goalPage == page())) {
                PageView p = pageView(goalPage);
                Rect r = p.place(goalX, goalY, item.w, item.h, true);
                r.offset(0, goalPage == Item.DOCK ? dock.getTop() : pager.getTop());
                paint.setColor(Art.fade(ui.p.primary, swap == null ? 90 : 150));
                if (join) c.drawCircle(r.centerX(), goalPage == Item.DOCK ? r.centerY() : r.top + cfg.iconPx(a) / 2f + px(4), cfg.iconPx(a) * .68f, paint);
                else c.drawRoundRect(r.left, r.top, r.right, r.bottom, px(22), px(22), paint);
            }
            boolean out = dragY < zone() && drawer.open < .5f;
            String text = fresh ? "Отмена" : "Убрать";
            float w = px(160), h = px(48), left = (getWidth() - w) / 2, up = top + px(14);
            paint.setColor(out ? ui.p.primary : ui.p.card);
            c.drawRoundRect(left, up, left + w, up + h, h / 2, h / 2, paint);
            paint.setColor(out ? ui.p.onPrimary : ui.p.text);
            paint.setTextSize(px(16));
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(text, getWidth() / 2f, up + h / 2 + px(6), paint);
            paint.setColor(0xDD000000);
            c.save();
            c.scale(lift.value, lift.value, dragX - grabX + picture.getWidth() / 2f, dragY - grabY + picture.getHeight() / 2f);
            c.drawBitmap(picture, dragX - grabX, dragY - grabY, paint);
            c.restore();
        }
    }
}

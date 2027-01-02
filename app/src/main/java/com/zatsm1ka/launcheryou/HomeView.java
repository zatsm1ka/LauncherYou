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
    private static final int NONE = 0, PAGES = 1, DRAWER = 2, CHILD = 3, DONE = 4, SHELF = 5;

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
    private final Stage stage;
    private final int slop, fling, name;
    private int left, top, right, bottom;

    /** Is this point of the window on the view? A pressed icon is drawn smaller, but its place stays the same. */
    static boolean on(View v, float x, float y) {
        int[] at = new int[2];
        ((View) v.getParent()).getLocationInWindow(at);
        float a = x - at[0] - v.getLeft(), b = y - at[1] - v.getTop();
        return a >= 0 && b >= 0 && a < v.getWidth() && b < v.getHeight();
    }

    /** Page number, with a fraction while scrolling. */
    private float at;
    /** Pages, the drawer, icons on the way to new places, the whole screen behind an app. */
    private final Spring paging, sheet, shuffle, zoom;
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
        stage = new Stage();
        spins = cfg.spin > 0 && !cfg.turbo && Art.turns(cfg.shape) > 0;
        drawer.setVisibility(INVISIBLE);
        // pages stop without a bounce, the sheet too: as in Launcher3
        paging = new Spring(cfg.swing(), 1, 0, this::move);
        sheet = new Spring(cfg.swing() * .9f, 1, 0, this::open);
        shuffle = cfg.spring(0, this::shuffled);
        zoom = new Spring(.46f, .62f, 1, k -> depth());
        lift = new Spring(.3f, .6f, 1, k -> over.invalidate());
        slow = Cfg.slow(a);
        weak = Cfg.weak(a);
        light = Cfg.light(a, cfg);
    }

    /** Fades without an extra picture in memory: nothing overlaps inside. */
    private static final class Plain extends FrameLayout {
        Plain(android.content.Context c) { super(c); }

        @Override
        public boolean hasOverlappingRendering() { return false; }
    }

    private int px(float v) { return ui.px(v); }

    private int dockHeight() { return new Cell(a, cfg, false, name, true, false, 0).need() + px(24); }

    void insets(int left, int top, int right, int bottom) {
        if (this.left == left && this.top == top && this.right == right && this.bottom == bottom && getChildCount() > 0) return;
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        whole = true;
        drawer.insets(left, top, right, bottom);
        build();
    }

    // --- Views

    /** The pages themselves have to be made again. */
    private boolean whole = true;

    /** Brings the views in line with the list. Everything that stays keeps its view: this is cheap and nothing blinks. */
    void build() {
        HashMap<Item, float[]> before = places();
        shuffle.stop();
        movers.clear();
        ways.clear();
        Grid.closeDock(store.items);
        cancelDrag();
        closeResize();
        int n = Math.min(Grid.MAX_PAGES, Grid.pages(store.items));
        whole |= dock == null || pages.size() != n;
        HashMap<Item, View> had = new HashMap<>();
        if (dock != null) had(dock, had);
        for (PageView p : pages) had(p, had);
        if (whole) frame(n);
        whole = false;
        for (Item i : store.items) {
            PageView p = i.page == Item.DOCK ? dock : i.page < pages.size() ? pages.get(i.page) : null;
            if (p == null) continue;
            View v = had.get(i);
            // names are drawn on the pages only, so an icon that came to the dock or left it is made again
            if (v == null || !(v instanceof Cell) && !i.widget || v instanceof Cell && ((Cell) v).dock != (p == dock)) {
                // the old view goes away first: left on its page it would show the same icon a second time
                if (v != null && v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
                v = view(i);
            } else {
                v.setTranslationX(0);
                v.setTranslationY(0);
                v.setScaleX(1);
                v.setScaleY(1);
                v.setAlpha(1);
                v.setVisibility(VISIBLE);
                if (v instanceof Cell) show((Cell) v, i);
            }
            if (v.getParent() == p) continue;
            if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
            p.addView(v);
        }
        dock.requestLayout();
        for (PageView p : pages) p.requestLayout();
        paging.stop();
        move(Math.max(0, Math.min(at, n - 1)));
        paging.value = at;
        depth();
        if (!cfg.turbo && !before.isEmpty()) travel(before);
        landed = null;
    }

    /** Collects the views of a page and takes away those that are not on it any more. */
    private void had(PageView p, HashMap<Item, View> to) {
        for (int i = p.getChildCount() - 1; i >= 0; i--) {
            View v = p.getChildAt(i);
            Item it = (Item) v.getTag();
            if (!store.items.contains(it)) p.removeViewAt(i);
            else to.put(it, v);
        }
    }

    private void frame(int n) {
        for (PageView p : pages) p.removeAllViews();
        if (dock != null) dock.removeAllViews();
        pages.clear();
        pager.removeAllViews();
        if (drawer.getParent() == null) {
            addView(pager);
            addView(drawer, new LayoutParams(-1, -1));
            // above the drawer: an icon taken from it stays visible while the sheet goes down
            addView(over, new LayoutParams(-1, -1));
            // always there and always on top: adding a view for every start would lay out the whole screen in the first frame
            stage.setTranslationZ(px(40));
            addView(stage, new LayoutParams(-1, -1));
            drawer.fill();
        }
        int h = dockHeight(), dots = px(22);
        LayoutParams lp = new LayoutParams(-1, -1);
        lp.setMargins(left, top + px(6), right, bottom + px(cfg.dockUp) + h + dots + (cfg.card ? px(8) : 0));
        pager.setLayoutParams(lp);
        if (dock != null) removeView(dock);
        int availW = Math.max(1, a.getResources().getDisplayMetrics().widthPixels - left - right);
        int dockPad = px(cfg.card ? 22 : cfg.side);
        int cardEdge = px(12);
        if (Cfg.wide(a) && availW > px(720)) {
            int maxDock = Math.min(availW - px(48), Math.max(px(560), grid.dock * (cfg.iconPx(a) + px(38)) + px(44)));
            int extra = Math.max(0, (availW - maxDock) / 2);
            dockPad = Math.max(dockPad, extra + px(cfg.card ? 16 : 0));
            cardEdge = Math.max(cardEdge, extra);
        }
        dock = new PageView(a, Item.DOCK, grid, dockPad, px(5));
        if (cfg.card) dock.card(Art.fade(ui.p.card, 225), cardEdge, px(32));
        LayoutParams d = new LayoutParams(-1, h, android.view.Gravity.BOTTOM);
        d.leftMargin = left;
        d.rightMargin = right;
        d.bottomMargin = bottom + px(cfg.dockUp) + (cfg.card ? px(8) : 0);
        addView(dock, 1, d);
        both = new View[]{pager, dock};
        for (int i = 0; i < n; i++) addPage();
    }

    private HashMap<Item, float[]> places() {
        HashMap<Item, float[]> out = new HashMap<>();
        if (dock == null || pages.isEmpty() || getWidth() == 0) return out;
        for (PageView p : new PageView[]{dock, pages.get(page())}) {
            for (int i = 0; i < p.getChildCount(); i++) {
                View v = p.getChildAt(i);
                out.put((Item) v.getTag(), new float[]{v.getLeft() + p.getTranslationX() + v.getTranslationX() + (p == dock ? dock.getLeft() : pager.getLeft()), v.getTop() + v.getTranslationY() + (p == dock ? dock.getTop() : pager.getTop())});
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
        int pageSide = px(cfg.side);
        int availW = Math.max(1, a.getResources().getDisplayMetrics().widthPixels - left - right);
        int availH = Math.max(1, a.getResources().getDisplayMetrics().heightPixels);
        if (Cfg.wide(a) && availW > availH && availW > px(900) && grid.cols <= 5) {
            int want = Math.max(px(760), grid.cols * px(136));
            pageSide = Math.max(pageSide, Math.min(px(120), (availW - want) / 2));
        }
        PageView p = new PageView(a, pages.size(), grid, pageSide, px(5));
        pages.add(p);
        pager.addView(p, new FrameLayout.LayoutParams(-1, -1));
    }

    private View view(Item i) {
        View v;
        if (i.widget) {
            v = a.widget(i);
        } else {
            Cell c = new Cell(a, cfg, i.page != Item.DOCK, name, true, false, Art.fade(ui.p.card, 215));
            c.dock = i.page == Item.DOCK;
            show(c, i);
            c.setOnClickListener(x -> {
                App app = i.folder ? ((Cell) x).touched() : store.byKey.get(i.key);
                if (i.folder && app == null) openFolder(i, x);
                else if (app != null) a.launch(app, x);
            });
            v = c;
        }
        v.setTag(i);
        return v;
    }

    private void show(Cell c, Item i) {
        if (i.folder) c.folder(apps(i), i.label, i.big());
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
        stray();
        int w = getWidth();
        for (int i = 0; i < pages.size(); i++) {
            PageView p = pages.get(i);
            float x = (i - at) * w;
            p.setTranslationX(x);
            if (!cfg.turbo) fast(p, Math.abs(x) > 0 && Math.abs(x) < w);
            int now = Math.abs(x) < w || w == 0 ? VISIBLE : INVISIBLE;
            if (p.getVisibility() != now) p.setVisibility(now);
        }
        over.invalidate();
    }

    private void open(float v) {
        boolean was = drawer.open > .5f;
        drawer.open(v);
        stray();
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

    /** While it moves a view is one ready picture in the graphics memory: nothing inside is drawn again. */
    static void fast(View v, boolean on) {
        int now = on ? LAYER_TYPE_HARDWARE : LAYER_TYPE_NONE;
        if (v.getLayerType() != now) v.setLayerType(now, null);
    }

    /** The home screen goes a little away while something lies above it. */
    private void depth() {
        float in = folder == null ? 0 : folder.open;
        // under the sheet the screen steps back a little, gets darker and is gone at two fifths of the way
        float far = flights.isEmpty() ? 0 : -1, dark = 0;
        for (int i = 0; i < flights.size(); i++) {
            Flight f = flights.get(i);
            far = Math.max(far, f.spring.value);
            if (!light) dark = Math.max(dark, f.dark * Math.min(1, f.spring.value));
        }
        float k = cfg.turbo ? 1 : (1 - .03f * Math.min(1, drawer.open / .4f) - .04f * in) * zoom.value * away(far);
        float alpha = drawer.open >= .4f ? 0 : cfg.turbo ? 1 : (1 - .85f * in) * (1 - dark);
        soften(drawer.open > 0 ? 0 : far);
        if (dock == null) return;
        for (View v : both) {
            // both turn around the middle of the screen, so they move as one
            v.setPivotX(getWidth() / 2f);
            v.setPivotY(getHeight() / 2f - v.getTop());
            v.setScaleX(k);
            v.setScaleY(k);
            v.setAlpha(alpha);
            fast(v, (k != 1 || !flights.isEmpty() || guest != null) && alpha > 0 && !(flight != null && flight.covered));
        }
    }

    /** The pictures of the screen are made before the first frame of a movement, not in the middle of it. */
    private void warm() {
        if (cfg.turbo || drawer.open == 1 || dock == null) return;
        for (View v : both) fast(v, true);
    }

    /** The size of the screen behind an app that is on its way, 0 closed and 1 open. A phone that is at its limit leaves the screen as it is. */
    private float away(float v) { return light ? 1 : 1 - .07f * v; }

    private int soft;
    private final Object[] blurs = new Object[5];

    /** The screen gets out of focus behind the app. Only where the phone itself can afford blur. */
    private void soften(float v) {
        int step = Math.round(Math.max(0, Math.min(1, v)) * 4);
        if (step == soft || step > 0 && (weak || light || slow > 1 || guest != null || !a.blurs())) return;
        soft = step;
        if (android.os.Build.VERSION.SDK_INT >= 31 && dock != null) {
            android.graphics.RenderEffect e;
            if (step == 0) e = null;
            else {
                if (blurs[step] == null) {
                    float r = step * 2.6f * ui.dp;
                    blurs[step] = android.graphics.RenderEffect.createBlurEffect(r, r, android.graphics.Shader.TileMode.DECAL);
                }
                e = (android.graphics.RenderEffect) blurs[step];
            }
            for (View x : both) x.setRenderEffect(e);
        }
    }

    /** The screen comes from a little further away and swings into its place. */
    private void swing() {
        warm();
        zoom.stop();
        zoom.value = .94f;
        zoom.tune((cfg.motion == 2 ? .30f : .444f) / cfg.closePace, cfg.motion == 0 ? 1 : .74f);
        depth();
        // it never gets darker by itself: many phones already fade the launcher in, and two fades look like a blink
        zoom.to(1, 0);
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
        ui.closeSheet();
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
        ui.closeSheet();
        closeMenu();
        closeResize();
        // turned around too late, the app has come all the same: it has an icon to go back to
        if (above == null && late != null && android.os.SystemClock.uptimeMillis() - lateAt < 1500) {
            above = late;
            tapped = lateCell;
        }
        late = null;
        // the app has come before the picture was ready: it stays and covers the screen until the way back
        if (flight != null && flight.opening) {
            for (Flight f : new ArrayList<>(flights)) if (f != flight) f.end();
            flight.cover();
        } else endLaunch();
        if (folder != null) folder.gone();
        sheet.stop();
        if (shuffle.running()) shuffle.set(0);
        // opened from the menu: the menu waits under the app, the window comes back into the same icon
        if (stays()) open(1);
        else if (drawer.open > 0) open(0);
        // no pictures of the screen are kept in memory while an app is open
        zoom.stop();
        zoom.value = 1;
        depth();
    }

    // --- Starting an app: the system lets its window grow out of the icon, the screen steps back.
    // Coming back: a card goes into the same icon and the screen swings into its place

    /** The app that lies over this screen, opened from here. */
    private String above;
    private Bitmap aboveIcon;
    private View hidden;
    /** The icon in the menu it was opened with, null when it was opened from the screen. */
    private Cell tapped;
    /** The icon or the folder on the screen it was opened from. */
    private Cell pressed;

    /** The menu stays open under the app and is there again on the way back. */
    boolean stays() { return above != null && tapped != null; }

    void launch(App app, boolean menu, View from) {
        leave(true);
        boolean own = cfg.open != Fly.WINDOW;
        // with own pictures the last app may still be landing while the next one starts
        if (!own || from == null) endLaunch();
        above = app.key;
        aboveIcon = menu ? app.menu : app.icon;
        late = null;
        if (own && from != null) {
            fly(app, menu, from);
            // the one before it gives way: it goes back into its own icon while this one opens
            for (Flight f : new ArrayList<>(flights)) if (f != flight) f.yield();
        }
        // under the open menu nobody sees it
        else if (drawer.open < 1) {
            zoom.tune(.35f, 1);
            zoom.to(.97f, 0);
        }
        // it will go back to where it was opened: into the menu or to the page
        pressed = !menu && from instanceof Cell && from.getTag() instanceof Item ? (Cell) from : null;
        tapped = menu && from instanceof Cell ? drawer.cell(app.key, (Cell) from) : null;
        Cell to = tapped != null ? tapped : home(app.key);
        if (tapped != null) drawer.keyboard(false);
        if (own) a.melt();
        else if (to == null) a.aim(.5f, .94f);
        else {
            RectF r = place(to, app.key);
            a.aim(r.centerX() / Math.max(1, getWidth()), r.centerY() / Math.max(1, getHeight()));
        }
        // the app did not come: the screen returns
        final int mine = ++turn;
        postDelayed(() -> {
            if (mine != turn || above == null || !hasWindowFocus()) return;
            if (flight == null) calm();
            else {
                above = null;
                tapped = null;
                flight.back(0);
            }
        }, 3000);
    }

    /** Nothing lies above. */
    void calm() {
        above = null;
        tapped = null;
        endLaunch();
        zoom.stop();
        zoom.value = 1;
        depth();
    }

    boolean launching() { return above != null; }

    /** Number of the last start: the same app may be opened many times in a row. */
    int turn;

    /** An app that was called back after its start had already been sent. */
    private String late;
    private Cell lateCell;
    private long lateAt, backAt;

    /** The home screen is visible again. Called before its first frame. @param by the system itself brings the window and asks where to
     *  @param taken a swipe of the phone has already taken the window away, and it does not ask */
    void comeBack(Gesture by, boolean taken) {
        long time = android.os.SystemClock.uptimeMillis();
        // some phones show the launcher twice for one way home
        boolean twice = time - backAt < 900;
        backAt = time;
        String key = above;
        boolean menu = stays();
        Cell in = menu ? drawer.cell(key, tapped) : null;
        turn++;
        if (cfg.turbo || pages.isEmpty() || getWidth() == 0) {
            calm();
            return;
        }
        Cell from = tapped;
        above = null;
        tapped = null;
        if (by == null && flight != null && flight.opening && !flight.covered) {
            if (!a.waiting()) {
                late = key;
                lateCell = from;
                lateAt = time;
            }
            // caught before the app has come: the same picture turns around
            if (menu && drawer.open < 1) {
                sheet.stop();
                open(1);
            }
            flight.back(0);
            for (Flight f : new ArrayList<>(flights)) if (f != flight) f.yield();
            return;
        }
        endLaunch();
        // another app is being closed, or the icon is gone: the usual way to the page
        if (menu && (in == null || by != null && !key.startsWith(start(by)))) {
            sheet.stop();
            open(0);
            menu = false;
            in = null;
        }
        if (menu && drawer.open < 1) {
            // caught on its way
            sheet.stop();
            open(1);
        }
        if (by != null) {
            meet(by, key, in);
            if (menu) return;
            swing();
            return;
        }
        if (key != null && taken) {
            // a card that shrinks from the whole screen would come after a window that is already gone
            final Cell target = in != null ? in : home(key);
            if (android.os.Build.VERSION.SDK_INT >= 33 && !SwipeService.phone(a) && target != null) {
                int delay = Math.round(70 * Math.min(2f, a.animScale()));
                if (delay > 0) postDelayed(() -> { if (above == null) hop(target); }, delay);
                else hop(target);
            } else hop(target);
            if (!menu && !twice) swing();
            return;
        }
        if (key != null && cfg.open != Fly.WINDOW) {
            flight = new Flight(key, aboveIcon, store.byKey.get(key), in != null);
            flight.land(in != null ? in : home(key));
            return;
        }
        if (key != null) {
            launch = new Launch(aboveIcon);
            addView(launch, new LayoutParams(-1, -1));
            launch.close(in != null ? in : home(key), key);
        }
        // nothing lay above: it only has to be there
        if (!menu && !twice) swing();
    }

    /** The icon the app has gone into answers with a small jump. */
    private void hop(final Cell c) {
        if (c == null) return;
        Spring s = new Spring(.40f / cfg.closePace, .52f, .78f, k -> {
            c.setScaleX(k);
            c.setScaleY(k);
        });
        s.set(.78f);
        s.to(1, 0);
    }

    /** The icon of this app in this view, without any movement. */
    private RectF place(Cell c, String key) {
        RectF r = new RectF(c.icon(key));
        for (View v = c; v != null && v != this; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            View p = v.getParent() instanceof View ? (View) v.getParent() : null;
            r.offset(v.getLeft() - (p == null ? 0 : p.getScrollX()), v.getTop() - (p == null ? 0 : p.getScrollY()));
        }
        return r;
    }

    /** Cells of the menu have no item behind them. */
    private static boolean folder(Cell c) { return c.getTag() instanceof Item && ((Item) c.getTag()).folder; }

    private String start(Gesture g) { return store.serial(g.user) + "/" + g.app + "/"; }

    /** The icon of this app on the screen now, alone or in a folder. */
    private Cell home(String key) {
        Cell in = null;
        // the same app may stand here twice: it goes back to where it was opened
        if (pressed != null && (pressed.getParent() == dock || pressed.getParent() == pages.get(page())) && pressed.getTag() instanceof Item
                && (" " + ((Item) pressed.getTag()).key + " ").contains(" " + key + " ")) return pressed;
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

    // --- A window brought by a swipe

    private android.view.SurfaceView guest;
    private Cell guestCell;
    /** The guest stands in the menu, or on this page. */
    private boolean guestMenu;
    private int guestPage;
    private final Runnable leave = () -> leave(false);

    /** @param in the icon in the open menu, if it goes there */
    private void meet(Gesture g, String key, Cell in) {
        Cell to = null;
        App app = null;
        String start = start(g);
        if (key != null && key.startsWith(start)) {
            to = in != null ? in : home(key);
            app = store.byKey.get(key);
        }
        if (app == null) for (App x : store.apps) {
            if (!x.key.startsWith(start)) continue;
            if (app == null) app = x;
            if (to == null && (to = home(x.key)) != null) app = x;
        }
        final RectF r;
        boolean own = to != null && !folder(to);
        if (to != null) r = place(to, app == null ? key : app.key);
        else {
            // not on this page: down and out of the screen. An icon drawn there would lie on the bottom row
            float s = cfg.iconPx(a) * .8f, x = getWidth() / 2f, y = getHeight() + s;
            r = new RectF(x - s / 2, y - s / 2, x + s / 2, y + s / 2);
        }
        int[] me = new int[2];
        getLocationOnScreen(me);
        final RectF there = new RectF(r);
        there.offset(me[0], me[1]);
        if (own) {
            hidden = to;
            to.setAlpha(0);
        }
        g.answer(there, null, this);
        android.util.Log.i("LauncherYou", "gesture: " + g.app + " to " + Math.round(there.centerX()) + ", " + Math.round(there.centerY()) + (to == null ? ", no icon here" : in != null ? ", in the menu" : ""));
        if (to == null) return;
        final Bitmap icon = app == null ? aboveIcon : in != null ? app.menu : app.icon;
        final android.view.SurfaceView v = new android.view.SurfaceView(a);
        v.setZOrderOnTop(true);
        v.getHolder().setFormat(android.graphics.PixelFormat.TRANSLUCENT);
        guest = v;
        guestCell = to;
        guestMenu = in != null;
        guestPage = page();
        v.getHolder().addCallback(new android.view.SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(android.view.SurfaceHolder h) {
                Canvas c = h.lockCanvas();
                if (c != null) {
                    c.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR);
                    if (icon != null) c.drawBitmap(icon, null, new RectF(0, 0, c.getWidth(), c.getHeight()), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
                    h.unlockCanvasAndPost(c);
                }
                if (guest == v) g.answer(there, v.getSurfaceControl(), HomeView.this);
            }

            @Override
            public void surfaceChanged(android.view.SurfaceHolder h, int f, int w, int hh) {}

            @Override
            public void surfaceDestroyed(android.view.SurfaceHolder h) {}
        });
        LayoutParams lp = new LayoutParams(Math.round(r.width()), Math.round(r.height()));
        lp.leftMargin = Math.round(r.left);
        lp.topMargin = Math.round(r.top);
        addView(v, lp);
        // whatever the system does, the icon comes back
        postDelayed(leave, 750);
    }

    /** The system has finished. */
    void landed() {
        Cell c = guestCell;
        a.landed();
        if (guest == null) return;
        android.util.Log.i("LauncherYou", "gesture: landed");
        leave(false);
        if (!cfg.turbo && c != null && !folder(c)) hop(c);
    }

    /** The guest lies over everything and does not move with the screen: it goes before the screen does. */
    private void stray() {
        if (guest != null && (guestMenu ? drawer.open < 1 : drawer.open > 0 || Math.abs(at - guestPage) > .004f)) leave(false);
    }

    private void leave(boolean now) {
        removeCallbacks(leave);
        if (guest == null) return;
        final View v = guest;
        guest = null;
        guestCell = null;
        if (hidden != null) hidden.setAlpha(1);
        hidden = null;
        if (now) {
            if (v.getParent() == this) removeView(v);
        } else {
            // one frame later: the icon under it is already drawn
            postDelayed(() -> { if (v.getParent() == HomeView.this) removeView(v); }, 34);
        }
    }

    private void endLaunch() {
        while (!flights.isEmpty()) flights.get(0).end();
        leave(true);
        if (hidden != null) hidden.setAlpha(1);
        hidden = null;
        if (launch == null) return;
        launch.spring.stop();
        removeView(launch);
        launch = null;
    }

    // --- Windows the launcher draws itself, see Fly

    /** All that are on their way, and the last one. */
    private final List<Flight> flights = new ArrayList<>();
    private Flight flight;

    private void fly(App app, boolean menu, View from) {
        for (Flight f : flights) if (f.key.equals(app.key) && f.cell == from && !f.covered) {
            // it has not landed yet and is called again
            flight = f;
            flights.remove(f);
            flights.add(f);
            f.open();
            return;
        }
        flight = new Flight(app.key, menu ? app.menu : app.icon, app, menu);
        flight.start(from);
    }

    /** Never takes touches: the icons under it answer at once, also in the middle of the movement. */
    private final class Stage extends View {
        Stage() { super(a); }

        @Override
        protected void onDraw(Canvas c) { for (int i = 0; i < flights.size(); i++) flights.get(i).draw(c); }
    }

    /** How often the blur was too much for this phone. */
    private int slow;
    /** Little memory: no blur behind a movement at all. */
    private final boolean weak;
    /** Only what is needed to see the movement, see Cfg.light. */
    private boolean light;
    /** Everything that steps back behind an app. */
    private View[] both = new View[0];

    private final class Flight {
        final String key;
        private final Fly fly;
        private final boolean menu;
        private final RectF to = new RectF(), now = new RectF();
        private Cell cell;
        private boolean lost, gone;
        boolean opening, covered;
        /** Another app is already opening: this one hurries home. And where the way back began. */
        private boolean hurry;
        private float turned = 1;
        /** How much the screen behind it darkens: less when the app goes away, the screen is wanted then. */
        private float dark = .55f;
        private long first, last;
        private int frames;
        final Spring spring = new Spring(.46f, 1, 0, v -> {
            last = System.nanoTime();
            if (frames++ == 0) first = last;
            if (!opening && frames > 2 && cfg.motion != 1 && shown() <= 0) {
                // the last hundredths of a spring take long and nobody sees them, but the icon would stand beside its place
                end();
                return;
            }
            depth();
            stage.invalidate();
        });

        /** Where it is now. A way back without a bounce arrives a little earlier than its spring. */
        private float shown() {
            float v = Math.max(-.14f, Math.min(1, spring.value));
            return opening || cfg.motion == 1 ? v : Math.max(0, v - .03f * (1 - v) * Math.max(0, Math.min(1, (turned - v) / .2f)));
        }

        void yield() {
            if (gone) return;
            hurry = true;
            covered = false;
            if (opening) back(0);
        }

        /** @param menu the icon stands in the menu: it does not step back with the screen */
        Flight(String key, Bitmap icon, App app, boolean menu) {
            this.key = key;
            this.menu = menu;
            fly = new Fly(cfg.open, cfg.shape, icon, ui.p.card, ui.dp);
            if (app != null) fly.learn(a, app);
            flights.add(this);
        }

        void start(View from) {
            if (from instanceof Cell && HomeView.this.folder == null) {
                to.set(place((Cell) from, key));
            } else {
                int[] me = new int[2], it = new int[2];
                HomeView.this.getLocationInWindow(me);
                from.getLocationInWindow(it);
                to.set(from instanceof Cell ? ((Cell) from).icon(key) : new RectF(0, 0, from.getWidth(), from.getHeight()));
                // the finger has pressed it in a little
                to.offset(it[0] - me[0] - from.getWidth() * (1 - from.getScaleX()) / 2, it[1] - me[1] - from.getHeight() * (1 - from.getScaleY()) / 2);
            }
            if (from instanceof Cell) take((Cell) from);
            open();
        }

        /** The picture stands for the icon now. A folder stays: the app only melts into it. */
        private void take(Cell c) {
            lost = folder(c);
            cell = c;
            if (!lost) c.setAlpha(0);
        }

        private final Spring there = new Spring(.16f, 1, 1, v -> stage.invalidate());

        /** The icon is back at once, the picture over it is gone in a moment. */
        void melt() {
            if (gone) return;
            if (cell != null) cell.setAlpha(1);
            covered = false;
            there.to(0, 0);
            back(0);
        }

        void open() {
            opening = true;
            hurry = false;
            there.set(1);
            if (cell != null && !lost) cell.setAlpha(0);
            warm();
            dark = Math.max(dark, .55f * (1 - spring.value));
            float speed = spring.speed();
            spring.tune(cfg.opening(), 1);
            spring.to(1, speed);
        }

        /** The app lies above, nobody sees the movement any more. */
        void cover() {
            covered = true;
            spring.set(1);
        }

        /** From the open app into this icon, or down when it is not on this page. */
        void land(Cell c) {
            if (c != null) {
                to.set(place(c, key));
                take(c);
            } else {
                lost = true;
                float s = cfg.iconPx(a), x = HomeView.this.getWidth() / 2f, y = HomeView.this.getHeight() - s * 1.2f;
                to.set(x - s / 2, y - s / 2, x + s / 2, y + s / 2);
            }
            dark = .25f;
            warm();
            spring.set(1);
            stage.invalidate();
            // synced to first frame, matches fly_out.xml (70ms)
            HomeView.this.postOnAnimation(() -> {
                if (gone || opening) return;
                float scale = a.animScale();
                int hold = scale <= 0 ? 0 : (int) Math.round(62 * Math.max(Spring.pace, scale));
                back(hold);
            });
        }

        void back(int wait) {
            opening = false;
            if (wait > 0) {
                HomeView.this.postDelayed(() -> { if (!gone && !opening) back(0); }, wait);
                return;
            }
            float speed = spring.speed();
            frames = 0;
            turned = spring.value;
            spring.tune(cfg.closing() * (hurry ? .8f : 1), cfg.motion == 1 ? .80f : 1);
            spring.to(0, speed, this::end);
        }

        void end() {
            if (gone) return;
            gone = true;
            spring.stop();
            there.stop();
            if (cell != null) cell.setAlpha(1);
            flights.remove(this);
            if (flight == this) flight = null;
            // nothing else runs on the way back: if even that is not smooth, first the blur is given up, then all that moves behind the card
            if (!hurry && frames > 6 && Spring.pace == 1 && flights.isEmpty()) {
                double each = (last - first) / 1e6 / (frames - 1);
                int was = slow;
                if (each > 24) slow = Math.min(6, slow + 1);
                else if (slow < 6) slow = Math.max(slow < 3 ? 0 : 3, slow - 1);
                if (slow != was && Math.max(slow, was) > 2) Cfg.slow(a, slow);
                light = Cfg.light(a, cfg);
            }
            stage.invalidate();
            depth();
        }

        void draw(Canvas c) {
            float v = shown(), w = getWidth(), h = getHeight(), z = menu ? 1 : away(Math.max(0, Math.min(1, spring.value)));
            // it belongs to the page or to the menu and is seen only as long as they are
            float seen = Math.max(0, Math.min(1, there.value)) * Math.max(0, Math.min(1, menu ? drawer.open * 2 - 1 : 1 - drawer.open / .4f));
            if (seen <= 0) return;
            int all = seen < 1 ? c.saveLayerAlpha(0, 0, w, h, Math.round(255 * seen)) : 0;
            if (menu && v > 0) c.drawColor(Art.fade(ui.page(), Math.round(130 * v)));
            now.set(w / 2 + (to.left - w / 2) * z, h / 2 + (to.top - h / 2) * z, w / 2 + (to.right - w / 2) * z, h / 2 + (to.bottom - h / 2) * z);
            // two cards of one color must not melt into one
            Flight top = flights.get(flights.size() - 1);
            fly.dim = top == this ? 0 : .4f * Math.max(0, Math.min(1, top.spring.value * 3));
            fly.draw(c, now, w, h, v, lost);
            if (seen < 1) c.restoreToCount(all);
        }
    }

    /** Never takes touches: the icons under it answer at once, also in the middle of the movement. */
    private final class Launch extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Bitmap icon;
        private final RectF from = new RectF(), to = new RectF(), now = new RectF(), at = new RectF();
        private boolean lost;
        private final Spring spring = new Spring((cfg.motion == 2 ? .32f : .444f) / cfg.closePace, cfg.motion == 0 ? 1 : .80f, 1, v -> invalidate());
        private final int body;

        Launch(Bitmap icon) {
            super(a);
            this.icon = icon;
            // the plate of the icon itself: the card turns into it without a seam
            int c = icon == null ? 0 : icon.getPixel(icon.getWidth() / 2, Math.round(icon.getHeight() * .09f));
            body = c >>> 24 < 200 ? ui.p.card : c | 0xFF000000;
        }

        void close(Cell cell, String key) {
            if (cell != null) {
                from.set(place(cell, key));
                // a folder stays: the app melts into it
                lost = folder(cell);
                if (!lost) {
                    hidden = cell;
                    cell.setAlpha(0);
                }
            } else {
                // not on this page: it goes down to where the drawer lives
                lost = true;
                float s = cfg.iconPx(a), x = HomeView.this.getWidth() / 2f, y = HomeView.this.getHeight() - s * 1.2f;
                from.set(x - s / 2, y - s / 2, x + s / 2, y + s / 2);
            }
            final float scale = a.animScale();
            if (scale > 0) spring.tune(.444f * (float) (Math.max(Spring.pace, scale) / Spring.pace), .80f);
            else spring.tune(cfg.closing(), cfg.motion == 1 ? .80f : 1);
            postOnAnimation(() -> {
                if (launch == Launch.this) spring.to(0, 0, HomeView.this::endLaunch);
            });
        }

        @Override
        protected void onDraw(Canvas c) {
            // the icon swings together with the screen it stands on; past the end it is a little smaller for a moment
            float v = Math.max(-.12f, Math.min(1, spring.value)), w = getWidth(), h = getHeight(), z = zoom.value;
            to.set(w / 2 + (from.left - w / 2) * z, h / 2 + (from.top - h / 2) * z, w / 2 + (from.right - w / 2) * z, h / 2 + (from.bottom - h / 2) * z);
            float sv = Math.max(0, v);
            float il = to.left * (1 - v), it = to.top * (1 - v), ir = to.right + (w - to.right) * v, ib = to.bottom + (h - to.bottom) * v;
            float pivX = (a.aimX - .085f) / .83f * w, pivY = (a.aimY - .085f) / .83f * h, sc = .17f + .83f * sv;
            float wl = pivX * (1 - sc), wt = pivY * (1 - sc), wr = pivX + (w - pivX) * sc, wb = pivY + (h - pivY) * sc;
            float blend = Math.max(0, Math.min(1, (v - .12f) / .43f));
            now.set(il + (wl - il) * blend, it + (wt - it) * blend, ir + (wr - ir) * blend, ib + (wb - ib) * blend);
            if (v > 0) {
                float r = Math.min(now.width(), now.height()) / 2 * (1 - sv) + px(30) * sv;
                paint.setColor(Art.fade(body, Math.round(255 * Math.min(1, v * 6))));
                c.drawRoundRect(now, r, r, paint);
            }
            if (icon == null) return;
            float s = to.width() + (px(104) - to.width()) * v;
            paint.setColor(Art.fade(0xFF000000, lost ? Math.round(255 * Math.max(0, Math.min(1, v * 2))) : 255));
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
        if (ui.closeSheet()) return true;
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
            if (!drawer.closeShelf()) openDrawer(false);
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
                if (spins && cfg.spin == 1 && drawer.open == 0) {
                    if (spinning) until = android.os.SystemClock.uptimeMillis() + 8000;
                    else spin(true);
                }
                downX = e.getX();
                downY = e.getY();
                // from the very bottom it is the way home: the picture turns around and goes into its icon by itself
                fromBottom = downY > getHeight() - Math.max(bottom, px(36));
                swept = fromBottom;
                if (menu() == null && resize == null && (drawer.open == 0 || drawer.open == 1)) {
                    longWaits = true;
                    postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (!swept && Math.hypot(e.getX() - downX, e.getY() - downY) > slop) {
                    swept = true;
                    sweep();
                }
                if (longWaits && Math.hypot(e.getX() - downX, e.getY() - downY) > slop) stopLong();
                break;
            default:
                stopLong();
        }
        return super.dispatchTouchEvent(e);
    }

    /** This finger has already moved. */
    private boolean swept, fromBottom;

    /** The finger moves the screen while an app is on its way: a start that has not begun is called off, the pictures melt instead of hanging over the menu. */
    private void sweep() {
        if (flights.isEmpty() && launch == null) return;
        if (above != null) {
            // the app itself is already coming
            if (!a.callOff()) return;
            above = null;
            tapped = null;
            turn++;
        }
        for (Flight f : new ArrayList<>(flights)) f.melt();
        if (launch != null) {
            launch.spring.stop();
            removeView(launch);
            launch = null;
            if (hidden != null) hidden.setAlpha(1);
            hidden = null;
        }
    }

    private void stopLong() {
        longWaits = false;
        removeCallbacks(longPress);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (menu() != null || resize != null || folder != null) return false;
        track(e);
        return mode == PAGES || mode == DRAWER || mode == DONE || mode == SHELF;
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
                drawer.settle();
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
                } else if (mode == SHELF) drawer.drag(dx);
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
                } else if (mode == SHELF) {
                    drawer.drop(vx);
                } else if (mode == NONE && e.getActionMasked() == MotionEvent.ACTION_UP && drawer.open == 0 && cfg.tap2 != 0) {
                    boolean twice = e.getEventTime() - lastTap < 320;
                    lastTap = twice ? 0 : e.getEventTime();
                    if (twice) a.act(cfg.tap2, "tap2App");
                }
                mode = NONE;
                break;
        }
    }

    /** The further past the edge, the harder it goes. */
    private static float rubber(float v) { return (1 - 1 / (v * .55f + 1)) * .5f; }

    private int choose(float dx, float dy) {
        if (drawer.open == 1 && Math.abs(dx) > 1.3f * Math.abs(dy) && drawer.swipes(downY)) return drawer.turn(dx < 0 ? 1 : -1) ? SHELF : CHILD;
        if (drawer.open > 0) return dy > Math.abs(dx) && drawer.atTop() ? DRAWER : CHILD;
        if (Math.abs(dx) > Math.abs(dy)) return PAGES;
        if (scrolls(this, dy < 0 ? 1 : -1, downX, downY)) return CHILD;
        if (fromBottom && dy < 0 && above != null && drawer.open == 0) {
            a.abortLaunch();
            return DONE;
        }
        if (dy < 0) return up() ? DONE : DRAWER;
        if (cfg.down == 0) return CHILD;
        a.act(cfg.down, "downApp");
        return DONE;
    }

    /** A swipe up that began on an icon or a folder may have a meaning of its own. */
    private boolean up() {
        if (!cfg.folderUp && cfg.iconUp == 0) return false;
        PageView p = downY >= dock.getTop() ? dock : pages.get(page());
        View v = p.under(downX - (p == dock ? dock.getLeft() : pager.getLeft()), downY - (p == dock ? dock.getTop() : pager.getTop()));
        Item it = v == null ? null : (Item) v.getTag();
        if (it == null || it.widget) return false;
        if (it.folder) {
            List<App> in = cfg.folderUp ? apps(it) : new ArrayList<>();
            if (in.isEmpty()) return false;
            a.launch(in.get(0), v);
            return true;
        }
        App one = store.byKey.get(it.key);
        if (cfg.iconUp == 0 || one == null) return false;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        dragX = downX;
        dragY = downY;
        itemMenu(it, one, false, null);
        return true;
    }

    // --- Plates that turn around their signs

    private final boolean spins;
    private boolean spinning;
    private long spun, until;
    private final Runnable turner = this::turn;

    /** @param on the screen is in front. For a while or always, as it is set */
    void spin(boolean on) {
        removeCallbacks(turner);
        spinning = on && spins;
        until = android.os.SystemClock.uptimeMillis() + 8000;
        spun = 0;
        if (spinning) postOnAnimation(turner);
        else if (Cell.turn != 0) {
            Cell.turn = 0;
            dots();
        }
    }

    private void turn() {
        if (!spinning) return;
        long now = android.os.SystemClock.uptimeMillis();
        boolean seen = drawer.open < .4f && folder == null;
        // half of the frames is enough for a slow turn; while something else moves the screen is one ready picture
        if (now - spun >= 28 && seen && flights.isEmpty() && launch == null && !paging.running() && mode != PAGES && !zoom.running()) {
            float step = spun == 0 ? 0 : Math.min(60, now - spun) * .022f, whole = Art.turns(cfg.shape);
            spun = now;
            float next = Cell.turn + step;
            // it stops where the plate looks as if it had never moved
            boolean over = cfg.spin == 1 && now > until && (int) (next / whole) != (int) (Cell.turn / whole);
            Cell.turn = over ? 0 : next % 360;
            for (PageView p : new PageView[]{dock, pages.isEmpty() ? null : pages.get(page())}) {
                if (p != null) for (int i = 0; i < p.getChildCount(); i++) if (p.getChildAt(i) instanceof Cell) p.getChildAt(i).invalidate();
            }
            if (over) {
                spinning = false;
                return;
            }
        } else if (now - spun > 60) spun = now;
        // not asked in between: every question wakes the phone
        postOnAnimationDelayed(turner, 24);
    }

    /** News of notifications: only the dots are drawn again. */
    void dots() {
        for (int n = -1; n < pages.size(); n++) {
            PageView p = n < 0 ? dock : pages.get(n);
            if (p != null) for (int i = 0; i < p.getChildCount(); i++) if (p.getChildAt(i) instanceof Cell) p.getChildAt(i).invalidate();
        }
        drawer.dots();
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
        } else if (drawer.open == 1 && drawer.shelf(downX, downY) != null) {
            Shelf s = drawer.shelf(downX, downY);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            MotionEvent stop = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, downX, downY, 0);
            super.dispatchTouchEvent(stop);
            stop.recycle();
            MenuView m = new MenuView(ui);
            int at = store.shelves.indexOf(s);
            if (at > 0) m.add(Art.BACK, Str.s(R.string.shelf_left), () -> shift(s, -1));
            if (at < store.shelves.size() - 1) m.add(Art.GO, Str.s(R.string.shelf_right), () -> shift(s, 1));
            m.add(Art.TUNE, Str.s(R.string.shelf_edit), () -> a.shelf(store.shelves.indexOf(s), null)).add(Art.DELETE, Str.s(R.string.shelf_delete), () -> {
                store.shelves.remove(s);
                store.saveShelves();
                drawer.closeShelf();
                drawer.fill();
            }).show(this, downX, downY, top, bottom);
            return;
        } else if (drawer.open == 1) {
            Cell c = drawer.under(downX, downY);
            if (c == null || c.app == null) return;
            found = c;
            one = c.app;
            it = Item.app(one.key, one.label);
            isNew = true;
        } else if (drawer.open == 0 && mode == NONE) {
            PageView p = downY >= dock.getTop() ? dock : pages.get(page());
            found = p.under(downX - (p == dock ? dock.getLeft() : pager.getLeft()), downY - (p == dock ? dock.getTop() : pager.getTop()));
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
            MenuView all = new MenuView(ui);
            Quick.desk(a, cfg.quickDesk, all);
            all.rounded();
            all.add(Art.WIDGETS, Str.s(R.string.widgets), a::pickWidget).add(Art.WALL, Str.s(R.string.wallpaper), a::wallpaper).add(Art.LOCK, Str.s(cfg.fixed ? R.string.unfix : R.string.fix_screen), () -> a.fixed(!cfg.fixed)).add(Art.TUNE, Str.s(R.string.settings), a::settings)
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
        // parts of the phone itself are left alone
        final boolean own = one != null && !a.system(one);
        if (one != null) {
            Runnable[] run = {() -> a.info(one), () -> a.fix(one), () -> a.uninstall(one), () -> a.hide(one), () -> a.share(one)};
            for (int i = 0; i < run.length; i++) if (Quick.has(cfg.quickApp, i) && (i != Quick.DELETE || own)) m.round(Quick.APP_ICONS[i], Str.s(Quick.APP_NAMES[i]), run[i]);
            m.rounded();
            a.shortcuts(one, m);
        }
        if (it.widget) m.add(Art.RESIZE, Str.s(R.string.resize), () -> startResize(it));
        if (it.folder) {
            if (it.big() != 2) m.add(Art.BIG4, Str.s(R.string.folder_4), () -> size(it, 2));
            if (it.big() != 3) m.add(Art.BIG9, Str.s(R.string.folder_9), () -> size(it, 3));
            if (it.big() != 0) m.add(Art.FOLDER, Str.s(R.string.folder_1), () -> size(it, 0));
        }
        if (parent != null && !parent.keys()[0].equals(it.key)) m.add(Art.FIRST, Str.s(R.string.folder_first), () -> {
            parent.first(it.key);
            store.save();
            closeFolder();
        });
        if (isNew) m.add(Art.HOME, Str.s(R.string.to_home), () -> {
            if (!grid.place(store.items, it, page())) return;
            if (parent != null) leave(parent, it.key);
            store.save();
            if (folder != null) folder.gone();
            openDrawer(false);
            build();
            goTo(it.page);
        });
        else m.add(Art.REMOVE, Str.s(R.string.off_home), () -> remove(it));
        if (isNew && parent == null && one != null && cfg.shelves) shelves(m, one);
        if (one != null) {
            // what is not a button is a line
            if (!Quick.has(cfg.quickApp, Quick.ICON)) m.add(Art.TUNE, Str.s(R.string.edit_icon), () -> a.fix(one));
            if (!Quick.has(cfg.quickApp, Quick.INFO)) m.add(Art.INFO, Str.s(R.string.about_app), () -> a.info(one));
            if (own && !Quick.has(cfg.quickApp, Quick.DELETE)) m.add(Art.DELETE, Str.s(R.string.uninstall), () -> a.uninstall(one));
        }
        m.show(this, dragX, dragY, top, bottom);
    }

    /** @param big places on a side, 0 for a usual folder */
    private void size(Item it, int big) {
        if (big == 0) it.small();
        else if (it.big() == 0 && !grid.grow(store.items, it, page(), 4, 4)) {
            android.widget.Toast.makeText(a, Str.s(R.string.folder_room), android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        it.widgetId = big;
        Grid.closeDock(store.items);
        store.save();
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        build();
        if (it.page != Item.DOCK) goTo(it.page);
    }

    /** A folder of the menu changes places with its neighbour. */
    private void shift(Shelf s, int by) {
        store.shift(s, by);
        store.saveShelves();
        drawer.fill();
    }

    /** Into a folder of the menu and out of it. */
    private void shelves(MenuView m, App one) {
        final Shelf now = drawer.shelf();
        if (now != null) {
            m.add(Art.REMOVE, Str.s(R.string.shelf_out), () -> {
                now.set(one.key, one.group, false);
                store.saveShelves();
                drawer.fill();
            });
            return;
        }
        m.add(Art.FOLDER, Str.s(R.string.shelf_in), () -> {
            final List<Shelf> free = new ArrayList<>();
            List<String> names = new ArrayList<>();
            for (Shelf s : store.shelves) {
                if (s.has(one.key, one.group)) continue;
                free.add(s);
                names.add(ShelvesActivity.title(s));
            }
            names.add("+ " + Str.s(R.string.new_shelf));
            ui.sheet(one.label, names, null, -1, n -> {
                if (n == free.size()) {
                    a.shelf(ShelvesActivity.NEW, one.key);
                    return;
                }
                free.get(n).set(one.key, one.group, true);
                store.saveShelves();
                drawer.fill();
            });
        });
    }

    private void remove(Item it) {
        View v = null;
        for (PageView p : new PageView[]{dock, pages.get(page())}) for (int i = 0; i < p.getChildCount(); i++) if (p.getChildAt(i).getTag() == it) v = p.getChildAt(i);
        final View gone = v;
        if (gone == null || cfg.turbo) {
            drop(it);
            return;
        }
        fast(gone, true);
        new Spring(.26f, 1, 1, k -> {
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
                c.translate(v.getLeft() + (p == dock ? dock.getLeft() : pager.getLeft()), v.getTop() + (p == dock ? dock.getTop() : pager.getTop()));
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
                if (!moved && !held() && Math.hypot(dragX - downX, dragY - downY) > slop) lift();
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
                    boolean tried = held() && Math.hypot(e.getX() - downX, e.getY() - downY) > 2 * slop;
                    cancelDrag();
                    if (tried) a.fixedHint();
                    else itemMenu(it, one, isNew, parent);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelDrag();
                break;
        }
    }

    /** The screen is locked: only something new from the menu may be put on it. */
    private boolean held() { return cfg.fixed && !(fresh && origin == null); }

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
            boolean low = dragY >= dock.getTop() && !item.widget && item.w == 2;
            PageView p = low ? dock : pages.get(page());
            int y0 = low ? dock.getTop() : pager.getTop();
            int x0 = low ? dock.getLeft() : pager.getLeft();
            float ux = p.unitX(), uy = p.unitY();
            // the middle of the picture decides
            float x = (dragX - grabX + picture.getWidth() / 2f - x0 - p.side() - p.shift()) / ux - item.w / 2f;
            float y = (dragY - grabY + picture.getHeight() / 2f - y0) / uy - item.h / 2f;
            Item under = item.widget || item.w > 2 ? null : Grid.at(store.items, item, p.page, Math.round(x + 1), Math.round(y + 1), 1, 1);
            if (under != null && under.big() > 0) {
                // into a big folder from any side; near its edge the icon goes past it
                if (!item.folder && x + 1 > under.x + .4f && x + 1 < under.x + under.w - .4f && y + 1 > under.y + .4f && y + 1 < under.y + under.h - .4f) {
                    swap = under;
                    join = true;
                    set(p.page, under.x, under.y);
                    under = null;
                    x = Float.NaN;
                }
            }
            if (Float.isNaN(x)) {
                // the place is chosen
            } else if (item.big() > 0 && push(p.page, 2 * Math.round(x / 2), 2 * Math.round(y / 2)) != null) {
                set(p.page, 2 * Math.round(x / 2), 2 * Math.round(y / 2));
            } else if (under != null && !under.widget && under.big() == 0) {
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

    /** Icons under a big folder step aside. */
    private java.util.Map<Item, int[]> push(int page, int x, int y) { return grid.push(store.items, item, page, x, y, item.w, item.h); }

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
            java.util.Map<Item, int[]> aside = it.big() > 0 ? push(page, x, y) : null;
            if (aside != null) for (java.util.Map.Entry<Item, int[]> e : aside.entrySet()) e.getKey().at(page, e.getValue()[0], e.getValue()[1]);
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
        resize.done();
        removeView(resize);
        resize = null;
    }

    /** A frame around the widget with four handles; a touch elsewhere finishes. The frame and the widget follow the finger, the cells are shown under them. */
    private final class ResizeView extends View {
        private final Item it;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        /** 1 left, 2 top, 4 right, 8 bottom. */
        private int edge;
        /** Where it was laid out, where it is drawn now, where the settling began. */
        private final RectF base = new RectF(), now = new RectF(), start = new RectF();
        private float grabX, grabY;
        private int gx, gy, gw, gh;
        private final Spring grow = new Spring(.36f, .6f, 0, v -> invalidate());
        private final Spring settle = new Spring(.36f, .70f, 1, this::settled);

        ResizeView(Item it) {
            super(a);
            this.it = it;
        }

        private View view() {
            PageView p = it.page < pages.size() ? pages.get(it.page) : null;
            if (p != null) for (int i = 0; i < p.getChildCount(); i++) if (p.getChildAt(i).getTag() == it) return p.getChildAt(i);
            return null;
        }

        private RectF cells(int x, int y, int w, int h) {
            RectF r = new RectF(pages.get(it.page).place(x, y, w, h, true));
            r.offset(pager.getLeft(), pager.getTop());
            return r;
        }

        /** The widget is stretched as a picture; it gets its real size once, when the finger is lifted. */
        private void stretch() {
            View v = view();
            if (v != null && base.width() > 0 && base.height() > 0) {
                v.setPivotX(0);
                v.setPivotY(0);
                v.setScaleX(now.width() / base.width());
                v.setScaleY(now.height() / base.height());
                v.setTranslationX(now.left - base.left);
                v.setTranslationY(now.top - base.top);
            }
            invalidate();
        }

        private void settled(float v) {
            now.set(start.left + (base.left - start.left) * v, start.top + (base.top - start.top) * v,
                    start.right + (base.right - start.right) * v, start.bottom + (base.bottom - start.bottom) * v);
            stretch();
        }

        void done() {
            grow.stop();
            settle.stop();
            View v = view();
            if (v == null) return;
            fast(v, false);
            v.setScaleX(1);
            v.setScaleY(1);
            v.setTranslationX(0);
            v.setTranslationY(0);
            v.setPivotX(v.getWidth() / 2f);
            v.setPivotY(v.getHeight() / 2f);
        }

        private float[][] dots(RectF r) { return new float[][]{{r.left, r.centerY()}, {r.centerX(), r.top}, {r.right, r.centerY()}, {r.centerX(), r.bottom}}; }

        @Override
        protected void onDraw(Canvas c) {
            if (edge == 0 && !settle.running()) now.set(cells(it.x, it.y, it.w, it.h));
            RectF r = new RectF(now);
            paint.setStyle(Paint.Style.FILL);
            if (edge != 0) {
                paint.setColor(Art.fade(ui.p.primary, 70));
                c.drawRoundRect(cells(gx, gy, gw, gh), px(24), px(24), paint);
            }
            float in = (1 - grow.value) * px(26);
            r.inset(in, in);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(px(3));
            paint.setColor(ui.p.primary);
            c.drawRoundRect(r, px(24), px(24), paint);
            paint.setStyle(Paint.Style.FILL);
            float[][] dots = dots(r);
            for (int i = 0; i < 4; i++) {
                float k = Math.max(0, grow.value) * (edge == 1 << i ? 1.35f : 1);
                paint.setColor(ui.p.primary);
                c.drawCircle(dots[i][0], dots[i][1], px(10) * k, paint);
                paint.setColor(ui.p.onPrimary);
                c.drawCircle(dots[i][0], dots[i][1], px(4) * k, paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX(), y = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    settle.stop();
                    base.set(cells(it.x, it.y, it.w, it.h));
                    now.set(base);
                    float[][] dots = dots(now);
                    edge = 0;
                    double min = px(30);
                    for (int i = 0; i < 4; i++) {
                        double d = Math.hypot(x - dots[i][0], y - dots[i][1]);
                        if (d >= min) continue;
                        min = d;
                        edge = 1 << i;
                        grabX = x - dots[i][0];
                        grabY = y - dots[i][1];
                    }
                    if (edge == 0) {
                        if (!now.contains(x, y)) closeResize();
                        break;
                    }
                    gx = it.x;
                    gy = it.y;
                    gw = it.w;
                    gh = it.h;
                    View v = view();
                    if (v != null) fast(v, true);
                    stretch();
                    break;
                }
                case MotionEvent.ACTION_MOVE: {
                    if (edge == 0) break;
                    PageView p = pages.get(it.page);
                    float ux = p.unitX(), uy = p.unitY(), left = pager.getLeft() + p.side(), up = pager.getTop();
                    x -= grabX;
                    y -= grabY;
                    if (edge == 1) now.left = Math.max(left, Math.min(x, base.right - ux * 2 * .85f));
                    if (edge == 2) now.top = Math.max(up, Math.min(y, base.bottom - uy * 2 * .85f));
                    if (edge == 4) now.right = Math.min(pager.getRight() - p.side(), Math.max(x, base.left + ux * 2 * .85f));
                    if (edge == 8) now.bottom = Math.min(up + p.getHeight(), Math.max(y, base.top + uy * 2 * .85f));
                    int s = grid.step(it), nx = it.x, ny = it.y, right = it.x + it.w, low = it.y + it.h;
                    if (edge == 1) nx = Math.min(Math.round((x - left) / ux / s) * s, right - 2);
                    if (edge == 2) ny = Math.min(Math.round((y - up) / uy / s) * s, low - 2);
                    if (edge == 4) right = Math.max(Math.round((x - left) / ux / s) * s, it.x + 2);
                    if (edge == 8) low = Math.max(Math.round((y - up) / uy / s) * s, it.y + 2);
                    if ((nx != gx || ny != gy || right - nx != gw || low - ny != gh) && grid.fits(store.items, it, it.page, nx, ny, right - nx, low - ny)) {
                        gx = nx;
                        gy = ny;
                        gw = right - nx;
                        gh = low - ny;
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    }
                    stretch();
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (edge == 0) break;
                    edge = 0;
                    boolean other = gx != it.x || gy != it.y || gw != it.w || gh != it.h;
                    it.at(it.page, gx, gy);
                    it.w = gw;
                    it.h = gh;
                    start.set(now);
                    base.set(cells(gx, gy, gw, gh));
                    if (other) {
                        store.save();
                        pages.get(it.page).requestLayout();
                    }
                    settle.value = 0;
                    // the real size first, in the same frame the picture is already drawn from the new one
                    if (cfg.turbo) settle.set(1);
                    else {
                        settled(0);
                        settle.to(1, 0, () -> { if (resize == this && edge == 0) rested(); });
                    }
                    if (other) post(() -> a.sized(it));
                    break;
                }
            }
            return true;
        }

        private void rested() {
            View v = view();
            if (v != null) fast(v, false);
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
                boolean wide = join && swap != null && swap.big() > 0;
                Rect r = p.place(goalX, goalY, wide ? swap.w : item.w, wide ? swap.h : item.h, true);
                r.offset(goalPage == Item.DOCK ? dock.getLeft() : pager.getLeft(), goalPage == Item.DOCK ? dock.getTop() : pager.getTop());
                paint.setColor(Art.fade(ui.p.primary, swap == null ? 90 : 150));
                if (join && !wide) c.drawCircle(r.centerX(), goalPage == Item.DOCK ? r.centerY() : r.top + cfg.iconPx(a) / 2f + px(4), cfg.iconPx(a) * .68f, paint);
                else c.drawRoundRect(r.left, r.top, r.right, r.bottom, px(22), px(22), paint);
            }
            boolean out = dragY < zone() && drawer.open < .5f;
            String text = fresh ? Str.s(R.string.cancel) : Str.s(R.string.remove);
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

package com.zatsm1ka.launcheryou;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

import java.util.ArrayList;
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
    private final FrameLayout pager;
    private final List<PageView> pages = new ArrayList<>();
    private PageView dock;
    private final Over over;
    private final int slop, fling, name;
    private int top, bottom;

    /** Page number, with a fraction while scrolling. */
    private float at;
    private ValueAnimator anim;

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
        pager = new FrameLayout(a);
        pager.setClipChildren(false);
        drawer = new DrawerView(a, ui, cfg);
        over = new Over();
        drawer.setVisibility(INVISIBLE);
    }

    private int px(float v) { return ui.px(v); }

    private int dockHeight() { return new Cell(a, cfg, false, name, true).need() + px(24); }

    void insets(int top, int bottom) {
        if (this.top == top && this.bottom == bottom && getChildCount() > 0) return;
        this.top = top;
        this.bottom = bottom;
        drawer.insets(top, bottom);
        build();
    }

    // --- Views

    void build() {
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
        lp.setMargins(0, top + px(6), 0, bottom + h + dots);
        pager.setLayoutParams(lp);
        if (dock != null) removeView(dock);
        dock = new PageView(a, Item.DOCK, grid, px(cfg.side), px(5));
        LayoutParams d = new LayoutParams(-1, h, android.view.Gravity.BOTTOM);
        d.bottomMargin = bottom;
        addView(dock, 1, d);
        int n = Math.min(Grid.MAX_PAGES, Grid.pages(store.items));
        for (int i = 0; i < n; i++) addPage();
        for (Item i : store.items) {
            PageView p = i.page == Item.DOCK ? dock : i.page < pages.size() ? pages.get(i.page) : null;
            if (p != null) p.addView(view(i));
        }
        move(Math.min(at, n - 1));
        drawer.fill();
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
            Cell c = new Cell(a, cfg, i.page != Item.DOCK, name, true);
            c.set(store.byKey.get(i.key), i.label);
            c.setOnClickListener(x -> {
                App app = store.byKey.get(i.key);
                if (app != null) a.launch(app, x);
            });
            v = c;
        }
        v.setTag(i);
        return v;
    }

    /** New names or pictures of apps: the views stay. */
    void apps() {
        for (int n = -1; n < pages.size(); n++) {
            PageView p = n < 0 ? dock : pages.get(n);
            if (p == null) continue;
            for (int i = 0; i < p.getChildCount(); i++) {
                if (p.getChildAt(i) instanceof Cell) {
                    Item it = (Item) p.getChildAt(i).getTag();
                    ((Cell) p.getChildAt(i)).set(store.byKey.get(it.key), it.label);
                }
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
        over.invalidate();
        if (was != drawer.open > .5f) bars();
    }

    /** Dark or light system icons, whichever is readable now. */
    void bars() {
        boolean light = drawer.open > .5f ? Tone.lch(ui.page())[0] >= 55 : name != 0xFFFFFFFF;
        setSystemUiVisibility(SYSTEM_UI_FLAG_LAYOUT_STABLE | SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | (light ? SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
    }

    private interface Step { void to(float v); }

    private void animate(float from, float to, Step step) {
        if (anim != null) anim.cancel();
        if (cfg.turbo || from == to) {
            step.to(to);
            return;
        }
        anim = ValueAnimator.ofFloat(from, to);
        anim.setDuration(Math.round(150 + 110 * Math.min(1, Math.abs(to - from))));
        anim.setInterpolator(new DecelerateInterpolator(1.8f));
        anim.addUpdateListener(v -> step.to((Float) v.getAnimatedValue()));
        anim.start();
    }

    void openDrawer(boolean on) { animate(drawer.open, on ? 1 : 0, this::open); }

    void goTo(int page) { animate(at, Math.max(0, Math.min(pages.size() - 1, page)), this::move); }

    /** The home button. */
    void home() {
        closeMenu();
        closeResize();
        if (drawer.open > 0) openDrawer(false);
        else goTo(0);
    }

    /** The phone shows something else now: next time it starts from the page. */
    void rest() {
        closeMenu();
        closeResize();
        if (drawer.open == 0) return;
        if (anim != null) anim.cancel();
        open(0);
    }

    /** @return false when there is nothing to close */
    boolean back() {
        if (closeMenu()) return true;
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
        if (menu() != null || resize != null) return false;
        track(e);
        return mode == PAGES || mode == DRAWER;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (menu() != null || resize != null) return false;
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
                boolean moving = anim != null && anim.isRunning();
                if (moving) anim.cancel();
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
                    if (to < 0) to /= 4;
                    if (to > pages.size() - 1) to = pages.size() - 1 + (to - pages.size() + 1) / 4;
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
                    goTo(way > 0 ? (int) Math.floor(at) + 1 : way < 0 ? (int) Math.ceil(at) - 1 : Math.round(at));
                } else if (mode == DRAWER) {
                    float moved = drawer.open - fromOpen;
                    openDrawer(Math.abs(vy) > fling ? vy < 0 : Math.abs(moved) > .08f ? moved > 0 : fromOpen > .5f);
                }
                mode = NONE;
                break;
        }
    }

    private int choose(float dx, float dy) {
        if (drawer.open > 0) return dy > Math.abs(dx) && drawer.atTop() ? DRAWER : CHILD;
        if (Math.abs(dx) > Math.abs(dy)) return PAGES;
        if (scrolls(this, dy < 0 ? 1 : -1, downX, downY)) return CHILD;
        if (dy < 0) return DRAWER;
        a.shade();
        return CHILD;
    }

    /** A list inside a widget scrolls by itself. */
    private static boolean scrolls(View v, int way, float x, float y) {
        if (v.getVisibility() != VISIBLE || v instanceof DrawerView) return false;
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
        if (drawer.open == 1) {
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
        View v = getChildCount() == 0 ? null : getChildAt(getChildCount() - 1);
        return v instanceof MenuView ? (MenuView) v : null;
    }

    private boolean closeMenu() {
        MenuView m = menu();
        if (m != null) m.close();
        return m != null;
    }

    private void itemMenu(Item it, App one, boolean isNew) {
        MenuView m = new MenuView(ui);
        if (it.widget) m.add(Art.RESIZE, "Изменить размер", () -> startResize(it));
        if (isNew) m.add(Art.HOME, "На главный экран", () -> {
            if (!grid.place(store.items, it, page())) return;
            store.save();
            openDrawer(false);
            build();
            goTo(it.page);
        });
        else m.add(Art.REMOVE, "Убрать с экрана", () -> remove(it));
        if (one != null) {
            m.add(Art.INFO, "О приложении", () -> a.info(one));
            m.add(Art.DELETE, "Удалить с телефона", () -> a.uninstall(one));
        }
        m.show(this, dragX, dragY, top, bottom);
    }

    private void remove(Item it) {
        store.items.remove(it);
        if (it.widget) a.forget(it);
        Grid.closeDock(store.items);
        Grid.closeGaps(store.items);
        store.save();
        build();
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
                    cancelDrag();
                    itemMenu(it, one, isNew);
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelDrag();
                break;
        }
    }

    private void lift() {
        moved = true;
        source.setPressed(false);
        source.animate().cancel();
        source.setScaleX(1);
        source.setScaleY(1);
        picture = Bitmap.createBitmap(Math.max(1, source.getWidth()), Math.max(1, source.getHeight()), Bitmap.Config.ARGB_8888);
        if (fresh) {
            // from the drawer the icon is taken alone: names there have another color
            android.graphics.RectF r = ((Cell) source).icon();
            if (app.icon != null) new Canvas(picture).drawBitmap(app.icon, null, r, new Paint(Paint.FILTER_BITMAP_FLAG));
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
        int turn = 0;
        boolean over = drawer.open == 0 && dragY >= zone();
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
        if (out && !isNew) {
            cancelDrag();
            remove(it);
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
            Grid.closeDock(store.items);
            Grid.closeGaps(store.items);
            if (it.page != Item.DOCK) {
                if (anim != null) anim.cancel();
                at = it.page;
            }
            store.save();
        }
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
        moved = goal = false;
        over.invalidate();
    }

    // --- Widget size

    void startResize(Item it) {
        closeResize();
        resize = new ResizeView(it);
        addView(resize, new LayoutParams(-1, -1));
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
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(px(3));
            paint.setColor(ui.p.primary);
            c.drawRoundRect(r.left, r.top, r.right, r.bottom, px(24), px(24), paint);
            paint.setStyle(Paint.Style.FILL);
            int[][] dots = {{r.left, r.centerY()}, {r.centerX(), r.top}, {r.right, r.centerY()}, {r.centerX(), r.bottom}};
            for (int[] d : dots) {
                paint.setColor(ui.p.primary);
                c.drawCircle(d[0], d[1], px(10), paint);
                paint.setColor(ui.p.onPrimary);
                c.drawCircle(d[0], d[1], px(4), paint);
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
                float step = px(14), x = getWidth() / 2f - step * (n - 1) / 2;
                for (int i = 0; i < n; i++) {
                    float on = Math.max(0, 1 - Math.abs(i - at));
                    paint.setColor(Art.fade(name, Math.round((110 + 145 * on) * (1 - drawer.open))));
                    c.drawCircle(x + i * step, y, px(3) + px(1) * on, paint);
                }
            }
            if (item == null || !moved || picture == null) return;
            if (goal && (goalPage == Item.DOCK || goalPage == page())) {
                PageView p = pageView(goalPage);
                Rect r = p.place(goalX, goalY, item.w, item.h, true);
                r.offset(0, goalPage == Item.DOCK ? dock.getTop() : pager.getTop());
                paint.setColor(Art.fade(ui.p.primary, swap == null ? 90 : 150));
                c.drawRoundRect(r.left, r.top, r.right, r.bottom, px(22), px(22), paint);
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
            c.drawBitmap(picture, dragX - grabX, dragY - grabY, paint);
        }
    }
}

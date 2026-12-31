package com.zatsm1ka.launcheryou;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Free places on the pages. Plain Java: checked by tools/GridTest.java without a phone. */
final class Grid {
    static final int MAX_PAGES = 40;

    /** Whole cells. */
    final int cols, rows, dock;
    /** Widgets may stand on half cells. */
    final boolean half;

    Grid(int cols, int rows, int dock, boolean half) {
        this.cols = cols;
        this.rows = rows;
        this.dock = dock;
        this.half = half;
    }

    int width(int page) { return 2 * (page == Item.DOCK ? dock : cols); }

    int height(int page) { return page == Item.DOCK ? 2 : 2 * rows; }

    int step(Item i) { return i.widget && half ? 1 : 2; }

    static Item at(List<Item> all, Item skip, int page, int x, int y, int w, int h) {
        for (Item i : all) {
            if (i != skip && i.page == page && i.x < x + w && x < i.x + i.w && i.y < y + h && y < i.y + i.h) return i;
        }
        return null;
    }

    boolean fits(List<Item> all, Item skip, int page, int x, int y, int w, int h) {
        return x >= 0 && y >= 0 && x + w <= width(page) && y + h <= height(page) && at(all, skip, page, x, y, w, h) == null;
    }

    /** The free place closest to the wanted one, or null when the page is full. */
    int[] nearest(List<Item> all, Item i, int page, float x, float y) {
        if (page == Item.DOCK && (i.widget || i.w > 2)) return null;
        int s = step(i);
        int[] best = null;
        float min = Float.MAX_VALUE;
        for (int b = 0; b + i.h <= height(page); b += s) {
            for (int a = 0; a + i.w <= width(page); a += s) {
                float d = (a - x) * (a - x) + (b - y) * (b - y);
                if (d < min && at(all, i, page, a, b, i.w, i.h) == null) {
                    min = d;
                    best = new int[]{a, b};
                }
            }
        }
        return best;
    }

    /** Room for a big folder on this very place: single icons there step aside, each to the nearest free one.
     *  @return where they go, null when something bigger is in the way or the page is full. Nothing is moved yet */
    Map<Item, int[]> push(List<Item> all, Item i, int page, int x, int y, int w, int h) {
        if (page == Item.DOCK || x < 0 || y < 0 || x + w > width(page) || y + h > height(page)) return null;
        List<Item> stay = new ArrayList<>(), go = new ArrayList<>();
        for (Item o : all) {
            if (o == i || o.page != page) continue;
            if (o.x >= x + w || x >= o.x + o.w || o.y >= y + h || y >= o.y + o.h) stay.add(o);
            else if (o.widget || o.w > 2) return null;
            else go.add(o);
        }
        stay.add(ghost(page, x, y, w, h));
        Map<Item, int[]> out = new LinkedHashMap<>();
        for (Item o : go) {
            int[] to = nearest(stay, o, page, o.x, o.y);
            if (to == null) return null;
            stay.add(ghost(page, to[0], to[1], 2, 2));
            out.put(o, to);
        }
        return out;
    }

    private static Item ghost(int page, int x, int y, int w, int h) {
        Item g = Item.widget("", "", 0, w, h);
        g.at(page, x, y);
        return g;
    }

    /** A folder grows around its own place, if it can; or it goes where there is room. @param page for a folder from the dock */
    boolean grow(List<Item> all, Item i, int page, int w, int h) {
        if (w > 2 * cols || h > 2 * rows) return false;
        if (i.page != Item.DOCK) {
            page = i.page;
            Map<Item, int[]> best = null;
            int bx = 0, by = 0;
            for (int n = 0; n < 4; n++) {
                int x = i.x - (n % 2) * (w - i.w), y = i.y - n / 2 * (h - i.h);
                Map<Item, int[]> now = push(all, i, page, x, y, w, h);
                if (now == null || best != null && best.size() <= now.size()) continue;
                best = now;
                bx = x;
                by = y;
            }
            if (best != null) {
                for (Map.Entry<Item, int[]> e : best.entrySet()) e.getKey().at(page, e.getValue()[0], e.getValue()[1]);
                i.at(page, bx, by);
                i.w = w;
                i.h = h;
                return true;
            }
        }
        int ow = i.w, oh = i.h;
        all.remove(i);
        i.w = w;
        i.h = h;
        if (place(all, i, page)) return true;
        i.w = ow;
        i.h = oh;
        all.add(i);
        return false;
    }

    static int pages(List<Item> all) {
        int n = 1;
        for (Item i : all) n = Math.max(n, i.page + 1);
        return n;
    }

    /** First free place from this page on; a new page when there is none. The item must not be in the list yet. */
    boolean place(List<Item> all, Item i, int from) {
        i.w = Math.min(i.w, 2 * cols);
        i.h = Math.min(i.h, 2 * rows);
        for (int page = Math.max(0, from); page < MAX_PAGES; page++) {
            int[] p = nearest(all, i, page, 0, 0);
            // reading order: the top row first, not the closest corner
            if (p != null) p = first(all, i, page);
            if (p == null) continue;
            i.at(page, p[0], p[1]);
            all.add(i);
            return true;
        }
        return false;
    }

    private int[] first(List<Item> all, Item i, int page) {
        int s = step(i);
        for (int b = 0; b + i.h <= height(page); b += s) {
            for (int a = 0; a + i.w <= width(page); a += s) if (at(all, i, page, a, b, i.w, i.h) == null) return new int[]{a, b};
        }
        return null;
    }

    /** Fits everything into this grid: what still has its place stays, the rest moves on, to the next page if needed. */
    List<Item> reflow(List<Item> all) {
        List<Item> order = new ArrayList<>(all), out = new ArrayList<>(), moved = new ArrayList<>();
        Collections.sort(order, (a, b) -> a.page != b.page ? Integer.compare(a.page, b.page)
                : a.y != b.y ? Integer.compare(a.y, b.y) : Integer.compare(a.x, b.x));
        for (Item i : order) {
            int s = step(i);
            boolean ok = i.x % s == 0 && i.y % s == 0 && i.w % s == 0 && i.h % s == 0 && !(i.page == Item.DOCK && (i.widget || i.w > 2))
                    && i.page >= Item.DOCK && i.page < MAX_PAGES && fits(out, null, i.page, i.x, i.y, i.w, i.h);
            if (ok) out.add(i);
            else moved.add(i);
        }
        for (Item i : moved) {
            int s = step(i);
            i.w = Math.max(2, (i.w + s - 1) / s * s);
            i.h = Math.max(2, (i.h + s - 1) / s * s);
            // nothing is thrown away here: without a place the item stays in the list of the caller
            place(out, i, i.page);
        }
        return out;
    }

    /** Icons of the dock stand one after another. */
    static void closeDock(List<Item> all) {
        List<Item> dock = new ArrayList<>();
        for (Item i : all) if (i.page == Item.DOCK) dock.add(i);
        Collections.sort(dock, (a, b) -> Integer.compare(a.x, b.x));
        for (int n = 0; n < dock.size(); n++) dock.get(n).x = 2 * n;
    }

    /** Drops empty pages in the middle, so there is nothing to scroll through. */
    static void closeGaps(List<Item> all) {
        int n = pages(all);
        for (int p = n - 1; p >= 0; p--) {
            boolean empty = true;
            for (Item i : all) empty &= i.page != p;
            if (empty) for (Item i : all) if (i.page > p) i.page--;
        }
    }
}

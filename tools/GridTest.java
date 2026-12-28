package com.zatsm1ka.launcheryou;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Checks the grid and the search on a computer. */
public class GridTest {
    static void ok(boolean b, String s) { if (!b) throw new AssertionError(s); }

    static void clean(Grid g, List<Item> all, String s) {
        for (Item i : all) ok(g.fits(all, i, i.page, i.x, i.y, i.w, i.h), s + ": " + i.write());
    }

    public static void main(String[] a) {
        Grid g = new Grid(4, 6, 5, true);
        List<Item> all = new ArrayList<>();
        ok(g.place(all, Item.widget("0/p/c", "w", 1, 8, 3), 0) && all.get(0).y == 0, "first widget");
        ok(g.place(all, Item.widget("0/p/c", "w", 2, 8, 3), 0) && all.get(1).y == 3, "a widget starts at one and a half rows");
        ok(g.place(all, Item.app("0/p/a", "a"), 0) && all.get(2).y == 6 && all.get(2).x == 0, "the app is under both");
        ok(g.nearest(all, Item.widget("", "", 0, 2, 2), Item.DOCK, 0, 0) == null, "no widgets in the dock");
        Random r = new Random(1);
        for (int n = 0; n < 4000; n++) {
            Grid x = new Grid(3 + r.nextInt(5), 4 + r.nextInt(6), 3 + r.nextInt(5), r.nextBoolean());
            List<Item> l = new ArrayList<>();
            int k = r.nextInt(50);
            for (int i = 0; i < k; i++) {
                int s = x.half ? 1 : 2;
                Item it = r.nextInt(4) == 0 ? Item.widget("0/p/c" + i, "w\t" + i, i, 2 + s * r.nextInt(8), 2 + s * r.nextInt(6)) : Item.app("0/p/a" + i, "a" + i);
                if (!it.widget && r.nextInt(5) == 0) {
                    int[] p = x.nearest(l, it, Item.DOCK, r.nextInt(10), 0);
                    if (p != null) { it.at(Item.DOCK, p[0], p[1]); l.add(it); continue; }
                }
                ok(x.place(l, it, r.nextInt(3)), "room");
            }
            clean(x, l, "place");
            Grid y = new Grid(3 + r.nextInt(5), 4 + r.nextInt(6), 3 + r.nextInt(5), r.nextBoolean());
            List<Item> back = new ArrayList<>();
            for (Item i : l) back.add(Item.read(i.write()));
            List<Item> m = y.reflow(back);
            clean(y, m, "reflow");
            ok(m.size() == l.size(), "lost " + (l.size() - m.size()));
            List<Item> same = y.reflow(m);
            for (int i = 0; i < m.size(); i++) ok(same.contains(m.get(i)), "stable");
            Grid.closeGaps(m);
            Grid.closeDock(m);
            clean(y, m, "gaps");
        }
        ok(Item.read("junk") == null && Item.read("a\t1\tz\t1\t2\t2\t0\tk\tl") == null, "junk lines");
        ok(Item.read(Item.app("0/com.a/com.a.B", "x").write()).packageName().equals("com.a"), "package");
        ok(Search.best(Search.plain("Телеграм"), "ntkt") == 3 && Search.best("telegram", "еуду") == 3, "other keyboard");
        ok(Search.best(Search.plain("Google Карты"), "карт") == 1 && Search.best("карты", "икр") < 0, "words");
        System.out.println("grid and search: ok");
    }
}

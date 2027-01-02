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
        Item f = Item.app("0/a/A", "A");
        f.join(Item.app("0/b/B", "B"));
        f.join(Item.app("0/b/B", "B"));
        f = Item.read(f.write());
        ok(f.folder && f.keys().length == 2 && f.leave("0/a/", true) && !f.folder && f.key.equals("0/b/B") && !f.leave("0/b/B", false), "folder");
        Item b = Item.app("0/a/A 0/b/B 0/c/C", "F");
        b.folder = true;
        List<Item> on = new ArrayList<>();
        Grid small = new Grid(4, 6, 4, false);
        for (int i = 0; i < 20; i++) {
            Item o = i == 5 ? b : Item.app("0/x/" + i, "");
            o.at(0, i % 4 * 2, i / 4 * 2);
            on.add(o);
        }
        ok(small.grow(on, b, 0, 4, 4) && b.page == 0 && b.w == 4 && b.big() == 2 && on.size() == 20, "a folder grows");
        clean(small, on, "grown");
        b.first("0/c/C");
        ok(b.key.equals("0/c/C 0/a/A 0/b/B") && Item.read(b.write()).big() == 2, "order in a folder");
        for (int i = 20; i < 21; i++) on.add(Item.app("0/x/" + i, ""));
        on.get(20).at(1, 0, 0);
        Item b2 = on.get(0);
        b2.folder = true;
        ok(small.grow(on, b2, 0, 4, 4) && b2.page == 1, "a full page: the folder goes on");
        clean(small, on, "grown on the next page");
        b.at(Item.DOCK, 0, 0);
        ok(small.reflow(on).contains(b) && b.page != Item.DOCK, "a big folder does not fit the dock");
        ok(b.leave("0/a/A", false) && b.leave("0/b/B", false) && b.w == 2 && b.h == 2 && b.big() == 0, "the last app is small again");
        String[][] sums = {{"2+2*2", "6"}, {"200+10%", "220"}, {"(1+2)/4", "0,75"}, {"-5*-2", "10"}, {"1/3", "0,33333333"}, {"50%*80", "40"}, {"0,1+0,2", "0,3"}, {"7x8", "56"}, {"100-100", "0"}};
        for (String[] s : sums) ok(s[1].equals(Calc.count(s[0])), s[0] + " = " + Calc.count(s[0]));
        for (String s : new String[]{"2048", "1/0", "((1", "7-zip", "5+", "+7999", "1..2+1"}) ok(Calc.count(s) == null, s + " = " + Calc.count(s));
        // the finger lets go fast: the page goes on without a jump and stops where it has to
        double w = 2 * Math.PI / .45;
        for (double z : new double[]{1, .78}) {
            ok(Math.abs(Spring.at(0, .3, 1, 4, w, z) - .3) < 1e-9, "spring starts where the finger was");
            ok(Math.abs((Spring.at(1e-5, .3, 1, 4, w, z) - .3) / 1e-5 - 4) < .01, "and with its speed");
            ok(Math.abs(Spring.at(2, .3, 1, 4, w, z) - 1) < 1e-3, "and stops");
        }
        Object[][] sorts = {{-1, "com.ftband.mono", Groups.MONEY}, {-1, "ua.privatbank.ap24", Groups.MONEY}, {4, "org.example", Groups.TALK}, {0, "com.any", Groups.GAMES}, {-1, "com.zhiliaoapp.musically", Groups.TALK},
                {-1, "com.google.android.youtube", Groups.MEDIA}, {-1, "com.spotify.music", Groups.MEDIA}, {-1, "com.google.android.apps.maps", Groups.WAYS}, {-1, "ua.novaposhta", Groups.SHOPS}, {-1, "org.telegyou.lite", Groups.TALK},
                {-1, "com.android.settings", -1}, {-1, "com.example.player2x", -1}, {-1, "com.google.android.gm", Groups.WORK}, {-1, "com.antivirus", -1}, {-1, "ua.com.rozetka.shop", Groups.SHOPS}};
        for (Object[] x : sorts) if (Groups.of((Integer) x[0], (String) x[1]) != (Integer) x[2]) throw new AssertionError(x[1] + " " + Groups.of((Integer) x[0], (String) x[1]));
        Shelf s = new Shelf(Groups.GAMES, "");
        ok(s.has("0/a/A", Groups.GAMES) && !s.has("0/b/B", Groups.TALK), "a kind fills itself");
        s.set("0/a/A", Groups.GAMES, false);
        s.set("0/b/B", Groups.TALK, true);
        s.name = "Mine\tx";
        s = Shelf.read("junk\n9\tx\t\t\n" + Shelf.write(java.util.Arrays.asList(s))).get(0);
        ok(!s.has("0/a/A", Groups.GAMES) && s.has("0/b/B", Groups.TALK) && s.has("0/c/C", Groups.GAMES) && s.name.equals("Mine x"), "changes by hand stay");
        Shelf own = Shelf.read(Shelf.write(java.util.Arrays.asList(new Shelf(-1, "")))).get(0);
        ok(!own.has("0/a/A", -1), "an empty folder is empty");
        // tablet grids: reflow phone -> tablet -> compact tablet -> phone without overlaps or losses
        int[][] grids = {{4, 6, 5}, {6, 5, 7}, {8, 6, 8}, {10, 9, 10}, {4, 6, 5}};
        List<Item> tab = new ArrayList<>();
        Grid base = new Grid(4, 6, 5, true);
        for (int i = 0; i < 4; i++) {
            Item d = Item.app("0/d/" + i, "d" + i);
            d.at(Item.DOCK, 2 * i, 0);
            tab.add(d);
        }
        base.place(tab, Item.widget("0/w/1", "w1", 10, 8, 3), 0);
        for (int i = 0; i < 18; i++) base.place(tab, Item.app("0/t/" + i, "t" + i), 0);
        int count = tab.size();
        for (int[] spec : grids) {
            Grid tg = new Grid(spec[0], spec[1], spec[2], true);
            List<Item> moved = tg.reflow(tab);
            ok(moved.size() == count, "tablet reflow kept all items for " + spec[0] + "x" + spec[1]);
            clean(tg, moved, "tablet " + spec[0] + "x" + spec[1]);
            tab = moved;
        }
        // spring velocity continuity and convergence for closing / gesture handoff
        double wc = 2 * Math.PI / .444;
        ok(Math.abs(Spring.at(0, 1, 0, -2.5, wc, .8) - 1) < 1e-9, "close spring starts at 1");
        ok(Math.abs(Spring.at(2.0, 1, 0, -2.5, wc, .8)) < 1e-3, "close spring settles to 0");
        // windows.py pivot math for Launch.onDraw()
        float screen = 1080f;
        for (float aim : new float[]{0.06f, 0.5f, 0.94f}) {
            float piv = (aim - 0.085f) / 0.83f * screen;
            float wl1 = piv * (1 - 1f), wr1 = piv + (screen - piv) * 1f;
            ok(Math.abs(wl1) < 0.01f && Math.abs(wr1 - screen) < 0.01f, "pivot sc=1 for " + aim);
            float sc = 0.17f;
            float wl = piv * (1 - sc), wr = piv + (screen - piv) * sc;
            ok(Math.abs((wl + wr) / 2f - aim * screen) < 0.01f, "pivot center for " + aim);
            ok(Math.abs((wr - wl) - sc * screen) < 0.01f, "pivot width for " + aim);
        }
        System.out.println("grid and search: ok");
    }
}

package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;
import java.util.TreeMap;

/** Settings, read once and passed around. Values from a file are kept inside their limits. */
final class Cfg {
    static final int BLUR = 0, TINT = 1, SOLID = 2;

    final int cols, rows, dock, side, icon, text, shape, drawerCols, back, motion;
    /** How solid the back of the menu is, percent. */
    final int veil;
    /** Color of the launcher and the themed icons: -1 as the phone, 0..359 a hue, 360 grey. */
    final int hue;
    final boolean labels, half, turbo, themed, themedMenu, letters, often, shade, lock, card;

    private Cfg(SharedPreferences p) {
        cols = num(p, "cols", 4, 3, 7);
        rows = num(p, "rows", 6, 4, 9);
        dock = num(p, "dock", 5, 3, 7);
        side = num(p, "side", 14, 0, 40);
        icon = num(p, "icon", 100, 60, 130);
        text = num(p, "text", 13, 10, 17);
        shape = num(p, "shape", 0, 0, 2);
        drawerCols = num(p, "drawerCols", 4, 3, 7);
        back = num(p, "back", TINT, 0, 2);
        motion = num(p, "motion", 1, 0, 2);
        veil = num(p, "veil", 60, 20, 100);
        hue = num(p, "hue", -1, -1, 360);
        labels = yes(p, "labels", true);
        half = yes(p, "half", true);
        turbo = yes(p, "turbo", false);
        themed = yes(p, "themed", false);
        themedMenu = yes(p, "themedMenu", false);
        letters = yes(p, "letters", false);
        often = yes(p, "often", true);
        shade = yes(p, "shade", true);
        lock = yes(p, "lock", false);
        card = yes(p, "card", true);
    }

    private static int num(SharedPreferences p, String key, int def, int min, int max) {
        try {
            return Math.max(min, Math.min(max, p.getInt(key, def)));
        } catch (ClassCastException e) {
            return def;
        }
    }

    private static boolean yes(SharedPreferences p, String key, boolean def) {
        try {
            return p.getBoolean(key, def);
        } catch (ClassCastException e) {
            return def;
        }
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("launcher", Context.MODE_PRIVATE); }

    static int hue(Context c) { return num(prefs(c), "hue", -1, -1, 360); }

    static Cfg load(Context c) { return new Cfg(prefs(c)); }

    Grid grid() { return new Grid(cols, rows, dock, half); }

    /** Side of an icon picture in pixels. */
    int iconPx(Context c) { return Math.round(56 * icon / 100f * c.getResources().getDisplayMetrics().density); }

    /** Seconds of a swing and how much it bounces: soft, springy, quick. */
    float swing() { return motion == 0 ? .50f : motion == 1 ? .40f : .27f; }

    float damping() { return motion == 1 ? .80f : 1; }

    Spring spring(float value, Spring.Step step) { return new Spring(swing(), damping(), value, step); }

    static String write(Context c) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, ?> e : new TreeMap<>(prefs(c).getAll()).entrySet()) {
            if (e.getValue() instanceof Integer || e.getValue() instanceof Boolean) b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        }
        return b.toString();
    }

    /** Replaces all settings with these lines; unknown lines are skipped. */
    static void read(Context c, String text) {
        SharedPreferences.Editor e = prefs(c).edit().clear();
        for (String line : text.split("\n")) {
            int n = line.indexOf('=');
            if (n < 1 || !line.substring(0, n).matches("[a-zA-Z]{2,20}")) continue;
            String v = line.substring(n + 1).trim();
            if (v.equals("true") || v.equals("false")) e.putBoolean(line.substring(0, n), v.equals("true"));
            else if (v.matches("-?[0-9]{1,6}")) e.putInt(line.substring(0, n), Integer.parseInt(v));
        }
        e.apply();
    }
}

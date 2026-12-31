package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;
import java.util.TreeMap;

/** Settings, read once and passed around. Values from a file are kept inside their limits. */
final class Cfg {
    static final int BLUR = 0, TINT = 1, SOLID = 2;

    final int cols, rows, dock, side, icon, text, shape, drawerCols, back, motion;
    /** How apps open and close, see Fly. */
    final int open;
    /** How solid the back of the menu is, percent. */
    final int veil;
    /** Color of the launcher and the themed icons: -1 as the phone, 0..359 a hue, 360 grey. */
    final int hue;
    /** The look of all icons on the screen and in the menu: Fix.OWN, THEMED or ACCENT. */
    final int look, lookMenu;
    /** Folders on top of the menu; their apps only there. */
    final boolean shelves, shelfOnly;
    final boolean labels, half, turbo, letters, often, card, saver, dots, folderUp;
    /** Nothing on the screen moves by a finger. */
    final boolean fixed;
    /** What double tap, swipe down and swipe up over an icon do; see HomeActivity.act. */
    final int tap2, down, iconUp;
    /** Package of the icon pack, empty for none. */
    final String pack;
    /** Turbo as it is set, without the power saver. */
    final boolean turboSet;

    private Cfg(SharedPreferences p, boolean saving) {
        cols = num(p, "cols", 4, 3, 7);
        rows = num(p, "rows", 6, 4, 9);
        dock = num(p, "dock", 5, 3, 7);
        side = num(p, "side", 14, 0, 40);
        icon = num(p, "icon", 100, 60, 130);
        text = num(p, "text", 13, 10, 17);
        shape = num(p, "shape", 0, 0, Art.SHAPES - 1);
        drawerCols = num(p, "drawerCols", 4, 3, 7);
        back = num(p, "back", TINT, 0, 2);
        motion = num(p, "motion", 1, 0, 2);
        open = num(p, "open", Fly.DROP, 0, Fly.COUNT - 1);
        veil = num(p, "veil", 60, 20, 100);
        hue = num(p, "hue", -1, -1, 360);
        labels = yes(p, "labels", true);
        half = yes(p, "half", true);
        turboSet = yes(p, "turbo", false);
        saver = yes(p, "saver", false);
        turbo = turboSet || saver && saving;
        dots = yes(p, "dots", false);
        fixed = yes(p, "fixed", false);
        folderUp = yes(p, "folderUp", false);
        // two switches of the first versions became a choice
        tap2 = num(p, "tap2", yes(p, "lock", false) ? 1 : 0, 0, 7);
        down = num(p, "down", yes(p, "shade", true) ? 2 : 0, 0, 7);
        iconUp = num(p, "iconUp", 0, 0, 1);
        pack = word(p, "pack");
        // two switches before 0.10, still in the presets
        look = num(p, "look", yes(p, "themed", false) ? Fix.THEMED : Fix.OWN, 0, 2);
        lookMenu = num(p, "lookMenu", yes(p, "themedMenu", false) ? Fix.THEMED : Fix.OWN, 0, 2);
        shelves = yes(p, "shelves", true);
        shelfOnly = yes(p, "shelfOnly", false);
        letters = yes(p, "letters", false);
        often = yes(p, "often", true);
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

    static Cfg load(Context c) {
        SharedPreferences p = prefs(c);
        return new Cfg(p, yes(p, "saver", false) && ((android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE)).isPowerSaveMode());
    }

    static String word(SharedPreferences p, String key) {
        Object v = p.getAll().get(key);
        return v instanceof String && ((String) v).matches(WORD) ? (String) v : "";
    }

    private static final String WORD = "[A-Za-z0-9_./$-]{1,240}";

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
            if (e.getValue() instanceof Integer || e.getValue() instanceof Boolean || e.getValue() instanceof String && ((String) e.getValue()).matches(WORD)) b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        }
        return b.toString();
    }

    /** Replaces all settings with these lines; unknown lines are skipped. */
    static void read(Context c, String text) {
        SharedPreferences.Editor e = prefs(c).edit().clear();
        for (String line : text.split("\n")) {
            int n = line.indexOf('=');
            if (n < 1 || !line.substring(0, n).matches("[a-zA-Z0-9]{2,20}")) continue;
            String v = line.substring(n + 1).trim();
            if (v.equals("true") || v.equals("false")) e.putBoolean(line.substring(0, n), v.equals("true"));
            else if (v.matches("-?[0-9]{1,6}")) e.putInt(line.substring(0, n), Integer.parseInt(v));
            else if (line.substring(0, n).matches("pack|tap2App|downApp") && v.matches(WORD)) e.putString(line.substring(0, n), v);
        }
        e.apply();
    }
}

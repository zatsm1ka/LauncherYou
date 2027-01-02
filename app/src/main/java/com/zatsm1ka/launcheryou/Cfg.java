package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;
import java.util.TreeMap;

/** Settings, read once and passed around. Values from a file are kept inside their limits. */
final class Cfg {
    static final int BLUR = 0, TINT = 1, SOLID = 2;

    final int cols, rows, dock, side, icon, text, shape, drawerCols, back, motion;
    /** The user's own plates, see Art.own. */
    final String shapes;
    /** A second color on the plates: 0 none, 1 across, 2 down, 3 from the middle; its hue, -1 a neighbour of the first one. */
    final int grad, gradHue;
    /** Names of the apps: the typeface, see FONTS, and a hue, -1 for the usual one. */
    final int font, textHue;
    /** Round buttons in the menus of an app and of the empty screen, one bit for each, see Quick. */
    final int quickApp, quickDesk;
    /** The black pill above everything: 0 none, 1 an island, 2 a peninsula. */
    final int island, islandWide, islandDown;
    final boolean islandIdle, islandMusic, islandNotes, islandCharge;
    /** The swipes of the phone itself stay: its own launcher remains the main one and hands over to this one. */
    final boolean relay;
    /** How apps open and close, see Fly. */
    final int open;
    /** Their speed: 1 as it is thought out, .5 half, 2 twice. */
    final float openPace, closePace;
    /** Room under the bottom row, dp. */
    final int dockUp;
    /** Plates turn around the signs: 0 never, 1 for a while, 2 always. */
    final int spin;
    /** The highest frame rate of the screen. */
    final boolean fastest;
    /** What moves behind a card: 0 as much as the phone can do, 1 everything, 2 little. */
    final int ease;
    /** A line around the screen and a sound when the charger is put in. */
    final boolean charge, chargeSound;
    /** The line: 0 even, 1 a wave; its color: 0 of the launcher, 1 green, 2 rainbow; dp. */
    final int chargeLine, chargeColor, chargeWide;
    /** Swipes from the edges for phones without their own; width of the edge in dp. */
    final boolean edgeBack, edgeHome;
    final int edgeSize;
    /** All themed icons as a picture in two colors. */
    final boolean detail;
    /** Ready signs for well-known apps. */
    final boolean signs;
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

    /** @param wide a tablet */
    private Cfg(SharedPreferences p, boolean saving, boolean wide) {
        cols = num(p, "cols", wide ? 6 : 4, 3, MOST);
        rows = num(p, "rows", wide ? 5 : 6, 4, 9);
        dock = num(p, "dock", wide ? 7 : 5, 3, MOST);
        side = num(p, "side", wide ? 40 : 14, 0, 40);
        icon = num(p, "icon", wide ? 120 : 100, 60, 160);
        text = num(p, "text", wide ? 14 : 13, 10, 20);
        shapes = word(p, "shapes");
        shape = num(p, "shape", 0, 0, Art.SHAPES - 1 + Art.own(shapes).length);
        grad = num(p, "grad", 0, 0, 3);
        gradHue = num(p, "gradHue", -1, -1, 360);
        font = num(p, "font", 0, 0, FONTS.length - 1);
        textHue = num(p, "textHue", -1, -1, 360);
        quickApp = num(p, "quickApp", Quick.APP, 0, 0x3FF);
        quickDesk = num(p, "quickDesk", Quick.DESK, 0, 0x3FF);
        island = num(p, "island", 0, 0, 2);
        islandWide = num(p, "islandWide", 20, 0, 100);
        islandDown = num(p, "islandDown", 0, -24, 40);
        islandIdle = yes(p, "islandIdle", false);
        islandMusic = yes(p, "islandMusic", true);
        islandNotes = yes(p, "islandNotes", false);
        islandCharge = yes(p, "islandCharge", true);
        // before Android 12 the system holds every start back for five seconds after "home"
        relay = android.os.Build.VERSION.SDK_INT >= 31 && yes(p, "relay", false);
        drawerCols = num(p, "drawerCols", wide ? 7 : 4, 3, MOST);
        back = num(p, "back", TINT, 0, 2);
        motion = num(p, "motion", 1, 0, 2);
        open = num(p, "open", Fly.DROP, 0, Fly.COUNT - 1);
        openPace = num(p, "openPace", 100, 40, 200) / 100f;
        closePace = num(p, "closePace", 100, 40, 200) / 100f;
        dockUp = num(p, "dockUp", 0, 0, 80);
        spin = num(p, "spin", 0, 0, 2);
        fastest = yes(p, "fastest", true);
        ease = num(p, "ease", 0, 0, 2);
        charge = yes(p, "charge", true);
        chargeSound = yes(p, "chargeSound", false);
        chargeLine = num(p, "chargeLine", 1, 0, 1);
        chargeColor = num(p, "chargeColor", 0, 0, 2);
        chargeWide = num(p, "chargeWide", 6, 2, 16);
        edgeBack = yes(p, "edgeBack", true);
        edgeHome = yes(p, "edgeHome", true);
        edgeSize = num(p, "edgeSize", 18, 10, 36);
        detail = yes(p, "detail", false);
        signs = yes(p, "signs", true);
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

    private static final String[] FONTS = {"sans-serif-medium", "sans-serif", "sans-serif-black", "sans-serif-condensed", "serif", "monospace", "casual", "cursive"};

    android.graphics.Typeface face() { return face(font); }

    static android.graphics.Typeface face(int n) { return android.graphics.Typeface.create(FONTS[n], n == 4 || n == 5 ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL); }

    /** Most columns there may be. */
    static final int MOST = 10;

    static boolean wide(Context c) { return c.getResources().getConfiguration().smallestScreenWidthDp >= 600; }

    /** What is remembered and is not a setting. */
    static SharedPreferences state(Context c) { return c.getSharedPreferences("state", Context.MODE_PRIVATE); }

    static int hue(Context c) { return num(prefs(c), "hue", -1, -1, 360); }

    /** Grows with every change of the settings. */
    static volatile int version;
    private static volatile Cfg last;
    private static volatile int lastOf = -1;
    /** Kept here: the system itself holds listeners only weakly. */
    private static final SharedPreferences.OnSharedPreferenceChangeListener CHANGED = (p, key) -> version++;

    /** Once, before everything else. */
    static void listen(Context c) { prefs(c).registerOnSharedPreferenceChangeListener(CHANGED); }

    /** The settings are read again only after they have changed: this is asked in the middle of movements. */
    static Cfg load(Context c) {
        SharedPreferences p = prefs(c);
        boolean saving = yes(p, "saver", false) && ((android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE)).isPowerSaveMode(), wide = wide(c);
        int now = version * 4 + (saving ? 2 : 0) + (wide ? 1 : 0);
        if (lastOf == now) return last;
        Cfg made = new Cfg(p, saving, wide);
        synchronized (Cfg.class) {
            last = made;
            lastOf = now;
        }
        return made;
    }

    /** How often this phone was not smooth enough, 0 to 6. Another version is measured anew. */
    static int slow(Context c) {
        SharedPreferences s = state(c);
        return s.getInt("slowOf", 0) == Start.version(c) ? s.getInt("slow", 0) : 0;
    }

    static void slow(Context c, int n) { state(c).edit().putInt("slow", n).putInt("slowOf", Start.version(c)).apply(); }

    /** The phone is at its limit: behind a card nothing moves, and the app starts earlier. */
    static boolean light(Context c, Cfg cfg) { return cfg.ease == 2 || cfg.ease == 0 && (weak(c) || slow(c) > 5); }

    /** Up to four gigabytes of memory: no luxury behind the movements. */
    static boolean weak(Context c) {
        android.app.ActivityManager m = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        android.app.ActivityManager.MemoryInfo i = new android.app.ActivityManager.MemoryInfo();
        m.getMemoryInfo(i);
        return m.isLowRamDevice() || i.totalMem < 4400L * 1024 * 1024;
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

    /** Seconds of a swing for the pictures of Fly. */
    float opening() { return (motion == 0 ? .58f : motion == 1 ? .46f : .32f) / openPace; }

    float closing() { return (motion == 0 ? .58f : motion == 1 ? .50f : .34f) / closePace; }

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
            else if (line.substring(0, n).matches("pack|tap2App|downApp|shapes") && v.matches(WORD)) e.putString(line.substring(0, n), v);
        }
        e.apply();
        version++;
    }
}

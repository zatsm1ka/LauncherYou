package com.zatsm1ka.launcheryou;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

/** Colors from the system palette (Android 12+) or from the wallpaper. */
final class Look {
    private static final int DEFAULT = 0xFF6B4EA2;

    private Look() {}

    static boolean dark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** The colors of the launcher: a picked hue or those of the phone. */
    static Pal pal(Context c) {
        int hue = Cfg.hue(c);
        if (hue < 0) return phone(c);
        return Pal.of(Tone.of(40, hue == 360 ? 0 : 52, Math.toRadians(hue)), 0, 0, dark(c));
    }

    static Pal phone(Context c) {
        boolean dark = dark(c);
        if (Build.VERSION.SDK_INT < 31) return Pal.of(wallpaper(c), 0, 0, dark);
        Pal p = Pal.of(sys(c, "accent1_600"), 0, 0, dark);
        p.primary = sys(c, dark ? "accent1_200" : "accent1_600");
        p.onPrimary = sys(c, dark ? "accent1_800" : "accent1_0");
        p.primaryC = sys(c, dark ? "accent1_700" : "accent1_100");
        p.onPrimaryC = sys(c, dark ? "accent1_100" : "accent1_900");
        p.second = sys(c, dark ? "accent2_700" : "accent2_100");
        p.onSecond = sys(c, dark ? "accent2_100" : "accent2_900");
        p.card = sys(c, dark ? "neutral1_800" : "neutral1_10");
        p.card2 = sys(c, dark ? "neutral2_700" : "neutral2_100");
        p.text = sys(c, dark ? "neutral1_100" : "neutral1_900");
        p.text2 = sys(c, dark ? "neutral2_200" : "neutral2_700");
        return p;
    }

    /** Colors for the icons. */
    static Pal icons(Context c, Cfg cfg) {
        Pal p = pal(c);
        if (cfg.hue >= 0) {
            int[] two = tint(cfg.hue, p.dark);
            p.card = two[0];
            p.primary = two[1];
            p.onPrimary = two[0];
        }
        p.grad = cfg.grad;
        if (cfg.grad > 0) {
            p.card = rich(p.card, p.primary);
            p.card3 = second(p.card, cfg.gradHue, 40);
            p.primary3 = second(p.primary, cfg.gradHue, 60);
        }
        return p;
    }

    /** On an almost white or an almost black plate nobody would see a second color: a step towards the middle, in the hue of the sign. */
    private static int rich(int plate, int sign) {
        double[] l = Tone.lch(plate), s = Tone.lch(sign);
        return Tone.of(l[0] > 50 ? Math.min(l[0], 89) : Math.max(l[0], 24), s[1] < 6 ? l[1] : Math.max(l[1], 24), s[1] < 6 ? l[2] : s[2]);
    }

    /** The other end of a gradient: as light as the first one, so the sign on it stays readable. */
    static int second(int color, int hue, double chroma) {
        double[] l = Tone.lch(color);
        if (hue == 360) return Tone.of(l[0] < 50 ? l[0] + 14 : l[0] - 14, 0, 0);
        return Tone.of(l[0], chroma, hue < 0 ? l[2] + Math.PI * .45 : Math.toRadians(hue));
    }

    /** Plate and sign of one hue. */
    static int[] tint(int hue, boolean dark) {
        boolean grey = hue == 360;
        double h = Math.toRadians(hue);
        return new int[]{Tone.of(dark ? 22 : 91, grey ? 0 : dark ? 20 : 18, h), Tone.of(dark ? 82 : 38, grey ? 0 : dark ? 50 : 62, h)};
    }

    private static final java.util.Map<String, Integer> IDS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The palette of the wallpaper is laid over the resources of the app; Resources.getSystem() never sees it. */
    private static int sys(Context c, String name) {
        Integer id = IDS.get(name);
        if (id == null) {
            id = c.getResources().getIdentifier("system_" + name, "color", "android");
            IDS.put(name, id);
        }
        return id == 0 ? DEFAULT : c.getResources().getColor(id, null);
    }

    private static volatile WallpaperColors walls;
    private static volatile boolean asked;
    private static boolean told;

    /** The phone says when the wallpaper is another one. Before that the colors are not asked for again: it is a question to another process, and it came on every way home. */
    static void listen(Context c) {
        if (Build.VERSION.SDK_INT < 27) return;
        try {
            WallpaperManager.getInstance(c).addOnColorsChangedListener((w, which) -> {
                if ((which & WallpaperManager.FLAG_SYSTEM) != 0) asked = false;
            }, new android.os.Handler(android.os.Looper.getMainLooper()));
            told = true;
        } catch (RuntimeException e) {
            android.util.Log.i("LauncherYou", "wallpaper", e);
        }
    }

    private static WallpaperColors colors(Context c) {
        if (Build.VERSION.SDK_INT < 27) return null;
        if (asked && told) return walls;
        try {
            WallpaperColors w = WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
            walls = w;
            // a phone that has just started does not know them yet
            asked = w != null;
            return w;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int wallpaper(Context c) {
        WallpaperColors w = colors(c);
        return w == null ? DEFAULT : w.getPrimaryColor().toArgb();
    }

    /** Dark names of the apps on a light wallpaper. */
    static boolean lightWall(Context c) {
        WallpaperColors w = colors(c);
        if (w == null) return false;
        if (Build.VERSION.SDK_INT >= 31) return (w.getColorHints() & WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0;
        return Tone.lch(w.getPrimaryColor().toArgb())[0] > 72;
    }

    /** Changes when the screens have to be drawn again. */
    static int hash(Context c) {
        Pal p = pal(c);
        int h = lightWall(c) ? 1 : 0;
        for (int v : new int[]{p.card, p.card2, p.primary, p.second, p.text}) h = h * 31 + v;
        return h;
    }
}

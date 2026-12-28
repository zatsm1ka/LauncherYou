package com.zatsm1ka.launcheryou;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;

/** Colors from the system palette (Android 12+) or from the wallpaper. */
final class Look {
    private static final int DEFAULT = 0xFF6B4EA2;

    private Look() {}

    static boolean dark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    static Pal pal(Context c) {
        boolean dark = dark(c);
        if (Build.VERSION.SDK_INT < 31) return Pal.of(wallpaper(c), 0, 0, dark);
        Pal p = Pal.of(sys("accent1_600"), 0, 0, dark);
        p.primary = sys(dark ? "accent1_200" : "accent1_600");
        p.onPrimary = sys(dark ? "accent1_800" : "accent1_0");
        p.primaryC = sys(dark ? "accent1_700" : "accent1_100");
        p.onPrimaryC = sys(dark ? "accent1_100" : "accent1_900");
        p.second = sys(dark ? "accent2_700" : "accent2_100");
        p.onSecond = sys(dark ? "accent2_100" : "accent2_900");
        p.card = sys(dark ? "neutral1_800" : "neutral1_10");
        p.card2 = sys(dark ? "neutral2_700" : "neutral2_100");
        p.text = sys(dark ? "neutral1_100" : "neutral1_900");
        p.text2 = sys(dark ? "neutral2_200" : "neutral2_700");
        return p;
    }

    /** Colors for the icons: those of the phone or the ones picked in the settings. */
    static Pal icons(Context c, Cfg cfg) {
        Pal p = pal(c);
        if (cfg.hue < 0) return p;
        int[] two = tint(cfg.hue, p.dark);
        p.card = two[0];
        p.primary = two[1];
        p.onPrimary = two[0];
        return p;
    }

    /** Plate and sign of one hue. */
    static int[] tint(int hue, boolean dark) {
        boolean grey = hue == 360;
        double h = Math.toRadians(hue);
        return new int[]{Tone.of(dark ? 22 : 91, grey ? 0 : dark ? 20 : 18, h), Tone.of(dark ? 82 : 38, grey ? 0 : dark ? 50 : 62, h)};
    }

    private static int sys(String name) {
        int id = Resources.getSystem().getIdentifier("system_" + name, "color", "android");
        return id == 0 ? DEFAULT : Resources.getSystem().getColor(id, null);
    }

    private static WallpaperColors colors(Context c) {
        if (Build.VERSION.SDK_INT < 27) return null;
        try {
            return WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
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

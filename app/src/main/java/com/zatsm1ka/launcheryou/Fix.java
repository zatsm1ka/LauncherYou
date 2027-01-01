package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.SharedPreferences;

/** What the user has changed for one app: the look of its icon, its name, hidden or not. */
final class Fix {
    static final int SAME = -1, OWN = 0, THEMED = 1, ACCENT = 2;

    int kind = SAME, scale = 100, up;
    boolean hidden;
    /** Themed as a picture in two colors, not as a cut out sign. */
    boolean detail;
    String name = "";
    /** When the user has put an own picture here; 0 when there is none. */
    long picture;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("fixes", Context.MODE_PRIVATE); }

    static Fix load(Context c, String key) {
        Fix f = new Fix();
        f.picture = file(c, key).lastModified();
        String[] s = prefs(c).getString(key, "").split(";", 5);
        if (s.length < 5) return f;
        try {
            int n = Integer.parseInt(s[0]);
            f.detail = n >= 9;
            f.kind = Math.max(-1, Math.min(2, f.detail ? n - 10 : n));
            f.scale = Math.max(50, Math.min(150, Integer.parseInt(s[1])));
            f.up = Math.max(-20, Math.min(20, Integer.parseInt(s[2])));
        } catch (NumberFormatException e) {
            return f;
        }
        f.hidden = s[3].equals("1");
        f.name = s[4];
        return f;
    }

    // --- Own pictures: a file for each app, already small

    private static java.io.File dir(Context c) { return new java.io.File(c.getFilesDir(), "pictures"); }

    /** The package stands in the name, so the picture can go together with the app. */
    private static java.io.File file(Context c, String key) { return new java.io.File(dir(c), key.replace('/', '~') + ".png"); }

    static android.graphics.drawable.Drawable picture(Context c, String key) {
        android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(file(c, key).getPath());
        return b == null ? null : new android.graphics.drawable.BitmapDrawable(c.getResources(), b);
    }

    /** @param b null takes it away */
    static void picture(Context c, String key, android.graphics.Bitmap b) throws java.io.IOException {
        java.io.File f = file(c, key);
        if (b == null) {
            f.delete();
            return;
        }
        dir(c).mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
            b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    /** The app is gone. */
    static void forget(Context c, String start) {
        java.io.File[] all = dir(c).listFiles((d, n) -> n.startsWith(start.replace('/', '~')));
        if (all != null) for (java.io.File f : all) f.delete();
    }

    void save(Context c, String key) {
        String s = write();
        if (s.equals(new Fix().write())) prefs(c).edit().remove(key).apply();
        else prefs(c).edit().putString(key, s).apply();
    }

    String write() { return (detail ? kind + 10 : kind) + ";" + scale + ";" + up + ";" + (hidden ? 1 : 0) + ";" + name.trim(); }

    /** Changes when the picture has to be drawn again. */
    int look() { return (detail ? 1000000 : 0) + (kind + 1) * 100000 + scale * 100 + up + 20; }

    /** The same, but with details. */
    Fix detailed() {
        Fix f = new Fix();
        f.kind = kind;
        f.scale = scale;
        f.up = up;
        f.picture = picture;
        f.detail = true;
        return f;
    }
}

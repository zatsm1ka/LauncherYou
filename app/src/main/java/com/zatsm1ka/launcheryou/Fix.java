package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.SharedPreferences;

/** What the user has changed for one app: the look of its icon, its name, hidden or not. */
final class Fix {
    static final int SAME = -1, OWN = 0, THEMED = 1, ACCENT = 2;

    int kind = SAME, scale = 100, up;
    boolean hidden;
    String name = "";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("fixes", Context.MODE_PRIVATE); }

    static Fix load(Context c, String key) {
        Fix f = new Fix();
        String[] s = prefs(c).getString(key, "").split(";", 5);
        if (s.length < 5) return f;
        try {
            f.kind = Math.max(-1, Math.min(2, Integer.parseInt(s[0])));
            f.scale = Math.max(50, Math.min(150, Integer.parseInt(s[1])));
            f.up = Math.max(-20, Math.min(20, Integer.parseInt(s[2])));
        } catch (NumberFormatException e) {
            return f;
        }
        f.hidden = s[3].equals("1");
        f.name = s[4];
        return f;
    }

    void save(Context c, String key) {
        String s = write();
        if (s.equals(new Fix().write())) prefs(c).edit().remove(key).apply();
        else prefs(c).edit().putString(key, s).apply();
    }

    String write() { return kind + ";" + scale + ";" + up + ";" + (hidden ? 1 : 0) + ";" + name.trim(); }

    /** Changes when the picture has to be drawn again. */
    int look() { return (kind + 1) * 100000 + scale * 100 + up + 20; }
}

package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.SharedPreferences;

/** Settings, read once and passed around. */
final class Cfg {
    final int cols, rows, dock, side, icon, text, shape, drawerCols;
    final boolean labels, half, turbo;

    private Cfg(SharedPreferences p) {
        cols = p.getInt("cols", 4);
        rows = p.getInt("rows", 6);
        dock = p.getInt("dock", 5);
        side = p.getInt("side", 14);
        icon = p.getInt("icon", 100);
        text = p.getInt("text", 13);
        shape = p.getInt("shape", 0);
        drawerCols = p.getInt("drawerCols", 4);
        labels = p.getBoolean("labels", true);
        half = p.getBoolean("half", true);
        turbo = p.getBoolean("turbo", false);
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("launcher", Context.MODE_PRIVATE); }

    static Cfg load(Context c) { return new Cfg(prefs(c)); }

    Grid grid() { return new Grid(cols, rows, dock, half); }

    /** Side of an icon picture in pixels. */
    int iconPx(Context c) { return Math.round(56 * icon / 100f * c.getResources().getDisplayMetrics().density); }
}

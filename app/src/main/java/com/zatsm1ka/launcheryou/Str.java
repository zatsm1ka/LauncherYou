package com.zatsm1ka.launcheryou;

import android.content.Context;

/** Texts in the language of the phone. */
final class Str {
    private static Context c;

    private Str() {}

    static void in(Context any) { if (c == null) c = any.getApplicationContext(); }

    static String s(int id) { return c.getString(id); }
}

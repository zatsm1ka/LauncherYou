package com.zatsm1ka.launcheryou;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.os.UserHandle;

/** An installed app as the launcher shows it. */
final class App {
    final String key, label, search;
    final ComponentName name;
    final UserHandle user;
    volatile Bitmap icon;

    App(String key, ComponentName name, UserHandle user, String label) {
        this.key = key;
        this.name = name;
        this.user = user;
        this.label = label;
        search = Search.plain(label);
    }

    static String key(long serial, ComponentName name) { return serial + "/" + name.getPackageName() + "/" + name.getClassName(); }
}

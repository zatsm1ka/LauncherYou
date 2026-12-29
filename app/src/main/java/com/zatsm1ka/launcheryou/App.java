package com.zatsm1ka.launcheryou;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.os.UserHandle;

/** An installed app as the launcher shows it. */
final class App {
    final String key, own, label, search;
    final ComponentName name;
    final UserHandle user;
    final boolean hidden;
    /** Profile number and package. */
    final String pack;
    /** For the home screen and for the drawer; often the same picture. */
    volatile Bitmap icon, menu;
    /** Its kind, see Groups; -1 when it is not clear. */
    volatile int group = -1;

    /** @param own the name the app gives itself */
    App(String key, ComponentName name, UserHandle user, String own, Fix fix) {
        this.key = key;
        this.name = name;
        this.user = user;
        this.own = own;
        label = fix.name.isEmpty() ? own : fix.name;
        hidden = fix.hidden;
        pack = key.substring(0, key.lastIndexOf('/'));
        search = Search.plain(label.equals(own) ? own : label + " " + own);
    }

    static String key(long serial, ComponentName name) { return serial + "/" + name.getPackageName() + "/" + name.getClassName(); }
}

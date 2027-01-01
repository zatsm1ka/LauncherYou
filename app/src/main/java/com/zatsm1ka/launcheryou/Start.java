package com.zatsm1ka.launcheryou;

import android.app.Application;
import android.content.res.Configuration;

/** Runs before everything else: the language is known from here on. */
public final class Start extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Str.in(this);
        Cfg.listen(this);
        Look.listen(this);
        android.content.SharedPreferences state = getSharedPreferences("state", MODE_PRIVATE);
        // nothing is known yet: a new phone gets the first screens, an update does not
        if (state.getAll().isEmpty()) state.edit().putInt("welcome", 1).putInt("seen", version(this)).apply();
        Item.FOLDER = Str.s(R.string.folder);
        Charge.listen(this);
    }

    static int version(android.content.Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        Item.FOLDER = Str.s(R.string.folder);
    }
}

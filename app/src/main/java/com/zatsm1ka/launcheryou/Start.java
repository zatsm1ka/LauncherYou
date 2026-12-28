package com.zatsm1ka.launcheryou;

import android.app.Application;
import android.content.res.Configuration;

/** Runs before everything else: the language is known from here on. */
public final class Start extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Str.in(this);
        Item.FOLDER = Str.s(R.string.folder);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        Item.FOLDER = Str.s(R.string.folder);
    }
}

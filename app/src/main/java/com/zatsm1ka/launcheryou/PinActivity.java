package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.os.Bundle;

/** "Add a widget" from another app, WidgetsYou for one. */
public final class PinActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LauncherApps.PinItemRequest r = ((LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE)).getPinItemRequest(getIntent());
        if (r != null && r.isValid() && r.getRequestType() == LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET) {
            HomeActivity.pin = r;
            startActivity(new Intent(this, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
    }
}

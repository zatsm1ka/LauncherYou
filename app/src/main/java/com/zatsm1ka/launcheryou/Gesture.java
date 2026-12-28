package com.zatsm1ka.launcheryou;

import android.annotation.TargetApi;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.UserHandle;
import android.util.Log;
import android.view.SurfaceControl;

import java.lang.ref.WeakReference;

/**
 * A swipe to home is drawn by the system, not by the launcher. Since Android 11 it asks where the icon of the closed app is
 * (the open "gesture_nav_contract_v1" of Launcher3), and flies the window there.
 */
@TargetApi(30)
final class Gesture {
    private static final String KEY = "gesture_nav_contract";

    final String app;
    final UserHandle user;
    private final Message back;

    private Gesture(String app, UserHandle user, Message back) {
        this.app = app;
        this.user = user;
        this.back = back;
    }

    /** @return null when nobody asks */
    static Gesture of(Intent i) {
        if (Build.VERSION.SDK_INT < 30 || i == null) return null;
        try {
            Bundle b = i.getBundleExtra(KEY + "_v1");
            if (b == null) return null;
            i.removeExtra(KEY + "_v1");
            ComponentName app = b.getParcelable(Intent.EXTRA_COMPONENT_NAME);
            UserHandle user = b.getParcelable(Intent.EXTRA_USER);
            Message back = b.getParcelable("android.intent.extra.REMOTE_CALLBACK");
            return app == null || user == null || back == null || back.replyTo == null ? null : new Gesture(app.getPackageName(), user, back);
        } catch (RuntimeException e) {
            // anyone may send this intent, also a broken one
            Log.i("LauncherYou", "gesture", e);
            return null;
        }
    }

    void answer(RectF place, SurfaceControl icon, HomeView home) {
        Bundle b = new Bundle();
        b.putParcelable(KEY + "_icon_position", place);
        b.putParcelable(KEY + "_surface_control", icon);
        last = new WeakReference<>(home);
        Message done = Message.obtain();
        done.replyTo = END;
        b.putParcelable(KEY + "_finish_callback", done);
        Message m = Message.obtain();
        m.copyFrom(back);
        m.setData(b);
        try {
            back.replyTo.send(m);
        } catch (android.os.RemoteException | RuntimeException e) {
            Log.i("LauncherYou", "gesture", e);
        }
    }

    /** One for the whole life of the app, so a careless system keeps no old screens in memory. */
    private static WeakReference<HomeView> last = new WeakReference<>(null);
    private static final Messenger END = new Messenger(new Handler(Looper.getMainLooper(), m -> {
        HomeView h = last.get();
        if (h != null) h.landed();
        return true;
    }));
}

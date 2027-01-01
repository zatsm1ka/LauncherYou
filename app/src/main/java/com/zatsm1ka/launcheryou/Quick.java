package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Build;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;

/** The round buttons on top of the menus of an app and of the empty screen. Which of them are shown is one number with a bit for each. */
final class Quick {
    static final int INFO = 0, ICON = 1, DELETE = 2, HIDE = 3, SHARE = 4;
    static final int TORCH = 0, WIFI = 1, BLUE = 2, SOUND = 3, TILES = 4, LOCK = 5, CAMERA = 6, ALARM = 7, SHOT = 8, FIND = 9;
    /** What a new phone gets. */
    static final int APP = 1 << INFO | 1 << ICON | 1 << DELETE, DESK = 1 << TORCH | 1 << WIFI | 1 << SOUND | 1 << TILES;

    static final int[] APP_NAMES = {R.string.q_info, R.string.q_icon, R.string.q_delete, R.string.q_hide, R.string.q_share};
    static final String[] APP_ICONS = {Art.INFO, Art.TUNE, Art.DELETE, Art.HIDE, Art.SHARE};
    static final int[] DESK_NAMES = {R.string.q_torch, R.string.q_wifi, R.string.q_blue, R.string.q_sound, R.string.q_tiles, R.string.q_lock, R.string.q_camera, R.string.q_alarm, R.string.q_shot, R.string.q_find};
    static final String[] DESK_ICONS = {Art.TORCH, Art.WIFI, Art.BLUE, Art.VOLUME, Art.TILES, Art.LOCK, Art.CAMERA, Art.ALARM, Art.SHOT, Art.SEARCH};

    private Quick() {}

    static boolean has(int set, int n) { return (set >> n & 1) != 0; }

    /** The buttons of the empty screen. */
    static void desk(HomeActivity a, int set, MenuView to) {
        for (int i = 0; i < DESK_NAMES.length; i++) {
            if (!has(set, i) || i == TORCH && lamp(a) == null) continue;
            final int n = i;
            MenuView.Round r = to.round(DESK_ICONS[i], Str.s(DESK_NAMES[i]), () -> run(a, n));
            if (i == TORCH) watch(a, r);
        }
    }

    private static void run(HomeActivity a, int n) {
        switch (n) {
            case TORCH: torch(a); break;
            case WIFI: a.open(new Intent(Build.VERSION.SDK_INT >= 29 ? "android.settings.panel.action.INTERNET_CONNECTIVITY" : Settings.ACTION_WIFI_SETTINGS), new Intent(Settings.ACTION_WIFI_SETTINGS)); break;
            case BLUE: a.open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), null); break;
            case SOUND: ((AudioManager) a.getSystemService(Context.AUDIO_SERVICE)).adjustSuggestedStreamVolume(AudioManager.ADJUST_SAME, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI); break;
            case TILES: a.act(HomeActivity.TILES, null); break;
            case LOCK: a.lock(); break;
            case CAMERA: a.open(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), null); break;
            case ALARM: a.open(new Intent(AlarmClock.ACTION_SHOW_ALARMS), null); break;
            case SHOT: a.shot(); break;
            case FIND: a.act(HomeActivity.FIND, null); break;
        }
    }

    // --- The torch

    private static String lamp;
    private static boolean looked, on, watched;
    private static java.lang.ref.WeakReference<MenuView.Round> shown = new java.lang.ref.WeakReference<>(null);

    /** The camera with a light at the back. @return null when the phone has none */
    private static String lamp(Context c) {
        if (looked) return lamp;
        looked = true;
        CameraManager m = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
        try {
            for (String id : m.getCameraIdList()) {
                CameraCharacteristics i = m.getCameraCharacteristics(id);
                if (Boolean.TRUE.equals(i.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)) && Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(i.get(CameraCharacteristics.LENS_FACING))) {
                    lamp = id;
                    break;
                }
            }
        } catch (CameraAccessException | RuntimeException e) {
            Log.i("LauncherYou", "torch", e);
            looked = false;
        }
        return lamp;
    }

    private static void torch(Context c) {
        try {
            ((CameraManager) c.getSystemService(Context.CAMERA_SERVICE)).setTorchMode(lamp, !on);
        } catch (CameraAccessException | RuntimeException e) {
            // another app is using the camera
            Log.i("LauncherYou", "torch", e);
        }
    }

    /** The light may be switched on from anywhere: the button shows how it is. */
    private static void watch(Context c, MenuView.Round r) {
        shown = new java.lang.ref.WeakReference<>(r);
        r.on(on);
        if (watched) return;
        watched = true;
        ((CameraManager) c.getSystemService(Context.CAMERA_SERVICE)).registerTorchCallback(new CameraManager.TorchCallback() {
            @Override
            public void onTorchModeChanged(String id, boolean now) {
                if (!id.equals(lamp)) return;
                on = now;
                MenuView.Round v = shown.get();
                if (v != null) v.on(now);
            }
        }, new android.os.Handler(android.os.Looper.getMainLooper()));
    }
}

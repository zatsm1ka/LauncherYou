package com.zatsm1ka.launcheryou;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/** Answers when the charger is put in: a line around the screen and a sound. Lives as long as the launcher does. */
final class Charge extends BroadcastReceiver {
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static MediaPlayer player;
    private static long last;

    static void listen(Context c) { c.registerReceiver(new Charge(), new IntentFilter(Intent.ACTION_POWER_CONNECTED)); }

    @Override
    public void onReceive(Context c, Intent i) {
        long now = android.os.SystemClock.uptimeMillis();
        // a loose cable reports many times
        if (last != 0 && now - last < 4000) return;
        last = now;
        Cfg cfg = Cfg.load(c);
        if (cfg.chargeSound) sound(c);
        if (cfg.charge && !cfg.turbo) {
            int level = level(c);
            if (!HomeActivity.charged(level)) SwipeService.charged(level);
        }
        IslandService.charged(level(c));
    }

    static int level(Context c) {
        int n = ((BatteryManager) c.getSystemService(Context.BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return Math.max(0, Math.min(100, n));
    }

    private static AudioAttributes kind() { return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(); }

    /** The chosen file or two soft notes. Silent when the phone is. */
    static void sound(Context c) {
        if (((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        String own = Cfg.state(c).getString("chargeFile", "");
        if (own.isEmpty()) {
            notes();
            return;
        }
        stop();
        final MediaPlayer p = new MediaPlayer();
        player = p;
        try {
            p.setAudioAttributes(kind());
            p.setDataSource(c.getApplicationContext(), Uri.parse(own));
            p.setOnPreparedListener(x -> {
                if (player != x) return;
                x.start();
                // a whole song would be too much
                UI.postDelayed(() -> { if (player == x) stop(); }, 10000);
            });
            p.setOnCompletionListener(x -> { if (player == x) stop(); });
            p.setOnErrorListener((x, a, b) -> {
                if (player == x) stop();
                return true;
            });
            p.prepareAsync();
        } catch (java.io.IOException | RuntimeException e) {
            // the file was moved or deleted
            Log.i("LauncherYou", "sound", e);
            stop();
            notes();
        }
    }

    private static void stop() {
        if (player != null) player.release();
        player = null;
    }

    private static void notes() {
        final int rate = 44100, n = rate * 9 / 10;
        short[] s = new short[n];
        double[] tone = {659.26, 987.77};
        for (int i = 0; i < n; i++) {
            double v = 0;
            for (int k = 0; k < 2; k++) {
                double t = i / (double) rate - k * .13;
                if (t < 0) continue;
                double w = 2 * Math.PI * tone[k] * t;
                v += (Math.sin(w) + .28 * Math.sin(2 * w) + .1 * Math.sin(3 * w)) * Math.exp(-t * 6.5) * Math.min(1, t * 200);
            }
            s[i] = (short) (v * .3 * 32767 * Math.min(1, (n - i) / 2000.0));
        }
        try {
            final AudioTrack t = new AudioTrack.Builder().setAudioAttributes(kind()).setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(2 * n)
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).build();
            t.write(s, 0, n);
            t.play();
            UI.postDelayed(t::release, 1500);
        } catch (RuntimeException e) {
            Log.i("LauncherYou", "notes", e);
        }
    }
}

package com.zatsm1ka.launcheryou;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.List;

/** What is playing now, for the island. Android tells it only to apps with access to notifications. Nothing is kept. */
final class Music extends MediaController.Callback implements MediaSessionManager.OnActiveSessionsChangedListener {
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static Music one;

    static String title = "", artist = "";
    static Bitmap art;
    static boolean playing;
    private static Runnable changed;

    private final Context c;
    private final MediaSessionManager all;
    private final List<MediaController> allSessions = new java.util.ArrayList<>();
    private final java.util.Map<MediaController, MediaController.Callback> watchers = new java.util.HashMap<>();
    private MediaController now;
    private Bitmap artOf;

    private Music(Context c) {
        this.c = c;
        all = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
    }

    /** @param told on the main thread after every change */
    static void start(Context c, Runnable told) {
        changed = told;
        if (one != null || !Dots.allowed(c)) return;
        Music m = new Music(c.getApplicationContext());
        ComponentName me = new ComponentName(c, Dots.class);
        try {
            m.all.addOnActiveSessionsChangedListener(m, me, UI);
            one = m;
            m.onActiveSessionsChanged(m.all.getActiveSessions(me));
        } catch (SecurityException e) {
            Log.i("LauncherYou", "music", e);
        }
    }

    static void stop() {
        Music m = one;
        one = null;
        changed = null;
        if (m == null) return;
        m.all.removeOnActiveSessionsChangedListener(m);
        m.unwatch();
        m.follow(null);
    }

    private void unwatch() {
        for (java.util.Map.Entry<MediaController, MediaController.Callback> e : watchers.entrySet()) {
            try {
                e.getKey().unregisterCallback(e.getValue());
            } catch (RuntimeException ignored) {}
        }
        watchers.clear();
        allSessions.clear();
    }

    /** Is there a player, playing or only paused? */
    static boolean here() { return one != null && one.now != null && !title.isEmpty(); }

    private MediaController pickBest() {
        MediaController best = null;
        for (MediaController m : allSessions) {
            if (best == null) best = m;
            if (on(m)) {
                best = m;
                break;
            }
        }
        return best;
    }

    @Override
    public void onActiveSessionsChanged(List<MediaController> list) {
        unwatch();
        if (list != null) {
            for (final MediaController m : list) {
                allSessions.add(m);
                MediaController.Callback cb = new MediaController.Callback() {
                    @Override
                    public void onPlaybackStateChanged(PlaybackState s) {
                        if (one != Music.this) return;
                        boolean active = s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
                        if (active && m != now) follow(m);
                        else if (m == now && active != playing) read();
                    }
                };
                try {
                    m.registerCallback(cb, UI);
                    watchers.put(m, cb);
                } catch (RuntimeException ignored) {}
            }
        }
        follow(pickBest());
    }

    private static boolean on(MediaController m) {
        PlaybackState s = m.getPlaybackState();
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
    }

    private void follow(MediaController m) {
        if (now != null && m != null && now.getSessionToken().equals(m.getSessionToken())) return;
        if (now != null) now.unregisterCallback(this);
        now = m;
        if (m != null) m.registerCallback(this, UI);
        read();
    }

    private void read() {
        MediaMetadata d = now == null ? null : now.getMetadata();
        title = word(d, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE);
        artist = word(d, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        if (title.isEmpty() && now != null) {
            if (!artist.isEmpty()) {
                title = artist;
                artist = "";
            } else {
                try {
                    CharSequence label = c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(now.getPackageName(), 0));
                    if (label != null) title = label.toString();
                } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
            }
        }
        playing = now != null && on(now);
        Bitmap b = null;
        if (d != null) for (String key : new String[]{MediaMetadata.METADATA_KEY_DISPLAY_ICON, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_ALBUM_ART}) if (b == null) b = d.getBitmap(key);
        if (b != artOf || b == null) {
            artOf = b;
            art = small(b);
        }
        if (changed != null) changed.run();
    }

    private static String word(MediaMetadata d, String a, String b) {
        if (d == null) return "";
        CharSequence s = d.getText(a);
        if (s == null || s.length() == 0) s = d.getText(b);
        return s == null ? "" : s.toString();
    }

    /** Covers are often a thousand points wide. */
    private static Bitmap small(Bitmap b) {
        if (b == null || b.isRecycled()) return null;
        try {
            int s = Math.min(b.getWidth(), b.getHeight()), n = Math.min(s, 168);
            Bitmap out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            int x = (b.getWidth() - s) / 2, y = (b.getHeight() - s) / 2;
            new android.graphics.Canvas(out).drawBitmap(b, new android.graphics.Rect(x, y, x + s, y + s), new android.graphics.Rect(0, 0, n, n), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
            return out;
        } catch (RuntimeException | OutOfMemoryError e) {
            Log.i("LauncherYou", "cover", e);
            return null;
        }
    }

    @Override
    public void onMetadataChanged(MediaMetadata d) { read(); }

    @Override
    public void onPlaybackStateChanged(PlaybackState s) {
        if (now == null) return;
        boolean active = s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
        if (!active) {
            MediaController best = pickBest();
            if (best != null && best != now && on(best)) {
                follow(best);
                return;
            }
        }
        if (active != playing) read();
    }

    @Override
    public void onSessionDestroyed() { follow(pickBest()); }

    /** @param what -1 the song before, 0 play or pause, 1 the next one */
    static void press(int what) {
        if (one == null || one.now == null) return;
        MediaController.TransportControls t = one.now.getTransportControls();
        if (what < 0) t.skipToPrevious();
        else if (what > 0) t.skipToNext();
        else if (playing) t.pause();
        else t.play();
    }

    /** The player itself. */
    static void open(Context c) {
        if (one == null || one.now == null) return;
        android.app.PendingIntent p = one.now.getSessionActivity();
        if (p != null) Island.send(c, p);
        else {
            android.content.Intent i = c.getPackageManager().getLaunchIntentForPackage(one.now.getPackageName());
            if (i != null) c.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }
}

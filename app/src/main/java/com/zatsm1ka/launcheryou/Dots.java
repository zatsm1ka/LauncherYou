package com.zatsm1ka.launcheryou;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.os.UserHandle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Which apps have something new. Only their names are taken. The text of a notification is read only when the island is told to show it, and is never kept. */
public final class Dots extends NotificationListenerService {
    /** Told on the main thread when the set of apps changes. */
    static Runnable changed;
    private static final Map<String, String> ALL = new HashMap<>();
    private static Set<String> apps = new HashSet<>();

    /** @param app profile number and package, "0/com.example" */
    static boolean on(String app) { return apps.contains(app); }

    static boolean allowed(Context c) {
        String s = android.provider.Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(new ComponentName(c, Dots.class).flattenToString());
    }

    /** After the switch in the settings. */
    static void wake(Context c) { if (allowed(c) && (Cfg.load(c).dots || Cfg.load(c).island > 0)) requestRebind(new ComponentName(c, Dots.class)); }

    @Override
    public void onListenerConnected() {
        IslandService.again();
        if (!Cfg.load(this).dots && !notes()) {
            // switched off here: then nothing is received at all
            requestUnbind();
            return;
        }
        ALL.clear();
        try {
            StatusBarNotification[] now = getActiveNotifications();
            if (now != null) for (StatusBarNotification n : now) add(n);
        } catch (RuntimeException e) {
            android.util.Log.i("LauncherYou", "dots", e);
        }
        tell();
    }

    @Override
    public void onListenerDisconnected() {
        ALL.clear();
        tell();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n) {
        // players and downloads report every second and never have a dot
        if (!n.isClearable()) {
            if (ALL.remove(n.getKey()) != null) tell();
            return;
        }
        boolean had = ALL.containsKey(n.getKey());
        add(n);
        tell();
        if (notes() && !had) show(n);
    }

    private boolean notes() {
        Cfg c = Cfg.load(this);
        return c.island > 0 && c.islandNotes;
    }

    /** One new notification for the island: only those the phone itself would sound for. */
    private void show(StatusBarNotification n) {
        Notification x = n.getNotification();
        Ranking r = new Ranking();
        RankingMap all = getCurrentRanking();
        if ((x.flags & Notification.FLAG_GROUP_SUMMARY) != 0 || n.getPackageName().equals(getPackageName())) return;
        if (all != null && all.getRanking(n.getKey(), r) && (r.getImportance() < android.app.NotificationManager.IMPORTANCE_DEFAULT || !r.matchesInterruptionFilter())) return;
        CharSequence title = x.extras.getCharSequence(Notification.EXTRA_TITLE), words = x.extras.getCharSequence(Notification.EXTRA_TEXT);
        if (title == null && words == null) return;
        android.graphics.drawable.Drawable icon = null;
        try {
            icon = getPackageManager().getApplicationIcon(n.getPackageName());
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            // an app of another profile
        }
        IslandService.note(title == null ? "" : title.toString(), words == null ? "" : words.toString().replace('\n', ' '), icon, x.contentIntent);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification n) {
        ALL.remove(n.getKey());
        tell();
    }

    private void add(StatusBarNotification n) {
        Ranking r = new Ranking();
        RankingMap all = getCurrentRanking();
        boolean show = n.isClearable() && (n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) == 0 && (all == null || !all.getRanking(n.getKey(), r) || r.canShowBadge());
        UserHandle u = n.getUser();
        if (show) ALL.put(n.getKey(), Store.get(this).serial(u) + "/" + n.getPackageName());
        else ALL.remove(n.getKey());
    }

    private static void tell() {
        Set<String> now = new HashSet<>(ALL.values());
        if (now.equals(apps)) return;
        apps = now;
        if (changed != null) changed.run();
    }
}

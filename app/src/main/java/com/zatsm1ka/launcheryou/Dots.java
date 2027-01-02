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
    static volatile boolean bound;
    private static final Map<String, String> ALL = new HashMap<>();
    /** Only integer hashes of notification content are kept (never raw text). */
    private static final Map<String, Integer> SEEN_TEXT = new HashMap<>();
    private static final Map<String, Long> SEEN_WHEN = new HashMap<>();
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
        bound = true;
        IslandService.again();
        if (!Cfg.load(this).dots && Cfg.load(this).island == 0) {
            // switched off here: then nothing is received at all
            requestUnbind();
            return;
        }
        ALL.clear();
        SEEN_TEXT.clear();
        SEEN_WHEN.clear();
        try {
            StatusBarNotification[] now = getActiveNotifications();
            if (now != null) for (StatusBarNotification n : now) {
                add(n);
                Notification x = n.getNotification();
                String[] c = x == null ? null : content(x);
                if (c != null) {
                    SEEN_TEXT.put(n.getKey(), textSig(c));
                    SEEN_WHEN.put(n.getKey(), x.when);
                }
            }
        } catch (RuntimeException e) {
            android.util.Log.i("LauncherYou", "dots", e);
        }
        tell();
    }

    @Override
    public void onListenerDisconnected() {
        bound = false;
        ALL.clear();
        SEEN_TEXT.clear();
        SEEN_WHEN.clear();
        tell();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n) {
        if (!Cfg.load(this).dots && !notes()) return;
        // players and downloads report every second and never have a dot
        if (!n.isClearable()) {
            SEEN_TEXT.remove(n.getKey());
            SEEN_WHEN.remove(n.getKey());
            if (ALL.remove(n.getKey()) != null) tell();
            return;
        }
        boolean had = ALL.containsKey(n.getKey());
        add(n);
        tell();
        if (notes()) show(n, had);
    }

    private boolean notes() {
        Cfg c = Cfg.load(this);
        return c.island > 0 && c.islandNotes;
    }

    private static int textSig(String[] c) {
        return (c[0] + "\0" + c[1]).hashCode();
    }

    private static String clean(CharSequence s) {
        return s == null ? "" : s.toString().replace('\n', ' ').trim();
    }

    /** Extracts title and text safely, including MessagingStyle apps (Telegram, WhatsApp, Messages). */
    private static String[] content(Notification x) {
        android.os.Bundle e = x.extras;
        String title = "", words = "";
        if (e != null) {
            android.os.Parcelable[] msgs = e.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (msgs != null && msgs.length > 0 && msgs[msgs.length - 1] instanceof android.os.Bundle) {
                android.os.Bundle last = (android.os.Bundle) msgs[msgs.length - 1];
                words = clean(last.getCharSequence("text"));
                title = clean(last.getCharSequence("sender"));
                if (title.isEmpty() && android.os.Build.VERSION.SDK_INT >= 28) {
                    android.app.Person p = last.getParcelable("sender_person");
                    if (p != null) title = clean(p.getName());
                }
            } else {
                CharSequence[] lines = e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                if (lines != null && lines.length > 0) {
                    for (int i = lines.length - 1; i >= 0; i--) {
                        String line = clean(lines[i]);
                        if (!line.isEmpty()) {
                            if (words.isEmpty() || lines.length > 1) words = line;
                            break;
                        }
                    }
                }
            }
            if (title.isEmpty()) title = clean(e.getCharSequence(Notification.EXTRA_TITLE));
            if (title.isEmpty()) title = clean(e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
            if (title.isEmpty()) title = clean(e.getCharSequence(Notification.EXTRA_TITLE_BIG));
            if (words.isEmpty()) words = clean(e.getCharSequence(Notification.EXTRA_TEXT));
            if (words.isEmpty()) words = clean(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
            if (words.isEmpty()) words = clean(e.getCharSequence(Notification.EXTRA_SUB_TEXT));
        }
        if (words.isEmpty()) words = clean(x.tickerText);
        return title.isEmpty() && words.isEmpty() ? null : new String[]{title, words};
    }

    /** One new notification for the island: only those the phone itself would sound for. */
    private void show(StatusBarNotification n, boolean had) {
        Notification x = n.getNotification();
        if (x == null) return;
        Ranking r = new Ranking();
        RankingMap all = getCurrentRanking();
        if ((x.flags & Notification.FLAG_GROUP_SUMMARY) != 0 || n.getPackageName().equals(getPackageName())) return;
        if (x.extras != null && (x.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 || x.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false))) return;
        if (all != null && all.getRanking(n.getKey(), r) && (r.getImportance() < android.app.NotificationManager.IMPORTANCE_DEFAULT || !r.matchesInterruptionFilter())) return;
        String[] c = content(x);
        if (c == null) return;
        int tSig = textSig(c);
        Integer prevText = SEEN_TEXT.get(n.getKey());
        Long prevWhen = SEEN_WHEN.get(n.getKey());
        if (SEEN_TEXT.size() > 200) {
            SEEN_TEXT.clear();
            SEEN_WHEN.clear();
        }
        SEEN_TEXT.put(n.getKey(), tSig);
        SEEN_WHEN.put(n.getKey(), x.when);
        boolean sameText = Integer.valueOf(tSig).equals(prevText);
        boolean sameWhen = prevWhen != null && prevWhen == x.when;
        if (had && sameText && ((x.flags & Notification.FLAG_ONLY_ALERT_ONCE) != 0 || sameWhen)) return;
        android.graphics.drawable.Drawable icon = null;
        try {
            icon = getPackageManager().getApplicationIcon(n.getPackageName());
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            // an app of another profile
        }
        IslandService.note(c[0], c[1], icon, x.contentIntent);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification n) {
        ALL.remove(n.getKey());
        SEEN_TEXT.remove(n.getKey());
        SEEN_WHEN.remove(n.getKey());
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

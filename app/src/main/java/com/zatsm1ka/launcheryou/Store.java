package com.zatsm1ka.launcheryou;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.AtomicFile;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Installed apps, their ready pictures and the layout of the home screen.
 * Pictures are drawn once and kept in files, so after a restart the screen appears without opening a single APK.
 */
final class Store {
    interface Listener {
        /** @param all false while the list still comes from the last run */
        void onApps(boolean all);
    }

    private static Store one;

    static Store get(Context c) {
        if (one == null) one = new Store(c.getApplicationContext());
        return one;
    }

    private final Context c;
    private final LauncherApps launcher;
    private final UserManager users;
    private final Handler ui = new Handler(Looper.getMainLooper()), work;
    private final AtomicFile layout;
    private final Runnable scan = this::scan;

    /** Main thread only. */
    Listener listener;
    List<App> apps = Collections.emptyList();
    Map<String, App> byKey = Collections.emptyMap();
    final List<Item> items = new ArrayList<>();
    boolean complete;
    /** Folders of the menu. */
    final List<Shelf> shelves = new ArrayList<>();
    /** Grows when the layout was changed not by the screen itself. */
    int changes;

    // worker thread only
    private final HashMap<String, Long> stamps = new HashMap<>();
    private HashMap<String, App> known = new HashMap<>();
    private String spec = "";
    private boolean scanned;

    private Store(Context c) {
        this.c = c;
        launcher = (LauncherApps) c.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        users = (UserManager) c.getSystemService(Context.USER_SERVICE);
        HandlerThread t = new HandlerThread("apps", Process.THREAD_PRIORITY_DEFAULT);
        t.start();
        work = new Handler(t.getLooper());
        layout = new AtomicFile(new File(c.getFilesDir(), "layout.txt"));
        try {
            items.addAll(read(new String(layout.readFully(), "UTF-8")));
        } catch (java.io.IOException e) {
            // the first start: the layout is made when the apps are known
        }
        shelves.addAll(Shelf.read(c.getSharedPreferences("state", Context.MODE_PRIVATE).getString("shelves", "")));
        work.post(this::cached);
        work.post(scan);
        launcher.registerCallback(new LauncherApps.Callback() {
            @Override
            public void onPackageRemoved(String name, UserHandle user) {
                forget(name, user);
                heard(user, name);
            }

            @Override
            public void onPackageAdded(String name, UserHandle user) { heard(user, name); }

            @Override
            public void onPackageChanged(String name, UserHandle user) { heard(user, name); }

            @Override
            public void onPackagesAvailable(String[] names, UserHandle user, boolean replacing) { heard(user, names); }

            @Override
            public void onPackagesUnavailable(String[] names, UserHandle user, boolean replacing) { heard(user, names); }
        }, ui);
    }

    long serial(UserHandle u) { return users.getSerialNumberForUser(u); }

    /** The home screen is visible. Without it news about apps only wait: Android sends them all day long. */
    private boolean awake;
    private final java.util.Set<android.util.Pair<String, UserHandle>> news = new java.util.HashSet<>();

    void awake(boolean on) {
        awake = on;
        if (on) look();
    }

    private void heard(UserHandle user, String... names) {
        for (String n : names) news.add(new android.util.Pair<>(n, user));
        if (awake) look();
    }

    /** Most news are about services without an icon: they are not worth a check of all apps. */
    private void look() {
        if (news.isEmpty()) return;
        final List<android.util.Pair<String, UserHandle>> now = new ArrayList<>(news);
        news.clear();
        work.post(() -> {
            String pack = Cfg.load(c).pack;
            for (android.util.Pair<String, UserHandle> n : now) {
                if (!n.first.equals(pack) && !ours(n.first, n.second)) continue;
                ui.post(this::rescan);
                return;
            }
        });
    }

    /** Has or had an icon here. On the worker thread. */
    private boolean ours(String name, UserHandle user) {
        String start = users.getSerialNumberForUser(user) + "/" + name + "/";
        for (String key : known.keySet()) if (key.startsWith(start)) return true;
        try {
            return !launcher.getActivityList(name, user).isEmpty();
        } catch (RuntimeException e) {
            // a profile that is closed or gone
            return true;
        }
    }

    void rescan() {
        work.removeCallbacks(scan);
        work.postDelayed(scan, 400);
    }

    private void forget(String name, UserHandle user) {
        Fix.forget(c, users.getSerialNumberForUser(user) + "/" + name + "/");
        String start = users.getSerialNumberForUser(user) + "/" + name + "/";
        boolean any = false;
        for (int i = items.size() - 1; i >= 0; i--) {
            Item x = items.get(i);
            if (!(" " + x.key).contains(" " + start)) continue;
            if (!x.folder || !x.leave(start, true)) items.remove(i);
            any = true;
        }
        if (!any) return;
        changes++;
        save();
    }

    // --- Layout

    static String write(List<Item> all) {
        StringBuilder b = new StringBuilder("LauncherYou 1\n");
        for (Item i : all) b.append(i.write()).append('\n');
        return b.toString();
    }

    static List<Item> read(String text) {
        List<Item> out = new ArrayList<>();
        for (String line : text.split("\n")) {
            Item i = Item.read(line);
            if (i != null && out.size() < 600) out.add(i);
        }
        return out;
    }

    /** Another layout, from a preset. */
    void replace(List<Item> now) {
        items.clear();
        items.addAll(now);
        changes++;
        save();
    }

    void save() {
        final String text = write(items);
        work.post(() -> {
            FileOutputStream out = null;
            try {
                out = layout.startWrite();
                out.write(text.getBytes("UTF-8"));
                layout.finishWrite(out);
            } catch (java.io.IOException e) {
                Log.e("LauncherYou", "layout", e);
                if (out != null) layout.failWrite(out);
            }
        });
    }

    /** After the grid has changed. Whatever has no room stays in the file for a larger grid. */
    void reflow(Grid g) {
        if (items.isEmpty()) return;
        String before = write(items);
        List<Item> now = g.reflow(items);
        if (now.size() < items.size()) return;
        items.clear();
        items.addAll(now);
        if (!write(items).equals(before)) save();
    }

    /** The first start: the phone's own default apps. */
    private void seed() {
        android.content.SharedPreferences once = c.getSharedPreferences("state", Context.MODE_PRIVATE);
        if (once.getBoolean("filled", false) || apps.isEmpty()) return;
        once.edit().putBoolean("filled", true).apply();
        if (!items.isEmpty()) return;
        Grid g = Cfg.load(c).grid();
        int n = 0;
        Intent[] dock = {new Intent(Intent.ACTION_DIAL), new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
                new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), category(Intent.CATEGORY_APP_CONTACTS)};
        for (Intent i : dock) {
            App a = find(i);
            if (a == null || n >= g.dock) continue;
            Item item = Item.app(a.key, a.label);
            item.at(Item.DOCK, 2 * n++, 0);
            items.add(item);
        }
        n = 0;
        Intent[] page = {category(Intent.CATEGORY_APP_GALLERY), category(Intent.CATEGORY_APP_CALENDAR), category(Intent.CATEGORY_APP_MUSIC),
                category(Intent.CATEGORY_APP_MAPS), category(Intent.CATEGORY_APP_EMAIL), category(Intent.CATEGORY_APP_MARKET), new Intent(Settings.ACTION_SETTINGS)};
        for (Intent i : page) {
            App a = find(i);
            if (a == null) continue;
            Item item = Item.app(a.key, a.label);
            item.at(0, 2 * (n % g.cols), 2 * (g.rows - 2 + n / g.cols));
            n++;
            if (item.y >= 0 && item.y < 2 * g.rows) items.add(item);
        }
        save();
    }

    /** The menu starts with folders for games and chats, if there is something to put in. Only once: a deleted one does not come back. */
    private void sort() {
        if (apps.isEmpty() || c.getSharedPreferences("state", Context.MODE_PRIVATE).contains("shelves")) return;
        for (int kind : new int[]{Groups.GAMES, Groups.TALK}) {
            Shelf s = new Shelf(kind, "");
            if (on(s).size() > 1) shelves.add(s);
        }
        saveShelves();
    }

    /** @return false at the end of the row */
    boolean shift(Shelf s, int by) {
        int at = shelves.indexOf(s), to = at + by;
        if (at < 0 || to < 0 || to >= shelves.size()) return false;
        Collections.swap(shelves, at, to);
        return true;
    }

    void saveShelves() { c.getSharedPreferences("state", Context.MODE_PRIVATE).edit().putString("shelves", Shelf.write(shelves)).apply(); }

    /** Apps of a menu folder, by name. */
    List<App> on(Shelf s) {
        List<App> out = new ArrayList<>();
        for (App a : apps) if (!a.hidden && s.has(a.key, a.group)) out.add(a);
        return out;
    }

    private static Intent category(String s) { return new Intent(Intent.ACTION_MAIN).addCategory(s); }

    /** The default app for an intent, once on the screen. */
    private App find(Intent i) {
        ResolveInfo r = c.getPackageManager().resolveActivity(i, 0);
        if (r == null || r.activityInfo == null) return null;
        App found = null;
        for (App a : apps) {
            if (!a.name.getPackageName().equals(r.activityInfo.packageName) || !a.user.equals(Process.myUserHandle())) continue;
            if (found == null || a.name.getClassName().equals(r.activityInfo.name)) found = a;
        }
        if (found != null) for (Item x : items) if (x.key.equals(found.key)) return null;
        return found;
    }

    // --- Apps, on the worker thread

    private File index() { return new File(c.getFilesDir(), "apps.txt"); }

    private File pictures() { return new File(new File(c.getCacheDir(), "icons"), spec); }

    private static String file(String key, boolean menu) { return Integer.toHexString(key.hashCode()) + "-" + key.length() + (menu ? "m" : "") + ".png"; }

    /** The list from the last run: shown at once, checked right after. */
    private void cached() {
        prepare();
        try {
            byte[] all = new AtomicFile(index()).readFully();
            HashMap<String, App> map = new HashMap<>();
            for (String line : new String(all, "UTF-8").split("\n")) {
                String[] f = line.split("\t", -1);
                if (f.length < 3) continue;
                int a = f[0].indexOf('/'), b = f[0].indexOf('/', a + 1);
                UserHandle user = b < 0 ? null : users.getUserForSerialNumber(Long.parseLong(f[0].substring(0, a)));
                if (user == null) continue;
                App app = new App(f[0], new ComponentName(f[0].substring(a + 1, b), f[0].substring(b + 1)), user, f[2], Fix.load(c, f[0]));
                app.icon = BitmapFactory.decodeFile(new File(pictures(), file(f[0], false)).getPath());
                File other = new File(pictures(), file(f[0], true));
                app.menu = other.exists() ? BitmapFactory.decodeFile(other.getPath()) : app.icon;
                if (app.menu == null) app.icon = null;
                if (f.length > 3 && f[3].matches("[0-9]")) app.group = Integer.parseInt(f[3]);
                map.put(app.key, app);
                if (app.icon != null) stamps.put(app.key, Long.parseLong(f[1]));
            }
            known = map;
            publish(false);
        } catch (java.io.IOException | RuntimeException e) {
            Log.i("LauncherYou", "no saved list of apps: " + e.getMessage());
        }
    }

    /** Size, shape or colors have changed: the pictures are drawn again. */
    private void prepare() {
        Cfg cfg = Cfg.load(c);
        // the first number grows when icons are drawn in a new way: old pictures are thrown away then
        String now = "15-" + (cfg.grad == 0 ? "" : "g" + cfg.grad + "." + cfg.gradHue + "-") + (cfg.detail ? "f" : "") + (cfg.signs ? "s" : "") + (cfg.shape == Art.NONE && Look.lightWall(c) ? "w" : "") + cfg.iconPx(c) + "-" + Art.key(cfg.shape) + "-" + (Look.dark(c) ? "d" : "l") + (cfg.look == 0 ? "" : cfg.look == 1 ? "t" : "a") + (cfg.lookMenu == 0 ? "" : cfg.lookMenu == 1 ? "m" : "n") + (cfg.pack.isEmpty() ? "" : "-" + cfg.pack + "-" + Long.toHexString(age(cfg.pack)))
                + (cfg.look + cfg.lookMenu + cfg.grad > 0 || !Fix.prefs(c).getAll().isEmpty() ? "-" + Integer.toHexString(Look.icons(c, cfg).primary) : "");
        if (now.equals(spec)) return;
        spec = now;
        stamps.clear();
        File[] old = new File(c.getCacheDir(), "icons").listFiles();
        if (old != null) for (File dir : old) {
            if (dir.getName().equals(spec)) continue;
            File[] files = dir.listFiles();
            if (files != null) for (File f : files) f.delete();
            dir.delete();
        }
        pictures().mkdirs();
    }

    private void scan() {
        long from = android.os.SystemClock.elapsedRealtime();
        prepare();
        Cfg cfg = Cfg.load(c);
        int size = cfg.iconPx(c);
        Pal pal = Look.icons(c, cfg);
        HashMap<String, App> map = new HashMap<>();
        StringBuilder text = new StringBuilder();
        boolean fresh = !scanned;
        dress(cfg);
        for (UserHandle user : launcher.getProfiles()) {
            long serial = users.getSerialNumberForUser(user);
            for (LauncherActivityInfo info : launcher.getActivityList(null, user)) {
                try {
                    String key = App.key(serial, info.getComponentName());
                    long stamp = info.getApplicationInfo().sourceDir == null ? 0 : new File(info.getApplicationInfo().sourceDir).lastModified();
                    Fix fix = Fix.load(c, key);
                    stamp = (stamp * 31 + fix.look()) * 31 + fix.picture;
                    App old = known.get(key);
                    Long had = stamps.get(key);
                    App app;
                    if (old != null && old.icon != null && had != null && had == stamp) {
                        app = old;
                        if (old.hidden != fix.hidden || !old.label.equals(fix.name.isEmpty() ? old.own : fix.name)) {
                            fresh = true;
                            app = new App(key, old.name, user, old.own, fix);
                            app.icon = old.icon;
                            app.menu = old.menu;
                        }
                    } else {
                        fresh = true;
                        app = new App(key, info.getComponentName(), user, String.valueOf(info.getLabel()), fix);
                        Drawable d = fix.picture != 0 ? Fix.picture(c, key) : null;
                        if (d == null) d = load(info);
                        int home = fix.kind == Fix.SAME ? cfg.look : fix.kind, menu = fix.kind == Fix.SAME ? cfg.lookMenu : fix.kind;
                        if (cfg.shape == Art.NONE) {
                            home = readable(home, false, pal);
                            menu = readable(menu, true, pal);
                        }
                        app.icon = badge(face(app.name, d, size, cfg, home, fix, pal), user);
                        app.menu = home == menu ? app.icon : badge(face(app.name, d, size, cfg, menu, fix, pal), user);
                        keep(key, app.icon, false);
                        if (home != menu) keep(key, app.menu, true);
                        else new File(pictures(), file(key, true)).delete();
                        stamps.put(key, stamp);
                    }
                    app.group = Groups.of(info.getApplicationInfo().category, info.getComponentName().getPackageName());
                    map.put(key, app);
                    text.append(key).append('\t').append(stamp).append('\t').append(app.own.replaceAll("[\\t\\r\\n]", " ")).append('\t').append(app.group).append('\n');
                } catch (RuntimeException e) {
                    // one broken app must not leave the phone without a home screen
                    Log.e("LauncherYou", "app " + info.getComponentName(), e);
                }
            }
        }
        fresh |= map.size() != known.size();
        known = map;
        Log.i("LauncherYou", "apps: " + map.size() + ", ms: " + (android.os.SystemClock.elapsedRealtime() - from) + (fresh ? "" : ", nothing new"));
        // Android reports every small change of every app: the screen is touched only when something is different
        if (!fresh) return;
        scanned = true;
        publish(true);
        AtomicFile f = new AtomicFile(index());
        FileOutputStream out = null;
        try {
            out = f.startWrite();
            out.write(text.toString().getBytes("UTF-8"));
            f.finishWrite(out);
        } catch (java.io.IOException e) {
            if (out != null) f.failWrite(out);
        }
    }

    /** The chosen pack, read once. */
    private volatile Pack pack;

    private long age(String name) {
        try {
            return c.getPackageManager().getPackageInfo(name, 0).lastUpdateTime;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    /** Reads the pack when it is needed. Slow: not on the main thread. */
    synchronized void dress(Cfg cfg) {
        if (cfg.pack.isEmpty()) {
            pack = null;
            return;
        }
        java.util.Set<String> wanted = new java.util.HashSet<>();
        for (UserHandle user : launcher.getProfiles()) for (LauncherActivityInfo i : launcher.getActivityList(null, user)) wanted.add(i.getComponentName().getPackageName() + "/" + i.getComponentName().getClassName());
        String now = cfg.pack + age(cfg.pack) + wanted.hashCode();
        if (now.equals(dressed)) return;
        dressed = now;
        pack = Pack.load(c, cfg.pack, wanted);
    }

    private String dressed = "";

    /** Without a plate a sign in the theme colors stands on the wallpaper or on the menu: it is light on dark and dark on light. */
    private int readable(int kind, boolean menu, Pal pal) {
        if (kind == Fix.OWN || menu) return kind == Fix.OWN ? kind : Fix.THEMED;
        return Tone.lch(pal.primary)[0] > 55 == !Look.lightWall(c) ? Fix.THEMED : Fix.ACCENT;
    }

    /** One icon as the settings want it. */
    Bitmap face(ComponentName name, Drawable d, int size, Cfg cfg, int kind, Fix fix, Pal pal) {
        Pack p = pack;
        if (p != null && p.name.equals(cfg.pack) && fix.picture == 0 && fix.kind == Fix.SAME && kind == Fix.OWN) {
            Bitmap b = p.draw(name.getPackageName() + "/" + name.getClassName(), d, size, cfg.shape, fix, pal);
            if (b != null) return b;
        }
        if (cfg.detail) fix = fix.detailed();
        return Picture.draw(d, kind == Fix.OWN || fix.detail || fix.picture != 0 ? null : Picture.sign(c, name, d, cfg.signs), size, cfg.shape, kind, fix, pal);
    }

    /** Puts these apps into one folder on the first free place. @return false when there is none */
    boolean collect(List<App> list, String name) {
        Item f = null;
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (App a : list) {
            keys.add(a.key);
            if (f == null) f = Item.app(a.key, a.label);
            else f.join(Item.app(a.key, a.label));
        }
        if (f == null || !f.folder) return false;
        f.label = name;
        List<Item> before = new ArrayList<>(items);
        for (int i = items.size() - 1; i >= 0; i--) {
            Item x = items.get(i);
            if (!x.widget && !x.folder && x.page != Item.DOCK && keys.contains(x.key)) items.remove(i);
        }
        if (!Cfg.load(c).grid().place(items, f, 0)) {
            items.clear();
            items.addAll(before);
            return false;
        }
        Grid.closeGaps(items);
        changes++;
        save();
        return true;
    }

    private void keep(String key, Bitmap b, boolean menu) {
        try (FileOutputStream out = new FileOutputStream(new File(pictures(), file(key, menu)))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (java.io.IOException e) {
            Log.i("LauncherYou", "icon file", e);
        }
    }

    private void publish(boolean all) {
        final List<App> list = new ArrayList<>(known.values());
        final Map<String, App> map = known;
        Collator order = Collator.getInstance();
        order.setStrength(Collator.SECONDARY);
        Collections.sort(list, (a, b) -> {
            int n = order.compare(a.label, b.label);
            return n != 0 ? n : a.key.compareTo(b.key);
        });
        ui.post(() -> {
            apps = list;
            byKey = map;
            complete |= all;
            // pictures go to the graphics memory now, not in the first frame of the drawer
            for (App a : list) if (a.menu != null) a.menu.prepareToDraw();
            if (all) seed();
            if (all) sort();
            if (listener != null) listener.onApps(all);
        });
    }

    private Drawable load(LauncherActivityInfo info) {
        Drawable d = null;
        try {
            d = info.getIcon(0);
        } catch (RuntimeException | OutOfMemoryError e) {
            Log.i("LauncherYou", "icon " + info.getComponentName(), e);
        }
        return d == null ? c.getPackageManager().getDefaultActivityIcon() : d;
    }

    /** The icon as the app gives it, for the editor. */
    Drawable raw(App app) {
        for (LauncherActivityInfo i : launcher.getActivityList(app.name.getPackageName(), app.user)) {
            if (i.getComponentName().equals(app.name)) return load(i);
        }
        return c.getPackageManager().getDefaultActivityIcon();
    }

    private Bitmap badge(Bitmap b, UserHandle user) {
        if (user.equals(Process.myUserHandle())) return b;
        Drawable badged = c.getPackageManager().getUserBadgedIcon(new BitmapDrawable(c.getResources(), b), user);
        Bitmap two = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
        badged.setBounds(0, 0, b.getWidth(), b.getHeight());
        badged.draw(new Canvas(two));
        return two;
    }

    // --- What is opened often. Counted on the phone and never leaves it

    void used(App app) {
        android.content.SharedPreferences p = c.getSharedPreferences("often", Context.MODE_PRIVATE);
        android.content.SharedPreferences.Editor e = p.edit();
        // old habits fade
        for (Map.Entry<String, ?> x : p.getAll().entrySet()) {
            float v = x.getValue() instanceof Float ? (Float) x.getValue() * .97f : 0;
            if (v < .05f) e.remove(x.getKey());
            else e.putFloat(x.getKey(), v);
        }
        Object now = p.getAll().get(app.key);
        e.putFloat(app.key, (now instanceof Float ? (Float) now * .97f : 0) + 1).apply();
    }

    List<App> often(int count) {
        final Map<String, ?> all = c.getSharedPreferences("often", Context.MODE_PRIVATE).getAll();
        List<App> out = new ArrayList<>();
        for (App a : apps) if (!a.hidden && all.get(a.key) instanceof Float) out.add(a);
        Collections.sort(out, (a, b) -> Float.compare((Float) all.get(b.key), (Float) all.get(a.key)));
        return out.size() > count ? out.subList(0, count) : out;
    }
}

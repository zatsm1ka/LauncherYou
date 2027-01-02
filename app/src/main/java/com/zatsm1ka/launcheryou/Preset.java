package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A saved look: all settings and, for the user's own ones, the whole layout with a picture. */
final class Preset {
    private static final String HEAD = "LauncherYou preset 1";
    static final int LIMIT = 256 * 1024;
    /** A theme for others: only the look, nothing about the apps of its author. */
    static final String THEME = "LauncherYou theme 1";
    private static final String LOOK = "shape|shapes|look|lookMenu|hue|grad|gradHue|icon|text|font|textHue|labels|card|back|veil|spin|detail|signs|open|chargeLine|chargeColor|chargeWide";

    final String name, about, settings;
    /** null for a ready one: it keeps the layout of the user. */
    final String layout;
    /** Folders of the menu and changes of single icons; null in files before 1.0. */
    String shelves, fixes;
    final File file;
    /** For a theme {@link #about} is its author. */
    private boolean theme;

    private Preset(String name, String about, String settings, String layout, File file) {
        this.name = name;
        this.about = about;
        this.settings = settings;
        this.layout = layout;
        this.file = file;
    }

    static List<Preset> ready() {
        List<Preset> l = new ArrayList<>();
        l.add(new Preset("Material You", Str.s(R.string.p_you), "shape=2\nthemed=true\nthemedMenu=true\ncols=4\nrows=6\ndock=5\nicon=106\n", null, null));
        l.add(new Preset(Str.s(R.string.p_clean), Str.s(R.string.p_clean2), "shape=0\nlabels=false\ncard=false\ncols=4\nrows=6\ndock=4\nicon=108\nback=2\n", null, null));
        l.add(new Preset(Str.s(R.string.p_min), Str.s(R.string.p_min2), "shape=1\nthemed=true\nlabels=false\ncols=3\nrows=5\ndock=3\nicon=122\nside=24\noften=false\ncard=false\n", null, null));
        l.add(new Preset(Str.s(R.string.p_all), Str.s(R.string.p_all2), "shape=1\ncols=5\nrows=8\ndock=6\nicon=88\ntext=11\ndrawerCols=5\nletters=true\nside=8\n", null, null));
        return l;
    }

    private static File dir(Context c) { return new File(c.getFilesDir(), "presets"); }

    static List<Preset> own(Context c) {
        List<Preset> out = new ArrayList<>();
        File[] all = dir(c).listFiles((d, n) -> n.endsWith(".txt"));
        if (all == null) return out;
        Arrays.sort(all, (a, b) -> b.getName().compareTo(a.getName()));
        for (File f : all) {
            try (InputStream in = new FileInputStream(f)) {
                Preset p = parse(text(in), f);
                if (p != null) out.add(p);
            } catch (IOException e) {
                Log.i("LauncherYou", "preset", e);
            }
        }
        return out;
    }

    static String text(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) {
            out.write(b, 0, n);
            if (out.size() > LIMIT) throw new IOException("too large");
        }
        return new String(out.toByteArray(), "UTF-8");
    }

    /** @return null for a file of something else */
    static Preset parse(String s, File f) {
        s = s.replace("\r", "");
        if (s.contains(THEME + "\n")) return theme(s.substring(s.indexOf(THEME + "\n")), f);
        String[] p = s.split("\n---\n", -1);
        if (p.length != 3 && p.length != 5 || !p[0].startsWith(HEAD + "\n")) return null;
        String name = p[0].substring(HEAD.length() + 1).replace("\n", " ").trim();
        Preset out = new Preset(name.length() > 40 ? name.substring(0, 40) : name, Str.s(R.string.p_own), p[1], p[2], f);
        if (p.length == 5) {
            out.shelves = p[3];
            out.fixes = p[4];
        }
        return out;
    }

    // --- Themes

    private static String word(String s, int most) {
        s = s.replaceAll("[\\p{Cntrl}<>`]", " ").trim();
        return s.length() > most ? s.substring(0, most) : s;
    }

    static Preset theme(String name, String author, String look, File f) {
        StringBuilder b = new StringBuilder();
        for (String l : look.split("\n")) if (l.matches("(" + LOOK + ")=(true|false|-?[0-9]{1,4})|shapes=[0-9._]{1,200}")) b.append(l).append('\n');
        Preset p = new Preset(word(name, 40), word(author, 30), b.toString(), null, f);
        p.theme = true;
        return p.settings.isEmpty() ? null : p;
    }

    /** The text may come from a chat: words around it are left out. */
    private static Preset theme(String s, File f) {
        String[] l = s.split("\n", 5);
        return l.length < 5 || !l[3].trim().equals("---") ? null : theme(l[1], l[2], l[4], f);
    }

    /** The look of this launcher as it is now. */
    static Preset mine(Context c, String name, String author) {
        Cfg now = Cfg.load(c);
        StringBuilder b = new StringBuilder("look=" + now.look + "\nlookMenu=" + now.lookMenu + "\n");
        for (String l : Cfg.write(c).split("\n")) if (!l.matches("(look|lookMenu|shape|shapes)=.*")) b.append(l).append('\n');
        // of the own shapes only the one that is used goes along
        b.append("shape=").append(Math.min(now.shape, Art.SHAPES)).append('\n');
        if (now.shape >= Art.SHAPES) b.append("shapes=").append(Art.write(java.util.Collections.singletonList(Art.own(now.shapes)[now.shape - Art.SHAPES]))).append('\n');
        return theme(name, author, b.toString(), null);
    }

    private String get(String key) {
        for (String l : settings.split("\n")) if (l.startsWith(key + "=")) return l.substring(key.length() + 1);
        return "";
    }

    /** Only the look changes: the layout, the gestures and everything else stay. */
    private void wear(Context c) {
        StringBuilder all = new StringBuilder();
        List<int[]> shapes = new ArrayList<>(Arrays.asList(Art.read(Cfg.load(c).shapes)));
        for (String l : Cfg.write(c).split("\n")) if (!l.matches("(" + LOOK + "|themed|themedMenu|pack|look0|lookMenu0)=.*")) all.append(l).append('\n');
        for (String l : settings.split("\n")) if (!l.matches("(shape|shapes)=.*")) all.append(l).append('\n');
        int shape = num("shape", 0);
        int[][] given = Art.read(get("shapes"));
        if (shape >= Art.SHAPES && given.length > 0) {
            int at = -1;
            for (int i = 0; i < shapes.size(); i++) if (Arrays.equals(shapes.get(i), given[0])) at = i;
            if (at < 0) {
                if (shapes.size() == Art.OWN) shapes.remove(Art.OWN - 1);
                shapes.add(given[0]);
                at = shapes.size() - 1;
            }
            shape = Art.SHAPES + at;
        } else shape = Math.min(shape, Art.SHAPES - 1);
        all.append("shape=").append(shape).append('\n');
        if (!shapes.isEmpty()) all.append("shapes=").append(Art.write(shapes)).append('\n');
        Cfg.read(c, all.toString());
    }

    String write() { return theme ? THEME + "\n" + name + "\n" + about + "\n---\n" + settings : HEAD + "\n" + name + "\n---\n" + settings + "\n---\n" + (layout == null ? "" : layout) + (shelves == null ? "" : "\n---\n" + shelves + "\n---\n" + fixes); }

    static Preset now(Context c, String name) {
        Preset p = new Preset(name.replace("\n", " ").trim(), "", Cfg.write(c), Store.write(Store.get(c).items), null);
        p.shelves = Shelf.write(Store.get(c).shelves);
        StringBuilder b = new StringBuilder();
        for (java.util.Map.Entry<String, ?> e : Fix.prefs(c).getAll().entrySet()) b.append(e.getKey()).append('=').append(String.valueOf(e.getValue()).replaceAll("[\\r\\n]", " ")).append('\n');
        p.fixes = b.toString();
        return p;
    }

    void keep(Context c, Bitmap picture) throws IOException { keep(c, picture, System.currentTimeMillis() + ".txt"); }

    File keep(Context c, Bitmap picture, String as) throws IOException {
        dir(c).mkdirs();
        File f = new File(dir(c), as);
        for (long n = System.currentTimeMillis(); f.exists(); n++) f = new File(dir(c), n + ".txt");
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(write().getBytes("UTF-8"));
        }
        if (picture == null) return f;
        try (FileOutputStream out = new FileOutputStream(picture(f))) {
            picture.compress(Bitmap.CompressFormat.JPEG, 88, out);
        }
        return f;
    }

    static File picture(File f) { return new File(f.getPath().replace(".txt", ".jpg")); }

    void delete() {
        if (file == null) return;
        file.delete();
        picture(file).delete();
    }

    void apply(Context c) {
        if (theme) {
            wear(c);
            return;
        }
        StringBuilder all = new StringBuilder();
        if (layout == null && Cfg.wide(c)) {
            for (String l : settings.split("\n")) {
                int eq = l.indexOf('=');
                if (eq > 0 && l.substring(eq + 1).trim().matches("[0-9]+")) {
                    String k = l.substring(0, eq);
                    int v = Integer.parseInt(l.substring(eq + 1).trim());
                    if (k.equals("cols") || k.equals("dock") || k.equals("drawerCols")) v = Math.min(Cfg.MOST, v + 2);
                    else if (k.equals("rows")) v = Math.min(6, v);
                    else if (k.equals("side")) v = Math.max(24, v);
                    all.append(k).append('=').append(v).append('\n');
                } else if (!l.isEmpty()) all.append(l).append('\n');
            }
        } else {
            all.append(settings).append('\n');
        }
        // a ready look changes the look only: how the phone moves and reacts stays
        if (layout == null) for (String l : Cfg.write(c).split("\n")) if (l.matches("(turbo|motion|open|openPace|closePace|dockUp|spin|fastest|detail|signs|charge[A-Za-z]*|edge[A-Za-z]*|half|shade|lock|hue|saver|dots|tap2|down|iconUp|folderUp|tap2App|downApp|shelves|shelfOnly|fixed|shapes|font|textHue|quick[A-Za-z]*|island[A-Za-z]*|relay|nobar)=.*")) all.append(l).append('\n');
        Cfg.read(c, all.toString());
        if (shelves != null) {
            Store s = Store.get(c);
            s.shelves.clear();
            s.shelves.addAll(Shelf.read(shelves));
            s.saveShelves();
            // what is hidden now stays hidden, whatever the file says
            List<String> hidden = new ArrayList<>();
            for (String key : Fix.prefs(c).getAll().keySet()) if (Fix.load(c, key).hidden) hidden.add(key);
            android.content.SharedPreferences.Editor e = Fix.prefs(c).edit().clear();
            for (String l : fixes.split("\n")) {
                int n = l.indexOf('=');
                if (n > 0 && l.length() < 500) e.putString(l.substring(0, n), l.substring(n + 1));
            }
            e.apply();
            for (String key : hidden) {
                Fix f = Fix.load(c, key);
                f.hidden = true;
                f.save(c, key);
            }
        }
        if (layout != null) Store.get(c).replace(Store.get(c).items.isEmpty() && layout.isEmpty() ? new ArrayList<>() : Store.read(layout));
    }

    /** A widget from a saved layout must not be forgotten by the system. */
    static boolean uses(Context c, int id) {
        for (Preset p : own(c)) if (p.layout != null) for (Item i : Store.read(p.layout)) if (i.widget && i.widgetId == id) return true;
        return false;
    }

    /** The picture: the real one or, for a ready preset, a drawn one. */
    Bitmap show(Pal p, int w, int h) {
        if (file != null) {
            Bitmap b = BitmapFactory.decodeFile(picture(file).getPath());
            if (b != null) return b;
        }
        int look = num("look", settings.contains("themed=true") ? 1 : 0), hue = num("hue", -1), grad = Math.max(0, Math.min(3, num("grad", 0)));
        if (hue >= 0) {
            boolean dark = p.dark;
            p = Pal.of(Tone.of(40, hue == 360 ? 0 : 52, Math.toRadians(hue)), 0, 0, dark);
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        wall(c, w, h, p.primaryC, p.second, p.card2);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        int cols = Math.max(3, Math.min(10, num("cols", 4))), rows = Math.max(4, Math.min(9, num("rows", 6))), dock = Math.max(3, Math.min(10, num("dock", 5))), shape = num("shape", 0);
        int[][] given = Art.read(get("shapes"));
        boolean themed = look > 0, labels = !settings.contains("labels=false");
        float side = w * .07f, uw = (w - 2 * side) / cols, uh = h * .84f / rows, s = Math.min(uw * .66f, uh * .62f) * num("icon", 100) / 100f;
        q.setColor(p.card);
        c.drawRoundRect(side, h * .05f, w - side, h * .05f + uh * 1.35f, uh * .4f, uh * .4f, q);
        q.setColor(p.primary);
        q.setTextAlign(Paint.Align.CENTER);
        q.setTextSize(uh * .62f);
        q.setFakeBoldText(true);
        c.drawText("12:30", w / 2f, h * .05f + uh * .9f, q);
        int[] colors = themed ? new int[]{look == 2 ? p.primary : grad > 0 ? p.primaryC : p.card} : new int[]{0xFF4E7FE0, 0xFFF0B23A, 0xFFE0614E, 0xFF3F9E68, 0xFF8A63D2};
        if (!settings.contains("card=false")) {
            q.setColor(p.card);
            c.drawRoundRect(w * .04f, h * .93f - s * .85f, w * .96f, Math.min(h * .985f, h * .93f + s * .85f), s * .6f, s * .6f, q);
        }
        for (int r = 2; r <= rows; r++) {
            boolean low = r == rows;
            int n = low ? dock : cols;
            float ux = (w - 2 * side) / n;
            if (!low && r < rows - 2) continue;
            for (int i = 0; i < n; i++) {
                float x = side + ux * (i + .5f), y = low ? h * .93f : h * .05f + uh * (r + .4f);
                c.save();
                c.translate(x - s / 2, y - s / 2);
                int color = themed && look == 1 && low && !settings.contains("card=false") ? p.primaryC : colors[(r * 2 + i) % colors.length];
                q.setColor(color);
                if (grad > 0) q.setShader(Picture.flow(grad, s, color, Look.second(color, num("gradHue", -1), 48)));
                // without a plate only the signs are seen
                if (shape != Art.NONE) c.drawPath(shape >= Art.SHAPES && given.length > 0 ? Art.own(given[0], s) : Art.plate(Math.max(0, Math.min(Art.SHAPES - 1, shape)), s), q);
                q.setShader(null);
                c.restore();
                q.setColor(look == 2 ? p.onPrimary : themed || shape == Art.NONE ? p.primary : 0xFFFFFFFF);
                c.drawCircle(x, y, s * .2f, q);
                if (!labels || low) continue;
                q.setColor(Art.fade(p.onSecond, 150));
                c.drawRoundRect(x - s * .36f, y + s * .62f, x + s * .36f, y + s * .74f, s, s, q);
            }
        }
        return b;
    }

    private int num(String key, int def) {
        String s = get(key).trim();
        return s.matches("-?[0-9]{1,6}") ? Integer.parseInt(s) : def;
    }

    static void wall(Canvas c, int w, int h, int a, int b, int d) {
        c.drawColor(a);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path one = new Path();
        one.moveTo(0, h * .5f);
        one.cubicTo(w * .35f, h * .28f, w * .7f, h * .3f, w, h * .27f);
        one.lineTo(w, h);
        one.lineTo(0, h);
        q.setColor(b);
        c.drawPath(one, q);
        one.reset();
        one.moveTo(0, h * .86f);
        one.cubicTo(w * .45f, h * .87f, w * .75f, h * .78f, w, h * .67f);
        one.lineTo(w, h);
        one.lineTo(0, h);
        q.setColor(d);
        c.drawPath(one, q);
    }
}

package com.zatsm1ka.launcheryou;

/** One thing on the home screen. Places and sizes are in half cells, so a widget can take one and a half rows. */
final class Item {
    static final int DOCK = -1;
    /** Name of a new folder, in the language of the phone. */
    static String FOLDER = "Folder";

    boolean widget, folder;
    int page, x, y, w = 2, h = 2;
    /** Apps: profile number / package / activity. Widgets: profile number / provider. Folders: keys of the apps through a space. */
    String key = "";
    String label = "";
    /** For a folder: how many big places are on its side, 2 or 3. 0 for a usual one. */
    int widgetId;

    static Item app(String key, String label) {
        Item i = new Item();
        i.key = key;
        i.label = label;
        return i;
    }

    static Item widget(String key, String label, int id, int w, int h) {
        Item i = app(key, label);
        i.widget = true;
        i.widgetId = id;
        i.w = w;
        i.h = h;
        return i;
    }

    /** A folder that takes four cells and shows its apps at full size. */
    int big() { return folder && w > 2 && h > 2 ? Math.max(2, Math.min(3, widgetId)) : 0; }

    void small() {
        w = h = 2;
        widgetId = 0;
    }

    /** This app stands before the others: the first ones are shown big. */
    void first(String one) {
        StringBuilder b = new StringBuilder(one);
        for (String k : keys()) if (!k.equals(one)) b.append(' ').append(k);
        key = b.toString();
    }

    /** Keys of the apps in a folder, or the only one. */
    String[] keys() { return key.isEmpty() ? new String[0] : key.split(" "); }

    void join(Item other) {
        folder = true;
        if (label.isEmpty() || !key.contains(" ")) label = FOLDER;
        for (String k : other.keys()) if (!(" " + key + " ").contains(" " + k + " ")) key += " " + k;
    }

    /** A folder with one app becomes this app again. @return false when nothing is left */
    boolean leave(String gone, boolean start) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (String k : keys()) {
            if (start ? k.startsWith(gone) : k.equals(gone)) continue;
            b.append(n++ == 0 ? "" : " ").append(k);
        }
        key = b.toString();
        if (n < 2) {
            folder = false;
            label = "";
            small();
        }
        return n > 0;
    }

    void at(int page, int x, int y) {
        this.page = page;
        this.x = x;
        this.y = y;
    }

    String packageName() {
        int a = key.indexOf('/'), b = key.indexOf('/', a + 1);
        return a < 0 || b < 0 ? "" : key.substring(a + 1, b);
    }

    String write() {
        return (widget ? "w" : folder ? "f" : "a") + '\t' + page + '\t' + x + '\t' + y + '\t' + w + '\t' + h + '\t' + widgetId + '\t' + key + '\t'
                + label.replaceAll("[\\t\\r\\n]", " ");
    }

    /** @return null for a line that is not an item */
    static Item read(String line) {
        String[] f = line.split("\t", -1);
        if (f.length < 9 || !f[0].matches("[awf]")) return null;
        try {
            Item i = app(f[7], f[8]);
            i.widget = f[0].equals("w");
            i.folder = f[0].equals("f");
            i.at(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]));
            i.w = Integer.parseInt(f[4]);
            i.h = Integer.parseInt(f[5]);
            i.widgetId = Integer.parseInt(f[6]);
            return i.w > 0 && i.h > 0 ? i : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

package com.zatsm1ka.launcheryou;

/** One thing on the home screen. Places and sizes are in half cells, so a widget can take one and a half rows. */
final class Item {
    static final int DOCK = -1;

    boolean widget;
    int page, x, y, w = 2, h = 2;
    /** Apps: profile number / package / activity. Widgets: profile number / provider. */
    String key = "";
    String label = "";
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
        return (widget ? "w" : "a") + '\t' + page + '\t' + x + '\t' + y + '\t' + w + '\t' + h + '\t' + widgetId + '\t' + key + '\t'
                + label.replaceAll("[\\t\\r\\n]", " ");
    }

    /** @return null for a line that is not an item */
    static Item read(String line) {
        String[] f = line.split("\t", -1);
        if (f.length < 9 || !f[0].equals("a") && !f[0].equals("w")) return null;
        try {
            Item i = app(f[7], f[8]);
            i.widget = f[0].equals("w");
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

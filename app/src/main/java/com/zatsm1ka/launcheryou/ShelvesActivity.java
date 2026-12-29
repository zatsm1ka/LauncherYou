package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Folders of the app menu: the list of them, and one of them with its name and apps. */
public final class ShelvesActivity extends Activity {
    static final int LIST = -1, NEW = -2;

    private Store store;
    /** The open folder, null for the list. */
    private Shelf shelf;
    private String before = "";
    private EditText name;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        int n = getIntent().getIntExtra("n", LIST);
        if (n == NEW) {
            shelf = new Shelf(-1, "");
            App a = store.byKey.get(getIntent().getStringExtra("key"));
            if (a != null) shelf.set(a.key, a.group, true);
        } else if (n >= 0 && n < store.shelves.size()) {
            edit(store.shelves.get(n));
        }
        show();
    }

    private void edit(Shelf s) {
        shelf = s;
        before = s.write();
    }

    @Override
    public void onBackPressed() {
        // opened right on a folder: back to the menu
        if (shelf == null || getIntent().getIntExtra("n", LIST) != LIST) {
            super.onBackPressed();
            return;
        }
        keep();
        shelf = null;
        show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        keep();
    }

    /** Saves the open folder when something in it is new. */
    private void keep() {
        if (shelf == null || name == null) return;
        String now = name.getText().toString().trim();
        boolean fresh = !store.shelves.contains(shelf);
        if (fresh && now.isEmpty() && shelf.write().equals(new Shelf(-1, "").write())) return;
        if (now.isEmpty() && shelf.kind < 0) now = Str.s(R.string.folder);
        shelf.name = shelf.kind >= 0 && now.equals(GroupsActivity.name(shelf.kind)) ? "" : now;
        if (fresh) {
            store.shelves.add(shelf);
            if (getIntent().getIntExtra("n", LIST) != LIST) getIntent().putExtra("n", store.shelves.size() - 1);
        } else if (shelf.write().equals(before)) {
            return;
        }
        before = shelf.write();
        saved();
    }

    private void saved() {
        store.saveShelves();
        store.changes++;
    }

    static String title(Shelf s) { return s.name.isEmpty() && s.kind >= 0 ? GroupsActivity.name(s.kind) : s.name; }

    private void show() {
        Ui ui = new Ui(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer);
        name = null;
        if (shelf == null) list(ui, body);
        else one(ui, body);
        setContentView(outer[0]);
        ui.enter(body);
    }

    private void list(Ui ui, LinearLayout body) {
        ui.head(body, Str.s(R.string.shelves));
        Cfg cfg = Cfg.load(this);
        LinearLayout card = ui.card(body);
        ui.toggle(card, Str.s(R.string.shelves_on), Str.s(R.string.shelves_on2), cfg.shelves, n -> Cfg.prefs(this).edit().putBoolean("shelves", n == 1).apply());
        ui.toggle(card, Str.s(R.string.shelf_only), Str.s(R.string.shelf_only2), cfg.shelfOnly, n -> Cfg.prefs(this).edit().putBoolean("shelfOnly", n == 1).apply());

        if (!store.shelves.isEmpty()) {
            card = ui.card(body);
            for (Shelf s : store.shelves) {
                ui.link(card, title(s), names(store.on(s)), () -> {
                    edit(s);
                    show();
                });
            }
        }
        body.addView(ui.button(Str.s(R.string.new_shelf), true, v -> {
            edit(new Shelf(-1, ""));
            show();
        }), Ui.gap(ui.px(16)));

        // kinds that are on the phone but have no folder yet
        card = null;
        for (int g = 0; g < Groups.COUNT; g++) {
            Shelf s = new Shelf(g, "");
            boolean busy = false;
            for (Shelf x : store.shelves) busy |= x.kind == g;
            List<App> apps = store.on(s);
            if (busy || apps.size() < 2) continue;
            if (card == null) {
                card = ui.card(body);
                ui.section(card, Str.s(R.string.shelf_offer));
                ui.hint(card, Str.s(R.string.shelf_offer2));
            }
            ui.link(card, "+ " + title(s), names(apps), () -> {
                store.shelves.add(s);
                saved();
                show();
            });
        }
    }

    private static String names(List<App> apps) {
        if (apps.isEmpty()) return Str.s(R.string.shelf_none);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(4, apps.size()); i++) b.append(i == 0 ? "" : ", ").append(apps.get(i).label);
        if (apps.size() > 4) b.append(" +").append(apps.size() - 4);
        return b.toString();
    }

    private void one(Ui ui, LinearLayout body) {
        final Shelf s = shelf;
        boolean fresh = !store.shelves.contains(s);
        ui.head(body, fresh ? Str.s(R.string.new_shelf) : title(s));
        LinearLayout card = ui.card(body);
        ui.section(card, Str.s(R.string.title));
        name = ui.field(Str.s(R.string.folder_name), title(s), 1);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        card.addView(name);
        if (s.kind >= 0) ui.hint(card, Str.s(R.string.shelf_self));

        card = ui.card(body);
        ui.section(card, Str.s(R.string.shelf_apps));
        List<App> all = new ArrayList<>(), rest = new ArrayList<>();
        for (App a : store.apps) if (!a.hidden) (s.has(a.key, a.group) ? all : rest).add(a);
        all.addAll(rest);
        for (App a : all) {
            final boolean[] on = {s.has(a.key, a.group)};
            LinearLayout r = ui.row();
            r.setMinimumHeight(ui.px(56));
            ImageView v = new ImageView(this);
            v.setImageBitmap(a.icon);
            r.addView(v, new LinearLayout.LayoutParams(ui.px(40), ui.px(40)));
            TextView t = ui.text(a.label, 16.5f, ui.p.text, false);
            t.setPadding(ui.px(14), 0, ui.px(8), 0);
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            Ui.Knob k = ui.new Knob(on[0], ui.p.primary, ui.p.onPrimary, ui.p.dark ? ui.p.card2 : Tone.of(82, 9, Tone.lch(ui.p.primary)[2]));
            r.addView(k, new LinearLayout.LayoutParams(ui.px(56), ui.px(34)));
            r.setContentDescription(a.label + (on[0] ? Str.s(R.string._on) : Str.s(R.string._off)));
            r.setOnClickListener(x -> {
                on[0] = k.flip();
                s.set(a.key, a.group, on[0]);
                r.setContentDescription(a.label + (on[0] ? Str.s(R.string._on) : Str.s(R.string._off)));
            });
            card.addView(r);
        }

        if (fresh) return;
        int at = store.shelves.indexOf(s);
        if (store.shelves.size() > 1) {
            LinearLayout r = ui.row();
            for (int by = -1; by < 2; by += 2) {
                final int way = by;
                boolean can = at + by >= 0 && at + by < store.shelves.size();
                TextView t = ui.button((by < 0 ? "\u2190 " : "") + Str.s(by < 0 ? R.string.shelf_left : R.string.shelf_right) + (by > 0 ? " \u2192" : ""), false, v -> {
                    if (!store.shift(s, way)) return;
                    int n = getIntent().getIntExtra("n", LIST);
                    if (n != LIST) getIntent().putExtra("n", store.shelves.indexOf(s));
                    saved();
                    keep();
                    v.post(this::show);
                });
                t.setEnabled(can);
                t.setAlpha(can ? 1 : .4f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                if (by > 0) lp.leftMargin = ui.px(10);
                r.addView(t, lp);
            }
            body.addView(r, Ui.gap(ui.px(16)));
        }
        body.addView(ui.button(Str.s(R.string.shelf_delete), false, v -> {
            store.shelves.remove(s);
            saved();
            shelf = null;
            if (getIntent().getIntExtra("n", LIST) != LIST) finish();
            else v.post(this::show);
        }), Ui.gap(ui.px(16)));
        ui.hint(body, Str.s(R.string.shelf_delete2)).setTextColor(ui.onPage());
    }
}

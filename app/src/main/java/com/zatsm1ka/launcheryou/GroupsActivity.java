package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Offers to put apps of one kind into folders. Nothing moves until the button is pressed. */
public final class GroupsActivity extends Activity {
    private boolean first = true;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        show();
    }

    private static String name(int g) {
        switch (g) {
            case Groups.GAMES: return Str.s(R.string.games);
            case Groups.TALK: return Str.s(R.string.talk);
            case Groups.MONEY: return Str.s(R.string.money);
            case Groups.SHOPS: return Str.s(R.string.shops);
            case Groups.MEDIA: return Str.s(R.string.media);
            case Groups.PHOTO: return Str.s(R.string.photo);
            case Groups.WAYS: return Str.s(R.string.ways);
            case Groups.NEWS: return Str.s(R.string.news);
            default: return Str.s(R.string.work);
        }
    }

    private void show() {
        Ui ui = new Ui(this);
        Store store = Store.get(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer);
        ui.head(body, Str.s(R.string.smart));
        ui.hint(body, Str.s(R.string.smart_about)).setTextColor(ui.onPage());

        // what lies in a folder already stays there
        Set<String> busy = new HashSet<>();
        for (Item i : store.items) if (i.folder) busy.addAll(java.util.Arrays.asList(i.keys()));
        List<List<App>> groups = new ArrayList<>();
        for (int i = 0; i < Groups.COUNT; i++) groups.add(new ArrayList<>());
        LauncherApps all = (LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE);
        for (LauncherActivityInfo i : all.getActivityList(null, android.os.Process.myUserHandle())) {
            App a = store.byKey.get(App.key(store.serial(i.getUser()), i.getComponentName()));
            if (a == null || a.hidden || busy.contains(a.key)) continue;
            int g = Groups.of(i.getApplicationInfo().category, i.getComponentName().getPackageName());
            if (g >= 0) groups.get(g).add(a);
        }
        int n = 0;
        for (int g = 0; g < Groups.COUNT; g++) {
            final List<App> apps = groups.get(g);
            if (apps.size() < 2) continue;
            n++;
            final String name = name(g);
            LinearLayout c = ui.card(body), row = ui.row();
            ui.section(c, name);
            for (int i = 0; i < Math.min(5, apps.size()); i++) {
                ImageView v = new ImageView(this);
                v.setImageBitmap(apps.get(i).icon);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(44), ui.px(44));
                lp.rightMargin = ui.px(8);
                row.addView(v, lp);
            }
            if (apps.size() > 5) row.addView(ui.text("+" + (apps.size() - 5), 17, ui.p.text2, true));
            c.addView(row);
            StringBuilder names = new StringBuilder();
            for (App a : apps) names.append(names.length() == 0 ? "" : ", ").append(a.label);
            ui.hint(c, names.toString());
            TextView go = ui.button(Str.s(R.string.make_folder), true, null);
            go.setOnClickListener(v -> {
                boolean ok = store.collect(apps, name);
                android.widget.Toast.makeText(this, ok ? Str.s(R.string.made_folder) : Str.s(R.string.no_room), android.widget.Toast.LENGTH_LONG).show();
                if (ok) v.post(this::show);
            });
            c.addView(go, Ui.gap(ui.px(12)));
        }
        if (n == 0) {
            TextView t = ui.text(Str.s(R.string.no_groups), 16, ui.onPage(), false);
            t.setGravity(Gravity.CENTER_HORIZONTAL);
            t.setPadding(ui.px(16), ui.px(40), ui.px(16), 0);
            body.addView(t);
        }
        setContentView(outer[0]);
        if (first) ui.enter(body);
        first = false;
    }
}

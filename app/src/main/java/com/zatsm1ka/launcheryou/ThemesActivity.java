package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Themes of other users. The list is one file in the project on GitHub; a theme is a few numbers, there is no code in it and nothing
 * about the phone it came from. New ones are looked through by people before they appear.
 */
public final class ThemesActivity extends Activity {
    private static final String LIST = "https://raw.githubusercontent.com/zatsm1ka/LauncherYou/themes/index.json", NEW = "https://github.com/zatsm1ka/LauncherYou/issues/new";
    private static final int LIMIT = 2 * 1024 * 1024;

    private Ui ui;
    private ScrollView scroll;
    private LinearLayout shelf;
    private EditText name, nick;
    private List<Preset> all = new ArrayList<>();
    private boolean first = true;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // the last list is there at once, also without a connection
        try (FileInputStream in = new FileInputStream(kept())) {
            all = read(Preset.text(in));
        } catch (IOException | JSONException e) {
            Log.i("LauncherYou", "no saved themes");
        }
        show(0);
        load();
    }

    private File kept() { return new File(getCacheDir(), "themes.json"); }

    private void say(int s) { Toast.makeText(this, Str.s(s), Toast.LENGTH_LONG).show(); }

    private static List<Preset> read(String s) throws JSONException {
        List<Preset> out = new ArrayList<>();
        JSONArray a = new JSONObject(s).getJSONArray("themes");
        for (int i = a.length() - 1; i >= 0 && out.size() < 300; i--) {
            JSONObject o = a.getJSONObject(i);
            Preset p = Preset.theme(o.optString("name"), o.optString("by"), o.optString("look"), null);
            if (p != null && !p.name.isEmpty()) out.add(p);
        }
        return out;
    }

    private void load() {
        new Thread(() -> {
            List<Preset> now = null;
            int error = 0;
            try {
                Net.Answer a = Net.ask("GET", LIST, null, null, null, LIMIT);
                if (a.code == 404) now = new ArrayList<>();
                else if (a.code != 200) error = R.string.cloud_net;
                else {
                    now = read(a.text);
                    try (FileOutputStream out = new FileOutputStream(kept())) {
                        out.write(a.text.getBytes("UTF-8"));
                    }
                }
            } catch (IOException | JSONException | RuntimeException e) {
                Log.i("LauncherYou", "themes", e);
                error = R.string.cloud_net;
            }
            final List<Preset> got = now;
            final int code = error;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (code != 0 && all.isEmpty()) state(code);
                if (got == null) return;
                all = got;
                fill();
            });
        }, "themes").start();
    }

    private void show(int y) {
        ui = new Ui(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer);
        scroll = (ScrollView) outer[0].getChildAt(0);
        ui.head(body, Str.s(R.string.themes));

        LinearLayout c = ui.card(body);
        ui.section(c, Str.s(R.string.theme_mine));
        ui.text(c, Str.s(R.string.theme_mine2));
        name = field(c, R.string.title, "", 40);
        nick = field(c, R.string.theme_nick, Cfg.state(this).getString("nick", ""), 30);
        c.addView(ui.button(Str.s(R.string.theme_out), true, v -> {
            Preset p = mine();
            if (p == null) return;
            go(new Intent(Intent.ACTION_VIEW, Uri.parse(NEW).buildUpon().appendQueryParameter("labels", "theme").appendQueryParameter("title", "Тема: " + p.name).appendQueryParameter("body", "```\n" + p.write() + "```").build()));
        }), Ui.gap(ui.px(12)));
        ui.hint(c, Str.s(R.string.theme_out2));
        LinearLayout two = ui.row();
        two.addView(ui.button(Str.s(R.string.theme_send), false, v -> {
            Preset p = mine();
            if (p != null) go(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, p.write()), p.name));
        }), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = ui.px(8);
        two.addView(ui.button(Str.s(R.string.theme_paste), false, v -> paste()), lp);
        c.addView(two, Ui.gap(ui.px(12)));
        ui.hint(c, Str.s(R.string.theme_send2));

        TextView t = ui.text(Str.s(R.string.theme_all), 19, ui.onPage(), true);
        t.setPadding(ui.px(6), ui.px(20), 0, 0);
        body.addView(t);
        shelf = ui.column();
        body.addView(shelf);
        fill();
        setContentView(outer[0]);
        scroll.post(() -> scroll.scrollTo(0, y));
        if (first) ui.enter(body);
        first = false;
    }

    private EditText field(LinearLayout to, int hint, String value, int most) {
        EditText e = ui.field(Str.s(hint), value, 1);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(most)});
        to.addView(e, Ui.gap(ui.px(10)));
        return e;
    }

    private Preset mine() {
        String s = name.getText().toString().trim(), by = nick.getText().toString().trim();
        if (s.isEmpty()) {
            say(R.string.theme_name);
            return null;
        }
        Cfg.state(this).edit().putString("nick", by).apply();
        return Preset.mine(this, s, by.isEmpty() ? "LauncherYou" : by);
    }

    private void go(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            say(R.string.not_here);
        }
    }

    private void paste() {
        ClipData d = ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
        CharSequence s = d == null || d.getItemCount() == 0 ? null : d.getItemAt(0).coerceToText(this);
        Preset p = s == null || s.length() > Preset.LIMIT || s.toString().indexOf(Preset.THEME) < 0 ? null : Preset.parse(s.toString(), null);
        if (p == null) say(R.string.theme_none);
        else wear(p);
    }

    private void wear(Preset p) {
        String before = Str.s(R.string.p_before);
        try {
            for (Preset x : Preset.own(this)) if (x.name.equals(before)) x.delete();
            Preset.now(this, before).keep(this, HomeActivity.snapshot());
        } catch (IOException e) {
            // without a way back nothing is changed
            say(R.string.save_failed);
            return;
        }
        p.apply(this);
        Cfg.state(this).edit().putString("preset", p.name).apply();
        Store.get(this).rescan();
        Toast.makeText(this, Str.s(R.string.theme_on_) + before + Str.s(R.string.quote), Toast.LENGTH_LONG).show();
        final int y = scroll.getScrollY();
        scroll.post(() -> show(y));
    }

    private void state(int s) {
        shelf.removeAllViews();
        TextView t = ui.hint(shelf, Str.s(s));
        t.setTextColor(ui.onPage());
        t.setPadding(ui.px(6), ui.px(10), ui.px(6), 0);
    }

    private void fill() {
        if (all.isEmpty()) {
            state(R.string.theme_empty);
            return;
        }
        shelf.removeAllViews();
        int cols = Cfg.wide(this) ? 3 : 2;
        LinearLayout row = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % cols == 0) {
                shelf.addView(row = ui.row(), Ui.gap(ui.px(12)));
                row.setGravity(Gravity.TOP);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i % cols > 0) lp.leftMargin = ui.px(12);
            row.addView(card(all.get(i)), lp);
        }
        for (int i = all.size(); i % cols != 0; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1);
            lp.leftMargin = ui.px(12);
            row.addView(new View(this), lp);
        }
    }

    private View card(final Preset p) {
        LinearLayout c = ui.column();
        c.setBackground(ui.shape(ui.p.card, 26));
        c.setPadding(ui.px(10), ui.px(10), ui.px(10), ui.px(12));
        // drawn when it comes near the screen: there may be hundreds
        ImageView i = new ImageView(this) {
            private boolean drawn;

            @Override
            protected void onDraw(android.graphics.Canvas k) {
                if (!drawn) {
                    drawn = true;
                    post(() -> setImageBitmap(p.show(ui.p, ui.px(110), ui.px(200))));
                }
                super.onDraw(k);
            }
        };
        i.setScaleType(ImageView.ScaleType.CENTER_CROP);
        i.setBackgroundColor(ui.p.card2);
        i.setClipToOutline(true);
        i.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), ui.px(18)); }
        });
        c.addView(i, new LinearLayout.LayoutParams(-1, ui.px(260)));
        TextView n = ui.text(p.name, 16, ui.p.text, true), by = ui.text(p.about, 13, ui.p.text2, false);
        for (TextView t : new TextView[]{n, by}) {
            t.setSingleLine();
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(ui.px(6), t == n ? ui.px(10) : 0, ui.px(6), t == n ? 0 : ui.px(8));
            c.addView(t);
        }
        c.addView(ui.button(Str.s(R.string.theme_wear), p.name.equals(Cfg.state(this).getString("preset", "")), v -> wear(p)));
        return c;
    }
}

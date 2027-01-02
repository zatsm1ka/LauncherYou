package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Bundle;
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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/** Ready looks and the user's own ones, each with a picture. */
public final class PresetsActivity extends Activity {
    private static final int SAVE = 1, LOAD = 2, ACCOUNT = 3;

    private Ui ui;
    private Preset out;
    private ScrollView scroll;
    private boolean first = true;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        show(0);
    }

    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void show(int y) {
        ui = new Ui(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer);
        scroll = (ScrollView) outer[0].getChildAt(0);
        ui.head(body, Str.s(R.string.presets));

        LinearLayout c = ui.card(body);
        ui.section(c, Str.s(R.string.save_now));
        ui.text(c, Str.s(R.string.save_about));
        EditText name = ui.field(Str.s(R.string.title), "", 1);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        c.addView(name, Ui.gap(ui.px(12)));
        c.addView(ui.button(Str.s(R.string.save), true, v -> {
            String s = name.getText().toString().trim();
            keep(s.isEmpty() ? Str.s(R.string.my_preset) : s);
            Cloud.auto(this);
            again(0);
        }), Ui.gap(ui.px(12)));

        c = ui.card(body);
        c.setPadding(ui.px(20), ui.px(8), ui.px(16), ui.px(8));
        ui.link(c, Str.s(R.string.themes), Str.s(R.string.themes2), () -> startActivity(new Intent(this, ThemesActivity.class)));
        cloud(body);

        List<Preset> own = Preset.own(this);
        if (!own.isEmpty()) {
            heading(body, Str.s(R.string.own_ones));
            grid(body, own);
        }
        heading(body, Str.s(R.string.ready_ones));
        grid(body, Preset.ready());
        TextView load = ui.button(Str.s(R.string.load_file), false, v -> open(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), LOAD));
        body.addView(load, Ui.gap(ui.px(18)));
        setContentView(outer[0]);
        scroll.post(() -> scroll.scrollTo(0, y));
        if (first) ui.enter(body);
        first = false;
    }

    /** The copy in Google Drive. */
    private void cloud(LinearLayout body) {
        LinearLayout c = ui.card(body);
        final String who = Cloud.account(this);
        ui.section(c, Str.s(R.string.cloud));
        ui.text(c, who.isEmpty() ? Str.s(R.string.cloud2) : who);
        if (who.isEmpty()) {
            c.addView(ui.button(Str.s(R.string.cloud_in), true, v -> open(Cloud.choose(), ACCOUNT)), Ui.gap(ui.px(12)));
            return;
        }
        ui.toggle(c, Str.s(R.string.cloud_auto), Str.s(R.string.cloud_auto2), Cfg.state(this).getBoolean("cloudAuto", true), n -> Cfg.state(this).edit().putBoolean("cloudAuto", n == 1).apply());
        LinearLayout two = ui.row();
        two.addView(ui.button(Str.s(R.string.cloud_save), true, v -> cloud(true)), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = ui.px(8);
        two.addView(ui.button(Str.s(R.string.cloud_load), false, v -> cloud(false)), lp);
        c.addView(two, Ui.gap(ui.px(10)));
        c.addView(ui.button(Str.s(R.string.cloud_out), false, v -> {
            Cloud.leave(this);
            again(scroll.getScrollY());
        }), Ui.gap(ui.px(8)));
    }

    private void cloud(boolean keep) {
        say(Str.s(R.string.cloud_wait));
        Cloud.run(this, this, keep, (error, n) -> {
            if (isDestroyed()) return;
            say(error != 0 ? Str.s(error) : Str.s(keep ? R.string.cloud_saved_ : R.string.cloud_loaded_) + n);
            again(scroll.getScrollY());
        });
    }

    private void again(int y) { scroll.post(() -> show(y)); }

    private void heading(LinearLayout to, String s) {
        TextView t = ui.text(s, 19, ui.onPage(), true);
        t.setPadding(ui.px(6), ui.px(20), 0, 0);
        to.addView(t);
    }

    private void keep(String name) {
        try {
            Preset.now(this, name).keep(this, HomeActivity.snapshot());
        } catch (IOException e) {
            say(Str.s(R.string.save_failed));
        }
    }

    private void grid(LinearLayout to, List<Preset> all) {
        int cols = Cfg.wide(this) ? 3 : 2;
        LinearLayout row = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % cols == 0) {
                to.addView(row = ui.row(), Ui.gap(ui.px(12)));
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

    private View card(Preset p) {
        LinearLayout c = ui.column();
        c.setBackground(ui.shape(ui.p.card, 26));
        c.setPadding(ui.px(10), ui.px(10), ui.px(10), ui.px(12));
        ImageView i = new ImageView(this);
        i.setScaleType(ImageView.ScaleType.CENTER_CROP);
        i.setImageBitmap(p.show(ui.p, ui.px(150), ui.px(300)));
        i.setClipToOutline(true);
        i.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), ui.px(18)); }
        });
        c.addView(i, new LinearLayout.LayoutParams(-1, ui.px(300)));
        TextView n = ui.text(p.name, 16, ui.p.text, true);
        n.setSingleLine();
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        n.setPadding(ui.px(6), ui.px(10), ui.px(6), 0);
        c.addView(n);
        TextView about = ui.text(p.about, 13, ui.p.text2, false);
        about.setPadding(ui.px(6), 0, ui.px(6), ui.px(10));
        c.addView(about);
        boolean on = p.name.equals(getSharedPreferences("state", MODE_PRIVATE).getString("preset", ""));
        if (on) {
            android.graphics.drawable.GradientDrawable ring = ui.shape(ui.p.card, 26);
            ring.setStroke(ui.px(3), ui.p.primary);
            c.setBackground(ring);
        }
        ui.soft(c).setOnClickListener(v -> {
            // a way back: the last look is always kept
            for (Preset x : Preset.own(this)) if (x.name.equals(Str.s(R.string.p_before)) && x.file != null && !x.file.equals(p.file)) x.delete();
            if (!p.name.equals(Str.s(R.string.p_before))) keep(Str.s(R.string.p_before));
            p.apply(this);
            getSharedPreferences("state", MODE_PRIVATE).edit().putString("preset", p.name).apply();
            Store.get(this).rescan();
            say(Str.s(R.string.applied_) + Str.s(R.string.p_before) + Str.s(R.string.quote));
            again(scroll.getScrollY());
        });
        c.setContentDescription(Str.s(R.string.apply_) + p.name);
        if (p.file == null) return c;
        LinearLayout r = ui.row();
        TextView save = ui.button(Str.s(R.string.to_file), false, v -> {
            out = p;
            open(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE, "LauncherYou-preset.txt"), SAVE);
        });
        TextView del = ui.button(Str.s(R.string.delete), false, null);
        del.setOnClickListener(v -> {
            if (del.getTag() == null) {
                del.setTag(true);
                del.setText(Str.s(R.string.sure));
                return;
            }
            Cloud.gone(this, p.file.getName());
            p.delete();
            Cloud.auto(this);
            again(scroll.getScrollY());
        });
        for (TextView t : new TextView[]{save, del}) {
            t.setPadding(0, ui.px(12), 0, ui.px(12));
            t.setTextSize(14);
        }
        r.addView(save, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = ui.px(6);
        r.addView(del, lp);
        c.addView(r, Ui.gap(ui.px(8)));
        c.setGravity(Gravity.TOP);
        return c;
    }

    private void open(Intent i, int code) {
        try {
            startActivityForResult(i, code);
        } catch (ActivityNotFoundException e) {
            say(Str.s(R.string.no_files));
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == ACCOUNT) {
            String who = result == RESULT_OK && data != null ? data.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME) : null;
            if (who == null) {
                // the system window closes by itself and silently on a phone without Google
                if (!Cloud.here(this)) say(Str.s(R.string.cloud_none));
                return;
            }
            Cloud.account(this, who);
            again(scroll.getScrollY());
            // what was saved on another phone comes at once
            cloud(false);
            return;
        }
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) return;
        try {
            if (code == SAVE && out != null) {
                try (OutputStream o = getContentResolver().openOutputStream(uri)) {
                    o.write(out.write().getBytes("UTF-8"));
                }
                say(Str.s(R.string.saved));
            } else if (code == LOAD) {
                Preset p;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    p = Preset.parse(Preset.text(in), null);
                }
                if (p == null) {
                    say(Str.s(R.string.not_preset));
                    return;
                }
                Bitmap none = null;
                p.keep(this, none);
                show(0);
            }
        } catch (IOException | RuntimeException e) {
            say(Str.s(R.string.failed));
        }
    }
}

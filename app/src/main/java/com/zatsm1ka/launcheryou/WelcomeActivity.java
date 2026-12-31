package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** The first start: make it the main launcher, choose a look, learn the gestures. */
public final class WelcomeActivity extends Activity {
    private int page;
    private boolean main;

    /** Only for a new phone; see Start. */
    static boolean waits(Context c) { return c.getSharedPreferences("state", MODE_PRIVATE).getInt("welcome", 0) == 1; }

    /** Is this the launcher that opens with the home button? */
    static boolean main(Context c) {
        ResolveInfo r = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        return r != null && r.activityInfo != null && r.activityInfo.packageName.equals(c.getPackageName());
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Cfg.wide(this)) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        if (b != null) page = b.getInt("page");
        show();
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("page", page);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (page == 0 && main != main(this)) show();
    }

    @Override
    public void onBackPressed() {
        if (page == 0) {
            done();
            return;
        }
        page--;
        show();
    }

    private void done() {
        getSharedPreferences("state", MODE_PRIVATE).edit().putInt("welcome", 2).apply();
        if (main(this)) startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }

    private void show() {
        final Ui ui = new Ui(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer);
        main = main(this);
        if (page == 0) {
            ImageView i = new ImageView(this);
            // the same shape on every phone
            i.setImageBitmap(Picture.draw(getDrawable(R.mipmap.icon), ui.px(104), Art.SQUIRCLE, Fix.OWN, new Fix(), ui.p));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(104), ui.px(104));
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            lp.topMargin = ui.px(48);
            body.addView(i, lp);
        }
        TextView t = ui.title(Str.s(page == 0 ? R.string.hello : page == 1 ? R.string.hello_look : R.string.hello_hands));
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(ui.px(8), ui.px(page == 0 ? 20 : 32), ui.px(8), ui.px(4));
        body.addView(t);
        t = ui.text(Str.s(page == 0 ? R.string.hello2 : page == 1 ? R.string.hello_look2 : R.string.hello_hands2), 16, ui.onPage(), false);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(ui.px(12), 0, ui.px(12), ui.px(10));
        body.addView(t);
        if (page == 0) {
            LinearLayout c = ui.card(body);
            ui.section(c, Str.s(main ? R.string.is_main : R.string.make_main));
            ui.text(c, Str.s(main ? R.string.is_main2 : R.string.make_main2));
            if (!main) c.addView(ui.button(Str.s(R.string.choose), true, v -> {
                try {
                    startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
                } catch (RuntimeException e) {
                    android.widget.Toast.makeText(this, Str.s(R.string.not_here), android.widget.Toast.LENGTH_LONG).show();
                }
            }), Ui.gap(ui.px(14)));
        } else if (page == 1) {
            looks(ui, body);
        } else {
            LinearLayout c = ui.card(body);
            hand(ui, c, Art.GO, R.string.hand_up, R.string.hand_up2, -90);
            hand(ui, c, Art.GO, R.string.hand_down, R.string.hand_down2, 90);
            hand(ui, c, Art.TUNE, R.string.hand_hold, R.string.hand_hold2, 0);
            hand(ui, c, Art.HOME, R.string.hand_icon, R.string.hand_icon2, 0);
            hand(ui, c, Art.FOLDER, R.string.hand_folder, R.string.hand_folder2, 0);
        }
        LinearLayout root = (LinearLayout) outer[0], low = ui.row();
        low.setPadding(ui.px(16), ui.px(8), ui.px(16), ui.px(16));
        low.addView(ui.button(Str.s(page == 0 ? R.string.skip : R.string.back), false, v -> onBackPressed()), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.6f);
        lp.leftMargin = ui.px(10);
        low.addView(ui.button(Str.s(page == 2 ? R.string.begin : R.string.next), true, v -> {
            if (page == 2) {
                done();
                return;
            }
            page++;
            show();
        }), lp);
        root.addView(low);
        setContentView(root);
        ui.enter(body);
    }

    /** The ready looks; a touch puts one on at once. */
    private void looks(Ui ui, LinearLayout body) {
        List<Preset> all = Preset.ready();
        String now = getSharedPreferences("state", MODE_PRIVATE).getString("preset", "");
        LinearLayout row = null;
        for (int i = 0; i < all.size(); i++) {
            final Preset p = all.get(i);
            if (i % 2 == 0) body.addView(row = ui.row(), Ui.gap(ui.px(12)));
            LinearLayout c = ui.column();
            android.graphics.drawable.GradientDrawable back = ui.shape(ui.p.card, 24);
            if (p.name.equals(now)) back.setStroke(ui.px(3), ui.p.primary);
            c.setBackground(back);
            c.setPadding(ui.px(10), ui.px(10), ui.px(10), ui.px(12));
            ImageView v = new ImageView(this);
            v.setImageBitmap(p.show(ui.p, ui.px(110), ui.px(200)));
            c.addView(v, new LinearLayout.LayoutParams(-1, ui.px(200)));
            TextView t = ui.text(p.name, 15, ui.p.text, true);
            t.setGravity(Gravity.CENTER_HORIZONTAL);
            t.setPadding(0, ui.px(8), 0, 0);
            c.addView(t);
            c.setContentDescription(Str.s(R.string.apply_) + p.name);
            c.setOnClickListener(x -> {
                p.apply(this);
                getSharedPreferences("state", MODE_PRIVATE).edit().putString("preset", p.name).apply();
                Store.get(this).rescan();
                x.post(this::show);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i % 2 == 1) lp.leftMargin = ui.px(12);
            row.addView(c, lp);
        }
    }

    private void hand(Ui ui, LinearLayout to, String icon, int name, int about, int turn) {
        LinearLayout r = ui.row(), words = ui.column();
        r.setPadding(0, ui.px(8), 0, ui.px(8));
        View i = new Ui.IconView(this, icon, ui.p.primary);
        i.setRotation(turn);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(28), ui.px(28));
        lp.rightMargin = ui.px(16);
        r.addView(i, lp);
        words.addView(ui.text(Str.s(name), 16.5f, ui.p.text, true));
        words.addView(ui.text(Str.s(about), 14, ui.p.text2, false));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        to.addView(r);
    }
}

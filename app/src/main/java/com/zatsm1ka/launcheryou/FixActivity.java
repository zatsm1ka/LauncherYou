package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** One icon: look, size, position and name. For those that still look strange on the common plate. */
public final class FixActivity extends Activity {
    private Ui ui;
    private App app;
    private Fix fix;
    private Drawable raw;
    private ImageView now;
    private EditText name;
    private boolean first = true;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String key = getIntent().getStringExtra("key");
        app = Store.get(this).byKey.get(key);
        if (app == null) {
            finish();
            return;
        }
        fix = Fix.load(this, key);
        raw = Store.get(this).raw(app);
        show(0);
    }

    private Bitmap picture(Fix f) {
        Cfg c = Cfg.load(this);
        int kind = f.kind == Fix.SAME ? c.look : f.kind;
        return Store.get(this).face(app.name, raw, ui.px(104), c, kind, f, Look.icons(this, c));
    }

    private void show(int y) {
        ui = new Ui(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer);
        scroll = (ScrollView) outer[0].getChildAt(0);
        ui.head(body, app.own);

        LinearLayout c = ui.card(body), row = ui.row();
        c.addView(row);
        for (int i = 0; i < 2; i++) {
            LinearLayout one = ui.column();
            one.setGravity(Gravity.CENTER);
            ImageView v = new ImageView(this);
            v.setImageBitmap(picture(i == 0 ? new Fix() : fix));
            one.addView(v, new LinearLayout.LayoutParams(ui.px(104), ui.px(104)));
            TextView t = ui.text(i == 0 ? Str.s(R.string.as_all) : Str.s(R.string.now), 15, ui.p.text2, true);
            t.setPadding(0, ui.px(10), 0, 0);
            t.setGravity(Gravity.CENTER);
            one.addView(t);
            row.addView(one, new LinearLayout.LayoutParams(0, -2, 1));
            now = v;
        }

        c = ui.card(body);
        ui.section(c, Str.s(R.string.look));
        ui.chips(c, new String[]{Str.s(R.string.common), Str.s(R.string.original), Str.s(R.string.theme), Str.s(R.string.accent)}, fix.kind + 1, n -> {
            fix.kind = n - 1;
            now.setImageBitmap(picture(fix));
            hop();
        });
        ui.toggle(c, Str.s(R.string.detail), Str.s(R.string.detail2), fix.detail, n -> {
            fix.detail = n == 1;
            now.setImageBitmap(picture(fix));
            hop();
        });
        bar(c, Str.s(R.string.picture_size), fix.scale, 50, 150, "%", n -> fix.scale = n);
        bar(c, Str.s(R.string.higher), fix.up, -20, 20, "", n -> fix.up = n);

        c = ui.card(body);
        ui.section(c, Str.s(R.string.name));
        name = ui.field(app.own, fix.name, 1);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(30)});
        c.addView(name);

        c = ui.card(body);
        ui.toggle(c, Str.s(R.string.hide), null, fix.hidden, n -> fix.hidden = n == 1);
        ui.hint(c, Str.s(R.string.hide_about));

        body.addView(ui.button(Str.s(R.string.undo), false, v -> {
            fix = new Fix();
            name.setText("");
            again();
        }), Ui.gap(ui.px(16)));
        setContentView(outer[0]);
        scroll.post(() -> scroll.scrollTo(0, y));
        if (first) ui.enter(body);
        first = false;
    }

    /** The new picture answers with a little jump. */
    private void hop() {
        if (Cfg.load(this).turbo) return;
        final ImageView v = now;
        Spring s = new Spring(.40f, .5f, .8f, k -> {
            v.setScaleX(k);
            v.setScaleY(k);
        });
        s.to(1, 0);
    }

    private void again() {
        fix.name = name.getText().toString();
        final int y = scroll.getScrollY();
        scroll.post(() -> show(y));
    }

    private void bar(LinearLayout to, String title, int value, int min, int max, String unit, Ui.Pick pick) {
        LinearLayout r = ui.row();
        r.setPadding(0, ui.px(16), 0, 0);
        r.addView(ui.text(title, 16, ui.p.text, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView shown = ui.text(value + unit, 16, ui.p.primary, true);
        r.addView(shown);
        to.addView(r);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        bar.setContentDescription(title);
        bar.getProgressDrawable().setTint(ui.p.primary);
        bar.getThumb().setTint(ui.p.primary);
        bar.setPadding(ui.px(12), ui.px(14), ui.px(12), ui.px(14));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar b, int n, boolean user) {
                shown.setText(n + min + unit);
                pick.pick(n + min);
                if (user) now.setImageBitmap(picture(fix));
            }

            @Override
            public void onStartTrackingTouch(SeekBar b) {}

            @Override
            public void onStopTrackingTouch(SeekBar b) {}
        });
        to.addView(bar);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (app == null || name == null) return;
        fix.name = name.getText().toString().replace(";", ",");
        fix.save(this, app.key);
        Store.get(this).rescan();
    }
}

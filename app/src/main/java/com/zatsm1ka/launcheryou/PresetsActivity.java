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
    private static final int SAVE = 1, LOAD = 2;
    private static final String BEFORE = "Было до этого";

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
        ui.head(body, "Пресеты");

        LinearLayout c = ui.card(body);
        ui.section(c, "Сохранить то, что сейчас");
        ui.text(c, "Запомнятся все настройки, иконки, папки и виджеты.");
        EditText name = ui.field("Название", "", 1);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        c.addView(name, Ui.gap(ui.px(12)));
        c.addView(ui.button("Сохранить", true, v -> {
            String s = name.getText().toString().trim();
            keep(s.isEmpty() ? "Мой пресет" : s);
            again(0);
        }), Ui.gap(ui.px(12)));

        List<Preset> own = Preset.own(this);
        if (!own.isEmpty()) {
            heading(body, "Свои");
            grid(body, own);
        }
        heading(body, "Готовые");
        grid(body, Preset.ready());
        TextView load = ui.button("Загрузить из файла", false, v -> open(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), LOAD));
        body.addView(load, Ui.gap(ui.px(18)));
        setContentView(outer[0]);
        scroll.post(() -> scroll.scrollTo(0, y));
        if (first) ui.enter(body);
        first = false;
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
            say("Не получилось сохранить");
        }
    }

    private void grid(LinearLayout to, List<Preset> all) {
        LinearLayout row = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % 2 == 0) {
                to.addView(row = ui.row(), Ui.gap(ui.px(12)));
                row.setGravity(Gravity.TOP);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i % 2 == 1) lp.leftMargin = ui.px(12);
            row.addView(card(all.get(i)), lp);
        }
        if (all.size() % 2 == 1) {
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
            for (Preset x : Preset.own(this)) if (x.name.equals(BEFORE) && x.file != null && !x.file.equals(p.file)) x.delete();
            if (!p.name.equals(BEFORE)) keep(BEFORE);
            p.apply(this);
            getSharedPreferences("state", MODE_PRIVATE).edit().putString("preset", p.name).apply();
            Store.get(this).rescan();
            say("Готово. Прошлый вид лежит здесь же: «" + BEFORE + "»");
            again(scroll.getScrollY());
        });
        c.setContentDescription("Применить: " + p.name);
        if (p.file == null) return c;
        LinearLayout r = ui.row();
        TextView save = ui.button("В файл", false, v -> {
            out = p;
            open(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE, "LauncherYou-preset.txt"), SAVE);
        });
        TextView del = ui.button("Удалить", false, null);
        del.setOnClickListener(v -> {
            if (del.getTag() == null) {
                del.setTag(true);
                del.setText("Точно?");
                return;
            }
            p.delete();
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
            say("На телефоне нет приложения «Файлы»");
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) return;
        try {
            if (code == SAVE && out != null) {
                try (OutputStream o = getContentResolver().openOutputStream(uri)) {
                    o.write(out.write().getBytes("UTF-8"));
                }
                say("Сохранено");
            } else if (code == LOAD) {
                Preset p;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    p = Preset.parse(Preset.text(in), null);
                }
                if (p == null) {
                    say("Это не пресет LauncherYou");
                    return;
                }
                Bitmap none = null;
                p.keep(this, none);
                show(0);
            }
        } catch (IOException | RuntimeException e) {
            say("Не получилось");
        }
    }
}

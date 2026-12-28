package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/** Grid, icons, drawer and speed. */
public final class SettingsActivity extends Activity {
    private SharedPreferences prefs;
    private Ui ui;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Cfg.prefs(this);
        show(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (scroll != null) show(scroll.getScrollY());
    }

    private void again() {
        final int y = scroll.getScrollY();
        // after the touch: the view under the finger must not disappear in the middle of it
        scroll.post(() -> show(y));
    }

    private void show(int y) {
        ui = new Ui(this);
        Cfg c = Cfg.load(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer), card;
        scroll = (ScrollView) outer[0].getChildAt(0);
        body.addView(ui.title("LauncherYou"));

        if (!ours()) {
            card = ui.card(body);
            ui.section(card, "Сделай LauncherYou главным");
            ui.text(card, "Тогда он откроется по кнопке «Домой». Старый лаунчер останется на телефоне, вернуться можно там же.");
            card.addView(ui.button("Выбрать", true, v -> open(new Intent(Settings.ACTION_HOME_SETTINGS))), Ui.gap(ui.px(14)));
        }

        card = ui.card(body);
        ui.section(card, "Пресеты");
        ui.text(card, "Готовые виды экрана и свои, с превью.");
        card.addView(ui.button("Открыть", true, v -> open(new Intent(this, PresetsActivity.class))), Ui.gap(ui.px(14)));

        card = ui.card(body);
        ui.section(card, "Анимации");
        ui.chips(card, new String[]{"Мягкие", "Пружинистые", "Быстрые"}, c.motion, n -> set("motion", n));
        label(card, "Турбо");
        yes(card, "turbo", c.turbo);
        ui.hint(card, "Турбо отключает анимации, тени и размытие. Для совсем слабых телефонов.");

        card = ui.card(body);
        ui.section(card, "Сетка рабочего стола");
        step(card, "Столбцы", "cols", c.cols, 3, 7);
        step(card, "Строки", "rows", c.rows, 4, 9);
        step(card, "Иконок внизу", "dock", c.dock, 3, 7);
        bar(card, "Отступ от края", "side", c.side, 0, 40, " dp");
        label(card, "Виджеты по полклетки");
        yes(card, "half", c.half);
        ui.hint(card, "Виджет может занять полторы строки, а не только одну или две.");

        card = ui.card(body);
        ui.section(card, "Иконки");
        bar(card, "Размер", "icon", c.icon, 60, 130, "%");
        label(card, "Форма");
        ui.chips(card, new String[]{"Круг", "Квадрат", "Печенька"}, c.shape, n -> set("shape", n));
        label(card, "Тематические, в цвет обоев");
        yes(card, "themed", c.themed);
        label(card, "Тематические в меню приложений");
        yes(card, "themedMenu", c.themedMenu);
        ui.hint(card, "Странная иконка? Задержи на ней палец и выбери «Настроить иконку».");
        label(card, "Подписи");
        yes(card, "labels", c.labels);
        if (c.labels) bar(card, "Размер подписи", "text", c.text, 10, 17, "");

        card = ui.card(body);
        ui.section(card, "Меню приложений");
        step(card, "Столбцы в меню", "drawerCols", c.drawerCols, 3, 7);
        label(card, "Фон");
        ui.chips(card, new String[]{"Размытие", "Цвет", "Сплошной"}, c.back, n -> set("back", n));
        boolean can = android.os.Build.VERSION.SDK_INT >= 31 && getWindowManager().isCrossWindowBlurEnabled();
        if (!can) ui.hint(card, "На этом телефоне размытие отключено системой, вместо него будет цвет.");
        label(card, "Частые приложения сверху");
        yes(card, "often", c.often);
        label(card, "Буквы сбоку");
        yes(card, "letters", c.letters);
        card.addView(ui.button("Скрытые приложения", false, v -> open(new Intent(this, HiddenActivity.class))), Ui.gap(ui.px(16)));

        card = ui.card(body);
        ui.section(card, "Жесты на рабочем столе");
        label(card, "Свайп вниз открывает шторку");
        yes(card, "shade", c.shade);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            label(card, "Двойной тап гасит экран");
            yes(card, "lock", c.lock);
            if (c.lock && !LockService.ready()) {
                ui.hint(card, "Остался один шаг: включи LauncherYou в специальных возможностях. Он умеет там только гасить экран, содержимое экрана не видит. Если Android пишет «Доступ ограничен», открой страницу приложения, нажми три точки и выбери «Разрешить ограниченные настройки».");
                card.addView(ui.button("Включить", true, v -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))), Ui.gap(ui.px(12)));
            }
        }

        card = ui.card(body);
        ui.section(card, "Жесты или 3 кнопки");
        ui.text(card, "Их рисует сам Android, поэтому выбор лежит в его настройках.");
        card.addView(ui.button("Открыть", false, v -> {
            if (!tried(new Intent("com.android.settings.GESTURE_NAVIGATION_SETTINGS"))) open(new Intent(Settings.ACTION_SETTINGS));
        }), Ui.gap(ui.px(14)));

        TextView t = ui.hint(body, "Версия " + version() + ", by zatsm1ka");
        t.setTextColor(ui.onPage());
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        setContentView(outer[0]);
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private boolean ours() {
        ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        return r != null && r.activityInfo != null && r.activityInfo.packageName.equals(getPackageName());
    }

    private boolean tried(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private void open(Intent i) {
        if (!tried(i)) Toast.makeText(this, "На этом телефоне это не открылось", Toast.LENGTH_LONG).show();
    }

    private void set(String key, int v) {
        prefs.edit().putInt(key, v).apply();
        again();
    }

    private void label(LinearLayout to, String s) {
        TextView t = ui.text(s, 16, ui.p.text, false);
        t.setPadding(0, ui.px(14), 0, ui.px(8));
        to.addView(t);
    }

    private void yes(LinearLayout to, String key, boolean on) {
        ui.chips(to, new String[]{"Выключено", "Включено"}, on ? 1 : 0, n -> {
            prefs.edit().putBoolean(key, n == 1).apply();
            again();
        });
    }

    private void step(LinearLayout to, String name, String key, int now, int min, int max) {
        LinearLayout r = ui.row();
        r.setPadding(0, ui.px(4), 0, ui.px(4));
        r.addView(ui.text(name, 16, ui.p.text, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView less = ui.button("−", false, v -> { if (now > min) set(key, now - 1); });
        less.setContentDescription(name + ": меньше");
        TextView more = ui.button("+", false, v -> { if (now < max) set(key, now + 1); });
        more.setContentDescription(name + ": больше");
        TextView n = ui.text(String.valueOf(now), 20, ui.p.primary, true);
        n.setGravity(Gravity.CENTER);
        for (TextView t : new TextView[]{less, more}) t.setPadding(0, ui.px(10), 0, ui.px(10));
        r.addView(less, new LinearLayout.LayoutParams(ui.px(52), ui.px(48)));
        r.addView(n, new LinearLayout.LayoutParams(ui.px(48), -2));
        r.addView(more, new LinearLayout.LayoutParams(ui.px(52), ui.px(48)));
        to.addView(r);
    }

    private void bar(LinearLayout to, String name, String key, int now, int min, int max, String unit) {
        LinearLayout r = ui.row();
        r.setPadding(0, ui.px(14), 0, 0);
        r.addView(ui.text(name, 16, ui.p.text, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = ui.text(now + unit, 16, ui.p.primary, true);
        r.addView(value);
        to.addView(r);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(now - min);
        bar.setContentDescription(name);
        bar.getProgressDrawable().setTint(ui.p.primary);
        bar.getThumb().setTint(ui.p.primary);
        bar.setPadding(ui.px(12), ui.px(14), ui.px(12), ui.px(14));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar b, int n, boolean user) { value.setText(n + min + unit); }

            @Override
            public void onStartTrackingTouch(SeekBar b) {}

            @Override
            public void onStopTrackingTouch(SeekBar b) { prefs.edit().putInt(key, b.getProgress() + min).apply(); }
        });
        to.addView(bar);
    }
}

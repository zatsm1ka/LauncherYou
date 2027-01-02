package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Settings of the launcher: the main list, icons and grid with a live picture of the result. */
public final class SettingsActivity extends Activity {
    private static final int MAIN = 0, ICONS = 1, GRID = 2, GESTURES = 3, ABOUT = 4, CHARGE = 6, FORM = 7, QUICK = 9, GUIDES = 10, GUIDE = 11, SOUND = 1;
    static final int SWIPES = 5, ISLE = 8;

    private SharedPreferences prefs;
    private Ui ui;
    private FrameLayout host;
    private ScrollView scroll;
    private View screen;
    private int page = MAIN, mainY, topic;
    /** The pages on the way here, for the way back. */
    private final java.util.ArrayList<Integer> trail = new java.util.ArrayList<>();
    /** The grid page shows the home screen or the drawer. */
    private boolean menu;
    private Sample picture;
    private String state = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Cfg.prefs(this);
        if (b == null && WelcomeActivity.waits(this)) startActivity(new Intent(this, WelcomeActivity.class));
        host = new FrameLayout(this);
        setContentView(host);
        if (b != null) {
            page = b.getInt("page");
            topic = b.getInt("topic");
            java.util.ArrayList<Integer> was = b.getIntegerArrayList("trail");
            if (was != null) trail.addAll(was);
        }
        // an own shape that was being made is not kept over a restart
        if (page == FORM) page = ICONS;
        show(0, 0, b == null);
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("page", page);
        b.putInt("topic", topic);
        b.putIntegerArrayList("trail", trail);
    }

    private String state() { return Look.hash(this) + " " + ours() + LockService.ready() + SwipeService.ready() + IslandService.ready() + SwipeService.secure(this) + Dots.allowed(this) + Guide.free(this) + Guide.enabled(this, IslandService.class) + Guide.enabled(this, SwipeService.class) + SwipeService.phone(this) + prefs.getAll(); }

    @Override
    protected void onResume() {
        super.onResume();
        if (!state.isEmpty() && !state.equals(state())) show(scroll.getScrollY(), 0, false);
        host.postDelayed(look, 700);
    }

    /** What the phone itself allows now. A service starts a moment after its switch, the page waits for it. */
    private String rights() { return ours() + "" + LockService.ready() + SwipeService.ready() + IslandService.ready() + Dots.allowed(this) + Guide.free(this) + Guide.enabled(this, IslandService.class) + Guide.enabled(this, SwipeService.class) + SwipeService.phone(this); }

    private String shown = "";
    private final Runnable look = this::look;

    private void look() {
        boolean waits = page == GUIDE || page == GUIDES || page == ISLE || page == SWIPES || page == GESTURES;
        if (waits && !shown.equals(rights()) && host.getChildCount() == 1) show(scroll.getScrollY(), 0, false);
        host.postDelayed(look, 700);
    }

    @Override
    protected void onPause() {
        super.onPause();
        host.removeCallbacks(look);
        state = state();
    }

    @Override
    public void onBackPressed() {
        if (ui.closeSheet()) return;
        if (page == MAIN) {
            super.onBackPressed();
            return;
        }
        page = page == FORM ? ICONS : trail.isEmpty() ? MAIN : trail.remove(trail.size() - 1);
        show(page == MAIN ? mainY : 0, -1, false);
    }

    void go(int to) {
        if (page == MAIN) {
            mainY = scroll.getScrollY();
            trail.clear();
        }
        if (to != FORM) trail.add(page);
        page = to;
        show(0, 1, true);
    }

    private void again() {
        final int y = scroll.getScrollY();
        // after the touch: the view under the finger must not disappear in the middle of it
        scroll.post(() -> show(y, 0, false));
    }

    /** @param way 1 deeper, -1 back, 0 the same place drawn again */
    private void show(int y, int way, boolean enter) {
        ui = new Ui(this);
        shown = rights();
        Cfg c = Cfg.load(this);
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(true, outer);
        scroll = (ScrollView) outer[0].getChildAt(0);
        picture = null;
        if (page == ICONS) icons(body, c);
        else if (page == GRID) grid(body, c);
        else if (page == GESTURES) gestures(body, c);
        else if (page == ABOUT) about(body);
        else if (page == SWIPES) swipes(body, c);
        else if (page == CHARGE) charge(body, c);
        else if (page == FORM) form(body, c);
        else if (page == ISLE) isle(body, c);
        else if (page == QUICK) quick(body, c);
        else if (page == GUIDES) guides(body);
        else if (page == GUIDE) {
            ui.head(body, Str.s(Guide.NAMES[topic]));
            Guide.build(this, ui, body, topic);
        }
        else main(body, c);
        final View before = screen, now = outer[0];
        screen = now;
        host.setBackgroundColor(ui.page());
        host.addView(now, new FrameLayout.LayoutParams(-1, -1));
        now.requestApplyInsets();
        final ScrollView s = scroll;
        s.post(() -> s.scrollTo(0, y));
        if (enter) ui.enter(body);
        if (before == null) return;
        if (way == 0 || c.turbo) {
            host.removeView(before);
            return;
        }
        final int w = host.getWidth();
        if (way < 0) before.bringToFront();
        new Spring(.40f, 1, 0, v -> {
            // the upper sheet covers the whole way, the lower one a quarter of it
            now.setTranslationX(way > 0 ? w * (1 - v) : -w * .25f * (1 - v));
            before.setTranslationX(way > 0 ? -w * .25f * v : w * v);
        }).to(1, 0, () -> host.removeView(before));
        now.setTranslationX(way > 0 ? w : -w * .25f);
    }

    // --- Step by step, see Guide

    private void guides(LinearLayout body) {
        ui.head(body, Str.s(R.string.guides));
        LinearLayout card = ui.card(body);
        card.setPadding(ui.px(20), ui.px(8), ui.px(16), ui.px(8));
        for (int i = 0; i < Guide.NAMES.length; i++) {
            if (!Guide.fits(i)) continue;
            final int n = i;
            int left = Guide.left(this, i);
            ui.link(card, Str.s(Guide.NAMES[i]), left == 0 ? Str.s(R.string.guide_all) : Str.s(R.string.guide_left) + left, () -> guide(n));
        }
    }

    private void guide(int n) {
        topic = n;
        go(GUIDE);
    }

    private void steps(LinearLayout card, int n) { card.addView(ui.button(Str.s(R.string.guide_show), true, v -> guide(n)), Ui.gap(ui.px(12))); }

    void set(String key, Object v) {
        SharedPreferences.Editor e = prefs.edit();
        if (v instanceof Boolean) e.putBoolean(key, (Boolean) v);
        else e.putInt(key, (Integer) v);
        e.apply();
        Dots.wake(this);
        again();
    }

    void navigation() { if (!tried(new Intent("com.android.settings.GESTURE_NAVIGATION_SETTINGS"))) open(new Intent(Settings.ACTION_SETTINGS)); }

    // --- Pages

    private void main(LinearLayout body, Cfg c) {
        body.addView(ui.title("LauncherYou"));
        LinearLayout card;
        if (!ours() && !c.relay) {
            card = ui.card(body);
            ui.section(card, Str.s(R.string.make_main));
            ui.text(card, Str.s(R.string.make_main2));
            card.addView(ui.button(Str.s(R.string.choose), true, v -> open(new Intent(Settings.ACTION_HOME_SETTINGS))), Ui.gap(ui.px(14)));
        }

        if (getSharedPreferences("state", MODE_PRIVATE).getInt("seen", 0) < Start.version(this)) {
            card = ui.card(body);
            ui.section(card, Str.s(R.string.updated_) + version());
            ui.text(card, Str.s(R.string.updated2));
            card.addView(ui.button(Str.s(R.string.whats_new), true, v -> go(ABOUT)), Ui.gap(ui.px(14)));
        }

        card = ui.card(body);
        card.setPadding(ui.px(20), ui.px(8), ui.px(16), ui.px(8));
        ui.link(card, Str.s(R.string.guides), Str.s(R.string.guides2), () -> go(GUIDES));
        ui.link(card, Str.s(R.string.presets), Str.s(R.string.presets2), () -> open(new Intent(this, PresetsActivity.class)));
        ui.link(card, Str.s(R.string.themes), Str.s(R.string.themes2), () -> open(new Intent(this, ThemesActivity.class)));
        ui.link(card, Str.s(R.string.icons), Str.s(R.string.icons2), () -> go(ICONS));
        ui.link(card, Str.s(R.string.grid), Str.s(R.string.grid2), () -> go(GRID));
        ui.link(card, Str.s(R.string.gestures), Str.s(R.string.gestures2), () -> go(GESTURES));
        ui.link(card, Str.s(R.string.quicks), Str.s(R.string.quicks2), () -> go(QUICK));
        ui.link(card, Str.s(R.string.island), Str.s(R.string.island2), () -> go(ISLE));
        ui.link(card, Str.s(R.string.charge), Str.s(R.string.charge2), () -> go(CHARGE));
        ui.link(card, Str.s(R.string.smart), Str.s(R.string.smart2), () -> open(new Intent(this, GroupsActivity.class)));

        card = ui.card(body);
        ui.section(card, Str.s(R.string.color));
        card.addView(new Colors(c.hue), new LinearLayout.LayoutParams(-1, ui.px(176)));
        ui.hint(card, Str.s(R.string.color2));

        card = ui.card(body);
        ui.section(card, Str.s(R.string.motion));
        ui.chips(card, new String[]{Str.s(R.string.soft), Str.s(R.string.springy), Str.s(R.string.quick)}, c.motion, n -> num("motion", n));
        TextView ways = ui.text(Str.s(R.string.opening), 16.5f, ui.p.text, false);
        ways.setPadding(0, ui.px(18), 0, ui.px(8));
        card.addView(ways);
        ways(card, c);
        ui.hint(card, Str.s(c.turbo ? R.string.opening_turbo : R.string.opening2));
        bar(card, Str.s(R.string.open_pace), "openPace", Math.round(c.openPace * 100), 40, 200, "%");
        bar(card, Str.s(R.string.close_pace), "closePace", Math.round(c.closePace * 100), 40, 200, "%");
        float best = HomeActivity.best(this);
        if (best > 0) ui.toggle(card, Str.s(R.string.fastest) + Math.round(best) + Str.s(R.string.hertz), Str.s(R.string.fastest2), c.fastest, n -> yes("fastest", n));
        words(card, R.string.ease);
        ui.chips(card, new String[]{Str.s(R.string.ease_auto), Str.s(R.string.ease_full), Str.s(R.string.ease_light)}, c.ease, n -> num("ease", n));
        ui.hint(card, Str.s(R.string.ease2) + (c.ease == 0 && Cfg.light(this, c) ? " " + Str.s(R.string.ease_now) : ""));

        turbo(body, c);

        card = ui.card(body);
        ui.section(card, Str.s(R.string.menu_back));
        ui.chips(card, new String[]{Str.s(R.string.blur), Str.s(R.string.tint), Str.s(R.string.solid)}, c.back, n -> {
            boolean other = n == Cfg.SOLID != (Cfg.load(this).back == Cfg.SOLID);
            num("back", n);
            if (other) again();
        });
        if (!(Build.VERSION.SDK_INT >= 31 && getWindowManager().isCrossWindowBlurEnabled())) ui.hint(card, Str.s(R.string.no_blur));
        if (c.back != Cfg.SOLID) bar(card, Str.s(R.string.density), "veil", c.veil, 20, 100, "%");
        space(card);
        ui.toggle(card, Str.s(R.string.often), null, c.often, n -> yes("often", n));
        ui.toggle(card, Str.s(R.string.letters), Str.s(R.string.letters2), c.letters, n -> yes("letters", n));
        ui.link(card, Str.s(R.string.shelves), Str.s(R.string.shelves2), () -> open(new Intent(this, ShelvesActivity.class)));
        ui.link(card, Str.s(R.string.hidden_apps), Str.s(R.string.hidden2), () -> open(new Intent(this, HiddenActivity.class)));

        card = ui.card(body);
        ui.link(card, Str.s(R.string.about), Str.s(R.string.about2), () -> go(ABOUT));

        TextView t = ui.hint(body, Str.s(R.string.version_) + version() + ", by zatsm1ka");
        t.setTextColor(ui.onPage());
        t.setGravity(Gravity.CENTER_HORIZONTAL);
    }

    private void about(LinearLayout body) {
        getSharedPreferences("state", MODE_PRIVATE).edit().putInt("seen", Start.version(this)).apply();
        ui.head(body, Str.s(R.string.about));
        LinearLayout card = ui.card(body);
        ui.section(card, "LauncherYou " + version());
        ui.text(card, Str.s(R.string.about_text));
        ui.hint(card, Str.s(R.string.about_signs));
        card = ui.card(body);
        ui.section(card, Str.s(R.string.whats_new));
        ui.text(card, Str.s(R.string.news_12));
        card = ui.card(body);
        ui.link(card, Str.s(R.string.report), Str.s(R.string.report2), () -> {
            String s = "LauncherYou " + version() + "\n" + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\n" + Str.s(R.string.report_text);
            ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("LauncherYou", s));
            Toast.makeText(this, Str.s(R.string.report_copied), Toast.LENGTH_LONG).show();
            web("https://t.me/zatsm1kachannel");
        });
        ui.link(card, Str.s(R.string.channel), "t.me/zatsm1kachannel", () -> web("https://t.me/zatsm1kachannel"));
        ui.link(card, "GitHub", "github.com/zatsm1ka", () -> web("https://github.com/zatsm1ka"));
        ui.link(card, Str.s(R.string.hello_again), Str.s(R.string.hello_again2), () -> open(new Intent(this, WelcomeActivity.class)));
        card = ui.card(body);
        ui.hint(card, Str.s(R.string.thanks));
    }

    private void web(String s) { open(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(s))); }

    /** The one card in the main color, as in the plan. */
    private void turbo(LinearLayout body, Cfg c) {
        LinearLayout card = ui.row(), words = ui.column();
        card.setBackground(ui.shape(ui.p.primary, 26));
        card.setPadding(ui.px(20), ui.px(16), ui.px(18), ui.px(16));
        words.addView(ui.text(Str.s(R.string.turbo), 19, ui.p.onPrimary, true));
        words.addView(ui.text(Str.s(R.string.turbo2), 14, Art.fade(ui.p.onPrimary, 225), false));
        words.setPadding(0, 0, ui.px(12), 0);
        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        Ui.Knob k = ui.new Knob(c.turboSet, ui.p.onPrimary, ui.p.primary, Ui.blend(ui.p.primary, ui.p.onPrimary, .35f));
        card.addView(k, new LinearLayout.LayoutParams(ui.px(56), ui.px(34)));
        card.setContentDescription(Str.s(R.string.turbo));
        card.setOnClickListener(v -> yes("turbo", k.flip() ? 1 : 0));
        body.addView(ui.soft(card), Ui.gap(ui.px(12)));
        card = ui.card(body);
        ui.toggle(card, Str.s(R.string.saver), Str.s(R.string.saver2), c.saver, n -> yes("saver", n));
    }

    private void gestures(LinearLayout body, Cfg c) {
        ui.head(body, Str.s(R.string.gestures));
        LinearLayout card = ui.card(body);
        action(card, Str.s(R.string.double_tap), "tap2", c.tap2);
        action(card, Str.s(R.string.swipe_down), "down", c.down);
        if ((c.tap2 == HomeActivity.LOCK || c.down == HomeActivity.LOCK) && !LockService.ready()) {
            ui.hint(card, Str.s(R.string.lock_about2));
            steps(card, Guide.LOCK);
            space(card);
        }
        card = ui.card(body);
        ui.toggle(card, Str.s(R.string.folder_up), Str.s(R.string.folder_up2), c.folderUp, n -> yes("folderUp", n));
        ui.toggle(card, Str.s(R.string.icon_up), Str.s(R.string.icon_up2), c.iconUp == 1, n -> num("iconUp", n));
        ui.hint(card, Str.s(R.string.up_off));
        card = ui.card(body);
        ui.link(card, Str.s(R.string.swipes), Str.s(SwipeService.ready() ? R.string.swipes_on : R.string.swipes2), () -> go(SWIPES));
        ui.link(card, Str.s(R.string.nav), Str.s(R.string.nav2), this::navigation);
    }

    /** Swipes of our own for phones that leave only buttons to other launchers. */
    private void swipes(LinearLayout body, Cfg c) {
        ui.head(body, Str.s(R.string.swipes));
        LinearLayout card = ui.card(body);
        ui.text(card, Str.s(R.string.swipes_what));
        if (Build.VERSION.SDK_INT >= 31) {
            space(card);
            ui.chips(card, new String[]{Str.s(R.string.way_ours), Str.s(R.string.way_phone)}, c.relay ? 1 : 0, n -> {
                yes("relay", n);
                again();
            });
            ui.hint(card, Str.s(c.relay ? R.string.way_phone2 : R.string.way_ours2));
        }
        if (c.relay) {
            String other = SwipeService.other(this);
            ui.hint(card, other.isEmpty() ? Str.s(R.string.relay_choose) : Str.s(R.string.relay_host_) + label(other));
            if (other.isEmpty()) card.addView(ui.button(Str.s(R.string.choose), true, v -> open(new Intent(Settings.ACTION_HOME_SETTINGS))), Ui.gap(ui.px(12)));
        }
        card = ui.card(body);
        if (SwipeService.ready() && c.relay) {
            ui.text(card, Str.s(R.string.relay_on));
        } else if (SwipeService.ready()) {
            ui.toggle(card, Str.s(R.string.edge_back), Str.s(R.string.edge_back2), c.edgeBack, n -> yes("edgeBack", n));
            ui.toggle(card, Str.s(R.string.edge_home), Str.s(R.string.edge_home2), c.edgeHome, n -> yes("edgeHome", n));
            bar(card, Str.s(R.string.edge_size), "edgeSize", c.edgeSize, 10, 36, " dp");
            ui.hint(card, Str.s(R.string.edge_size2));
        } else {
            ui.hint(card, Str.s(R.string.swipes_how));
            steps(card, c.relay ? Guide.PHONE : Guide.OWN);
        }
        // the buttons can be put away only from a computer
        String maker = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(java.util.Locale.ROOT);
        final boolean mi = maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco");
        if (!c.relay) {
            card = ui.card(body);
            ui.section(card, Str.s(R.string.buttons_off));
            if (mi && SwipeService.secure(this)) ui.toggle(card, Str.s(R.string.buttons_self), Str.s(R.string.buttons_self2), prefs.getBoolean("nobar", false), n -> yes("nobar", n));
            ui.text(card, Str.s(R.string.buttons_off2));
            if (mi && !SwipeService.secure(this)) command(card, Str.s(R.string.buttons_once), "adb shell pm grant com.zatsm1ka.launcheryou android.permission.WRITE_SECURE_SETTINGS");
            command(card, Str.s(R.string.buttons_hide), mi ? "adb shell settings put global force_fsg_nav_bar 1" : "adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural");
            command(card, Str.s(R.string.buttons_show), mi ? "adb shell settings put global force_fsg_nav_bar 0" : "adb shell cmd overlay disable com.android.internal.systemui.navbar.gestural");
            ui.hint(card, Str.s(R.string.buttons_warn));
        }
        if (maker.matches(".*(xiaomi|redmi|poco|tecno|infinix|itel).*")) {
            card = ui.card(body);
            ui.section(card, Str.s(R.string.alive));
            ui.text(card, Str.s(R.string.alive2));
            card.addView(ui.button(Str.s(R.string.app_page), false, v -> appPage()), Ui.gap(ui.px(12)));
        }
    }

    private String label(String pack) {
        try {
            return String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pack, 0)));
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return pack;
        }
    }

    private void command(LinearLayout to, String name, String line) {
        ui.link(to, name, line, () -> {
            ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("LauncherYou", line));
            Toast.makeText(this, Str.s(R.string.command_copied), Toast.LENGTH_LONG).show();
        });
    }

    private void charge(LinearLayout body, Cfg c) {
        ui.head(body, Str.s(R.string.charge));
        LinearLayout card = ui.card(body);
        ui.toggle(card, Str.s(R.string.charge_line), Str.s(R.string.charge_line2), c.charge, n -> yes("charge", n));
        ui.chips(card, new String[]{Str.s(R.string.line_even), Str.s(R.string.line_wave)}, c.chargeLine, n -> num("chargeLine", n));
        space(card);
        ui.chips(card, new String[]{Str.s(R.string.color_launcher), Str.s(R.string.color_green), Str.s(R.string.color_rainbow)}, c.chargeColor, n -> num("chargeColor", n));
        bar(card, Str.s(R.string.line_wide), "chargeWide", c.chargeWide, 2, 16, " dp");
        card.addView(ui.button(Str.s(R.string.try_it), true, v -> ChargeView.show(host, Charge.level(this))), Ui.gap(ui.px(8)));
        if (c.turbo) ui.hint(card, Str.s(R.string.opening_turbo));

        card = ui.card(body);
        ui.toggle(card, Str.s(R.string.charge_sound), Str.s(R.string.charge_sound2), c.chargeSound, n -> yes("chargeSound", n));
        String own = Cfg.state(this).getString("chargeName", "");
        ui.link(card, Str.s(R.string.own_sound), own.isEmpty() ? Str.s(R.string.own_sound2) : own, () -> {
            try {
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), SOUND);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, Str.s(R.string.not_here), Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout two = ui.row();
        two.addView(ui.button(Str.s(R.string.listen), !own.isEmpty() || c.chargeSound, v -> Charge.sound(this)), new LinearLayout.LayoutParams(0, -2, 1));
        if (!own.isEmpty()) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.leftMargin = ui.px(8);
            two.addView(ui.button(Str.s(R.string.usual_sound), false, v -> {
                Cfg.state(this).edit().remove("chargeFile").remove("chargeName").apply();
                again();
            }), lp);
        }
        card.addView(two, Ui.gap(ui.px(10)));
        ui.hint(body, Str.s(R.string.charge_where)).setTextColor(ui.onPage());
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        android.net.Uri file = code == SOUND && result == RESULT_OK && data != null ? data.getData() : null;
        if (file == null) return;
        String name = "";
        try {
            getContentResolver().takePersistableUriPermission(file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException e) {
            android.util.Log.i("LauncherYou", "sound", e);
        }
        try (android.database.Cursor q = getContentResolver().query(file, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst() && !q.isNull(0)) name = q.getString(0);
        } catch (RuntimeException e) {
            android.util.Log.i("LauncherYou", "sound", e);
        }
        Cfg.state(this).edit().putString("chargeFile", file.toString()).putString("chargeName", name.isEmpty() ? Str.s(R.string.own_sound) : name).apply();
        prefs.edit().putBoolean("chargeSound", true).apply();
        again();
        Charge.sound(this);
    }

    /** One gesture: the line shows what it does now, a touch opens the list. */
    private void action(LinearLayout to, String name, String key, int now) {
        final List<String> names = new ArrayList<>(java.util.Arrays.asList(Str.s(R.string.a_none), Str.s(R.string.a_lock), Str.s(R.string.a_shade), Str.s(R.string.a_tiles), Str.s(R.string.a_menu), Str.s(R.string.a_find), Str.s(R.string.a_setup), Str.s(R.string.a_app)));
        String about = names.get(now);
        if (now == HomeActivity.APP) {
            App a = Store.get(this).byKey.get(Cfg.word(prefs, key + "App"));
            if (a != null) about = about + ": " + a.label;
        }
        ui.link(to, name, about, () -> ui.sheet(name, names, null, now, n -> {
            if (n == HomeActivity.APP) {
                scroll.postDelayed(() -> app(name, key), 280);
                return;
            }
            num(key, n);
            again();
        }));
    }

    private void app(String title, String key) {
        final List<App> all = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<Bitmap> icons = new ArrayList<>();
        for (App a : Store.get(this).apps) {
            if (a.hidden) continue;
            all.add(a);
            names.add(a.label);
            icons.add(a.icon);
        }
        ui.sheet(title, names, icons, -1, n -> {
            prefs.edit().putString(key + "App", all.get(n).key).putInt(key, HomeActivity.APP).apply();
            again();
        });
    }

    private void packs() {
        final java.util.Map<String, String> found = Pack.all(this);
        if (found.isEmpty()) {
            Toast.makeText(this, Str.s(R.string.no_packs), Toast.LENGTH_LONG).show();
            return;
        }
        final List<String> names = new ArrayList<>(), ids = new ArrayList<>();
        names.add(Str.s(R.string.no_pack));
        ids.add("");
        for (java.util.Map.Entry<String, String> e : found.entrySet()) {
            names.add(e.getKey());
            ids.add(e.getValue());
        }
        ui.sheet(Str.s(R.string.pack), names, null, Math.max(0, ids.indexOf(Cfg.load(this).pack)), n -> {
            Cfg was = Cfg.load(this);
            SharedPreferences.Editor e = prefs.edit().putString("pack", ids.get(n));
            if (n > 0 && was.look + was.lookMenu > 0) {
                // a pack is seen only with the original icons: they are switched on, the last look is kept for later
                e.putInt("look0", was.look).putInt("lookMenu0", was.lookMenu).putInt("look", Fix.OWN).putInt("lookMenu", Fix.OWN);
                Toast.makeText(this, Str.s(R.string.pack_own), Toast.LENGTH_LONG).show();
            } else if (n == 0 && was.look + was.lookMenu == 0 && prefs.contains("look0")) {
                e.putInt("look", prefs.getInt("look0", 0)).putInt("lookMenu", prefs.getInt("lookMenu0", 0));
            }
            if (n == 0) e.remove("look0").remove("lookMenu0");
            e.apply();
            again();
        });
    }

    private String pack(Cfg c) {
        for (java.util.Map.Entry<String, String> e : Pack.all(this).entrySet()) if (e.getValue().equals(c.pack)) return e.getKey();
        return Str.s(R.string.no_pack);
    }

    private void icons(LinearLayout body, Cfg c) {
        ui.head(body, Str.s(R.string.icons));
        picture = new Sample(true);
        body.addView(picture, height(190));

        // one choice for all of them, the menu may differ
        LinearLayout card = ui.card(body);
        final String[] looks = {Str.s(R.string.original), Str.s(R.string.theme), Str.s(R.string.accent)};
        final LinearLayout low = ui.column();
        ui.section(card, Str.s(R.string.all_icons));
        ui.chips(card, looks, c.look, n -> {
            prefs.edit().putInt("look", n).putInt("lookMenu", n).apply();
            picture.changed(true);
            low.removeAllViews();
            ui.chips(low, looks, n, m -> num("lookMenu", m));
        });
        ui.hint(card, Str.s(R.string.all_icons2));
        TextView only = ui.text(Str.s(R.string.menu_icons), 16.5f, ui.p.text, false);
        only.setPadding(0, ui.px(16), 0, ui.px(8));
        card.addView(only);
        ui.chips(low, looks, c.lookMenu, m -> num("lookMenu", m));
        card.addView(low);
        final List<String> other = new ArrayList<>();
        for (String key : Fix.prefs(this).getAll().keySet()) if (Fix.load(this, key).kind != Fix.SAME) other.add(key);
        if (!other.isEmpty()) {
            card.addView(ui.button(Str.s(R.string.same_all) + " (" + other.size() + ")", false, v -> {
                for (String key : other) {
                    Fix f = Fix.load(this, key);
                    f.kind = Fix.SAME;
                    f.save(this, key);
                }
                Store.get(this).rescan();
                again();
            }), Ui.gap(ui.px(16)));
            ui.hint(card, Str.s(R.string.same_all2));
        }

        card = ui.card(body);
        ui.toggle(card, Str.s(R.string.signs), Str.s(R.string.signs2), c.signs, n -> yes("signs", n));
        ui.toggle(card, Str.s(R.string.detail), Str.s(R.string.detail2), c.detail, n -> yes("detail", n));
        bar(card, Str.s(R.string.icon_size), "icon", c.icon, 60, most(130, 160), "%");
        ui.toggle(card, Str.s(R.string.labels), null, c.labels, n -> yes("labels", n));
        bar(card, Str.s(R.string.label_size), "text", c.text, 10, most(17, 20), "");

        card = ui.card(body);
        ui.section(card, Str.s(R.string.grad));
        final LinearLayout more = ui.column();
        ui.chips(card, new String[]{Str.s(R.string.grad_no), Str.s(R.string.grad_across), Str.s(R.string.grad_down), Str.s(R.string.grad_mid)}, c.grad, n -> {
            num("grad", n);
            more.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
        });
        words(more, R.string.grad_to);
        more.addView(new Hues(c.gradHue, h -> num("gradHue", h)), new LinearLayout.LayoutParams(-1, ui.px(48)));
        more.setVisibility(c.grad == 0 ? View.GONE : View.VISIBLE);
        card.addView(more);
        ui.hint(card, Str.s(R.string.grad2));

        card = ui.card(body);
        ui.section(card, Str.s(R.string.label_look));
        fonts(card, c);
        words(card, R.string.label_color);
        card.addView(new Hues(c.textHue, h -> num("textHue", h)), new LinearLayout.LayoutParams(-1, ui.px(48)));
        ui.hint(card, Str.s(R.string.label_name));

        card = ui.card(body);
        ui.section(card, Str.s(R.string.shape));
        shapes(card, c);
        TextView turns = ui.text(Str.s(R.string.spin), 16.5f, ui.p.text, false);
        turns.setPadding(0, ui.px(14), 0, ui.px(8));
        card.addView(turns);
        ui.chips(card, new String[]{Str.s(R.string.spin_no), Str.s(R.string.spin_some), Str.s(R.string.spin_yes)}, c.spin, n -> num("spin", n));
        ui.hint(card, Str.s(R.string.spin2));

        card = ui.card(body);
        ui.link(card, Str.s(R.string.pack), pack(c), this::packs);
        if (!c.pack.isEmpty() && c.look != Fix.OWN) ui.hint(card, Str.s(R.string.pack_off));
        card = ui.card(body);
        ui.toggle(card, Str.s(R.string.dots), Str.s(R.string.dots2), c.dots, n -> {
            yes("dots", n);
            Dots.wake(this);
            again();
        });
        if (c.dots && !Dots.allowed(this)) {
            ui.hint(card, Str.s(R.string.dots3));
            card.addView(ui.button(Str.s(R.string.allow), true, v -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))), Ui.gap(ui.px(12)));
            space(card);
        }

        card = ui.card(body);
        ui.hint(card, Str.s(R.string.strange));
    }

    /** How apps open: small phones that show it. */
    private void ways(LinearLayout card, Cfg c) {
        int[] names = {R.string.fly_drop, R.string.fly_card, R.string.fly_shape, R.string.fly_mist, R.string.fly_window};
        final Way[] all = new Way[names.length];
        LinearLayout row = ui.row();
        Bitmap icon = null;
        for (App a : Store.get(this).apps) if (icon == null && !a.hidden) icon = a.icon;
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            LinearLayout one = ui.column();
            one.setGravity(Gravity.CENTER_HORIZONTAL);
            all[i] = new Way(i, c, icon, i == c.open);
            one.addView(all[i], new LinearLayout.LayoutParams(ui.px(54), ui.px(100)));
            TextView t = ui.text(Str.s(names[i]), 12.5f, ui.p.text2, false);
            t.setGravity(Gravity.CENTER_HORIZONTAL);
            t.setSingleLine();
            t.setPadding(0, ui.px(4), 0, 0);
            one.addView(t);
            one.setContentDescription(Str.s(names[i]));
            one.setOnClickListener(v -> {
                for (int k = 0; k < all.length; k++) all[k].on(k == n);
                num("open", n);
                all[n].play();
            });
            row.addView(one, new LinearLayout.LayoutParams(0, -2, 1));
        }
        card.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private final class Way extends View {
        private static final float REST = .5f;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF from = new RectF();
        private final Fly fly;
        private final Spring spring = new Spring(.55f, 1, REST, v -> invalidate());
        private boolean on;

        Way(int style, Cfg c, Bitmap icon, boolean on) {
            super(SettingsActivity.this);
            this.on = on;
            fly = new Fly(style, c.shape, icon, ui.p.primary, ui.px(54) / 360f);
            fly.paper = ui.p.primary;
            setClipToOutline(true);
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), ui.px(13)); }
            });
        }

        void on(boolean now) {
            on = now;
            invalidate();
        }

        /** Closes, opens, closes and stops half way again. */
        void play() {
            spring.set(0);
            spring.to(1, 0, () -> spring.to(0, 0, () -> spring.to(REST, 0)));
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            spring.stop();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), s = w * .19f, gap = (w - 4 * s) / 5, v = spring.value;
            c.drawColor(ui.p.card2);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Art.fade(ui.p.text2, Math.round(80 * (1 - .6f * Math.max(0, Math.min(1, v))))));
            for (int row = 0; row < 5; row++) for (int i = 0; i < 4; i++) {
                float x = gap + i * (s + gap), y = h * .08f + row * (s + gap * 2.2f) + (row == 4 ? gap : 0);
                if (row == 4 && i == 1) from.set(x, y, x + s, y + s);
                else c.drawCircle(x + s / 2, y + s / 2, s / 2, paint);
            }
            fly.draw(c, from, w, h, v, false);
            if (!on) return;
            float line = ui.px(3);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(line);
            paint.setColor(ui.p.primary);
            c.drawRoundRect(line / 2, line / 2, w - line / 2, h - line / 2, ui.px(12), ui.px(12), paint);
        }
    }

    /** All shapes with their names, four in a row. */
    private void shapes(LinearLayout card, Cfg c) {
        final int now = c.shape, own = Art.own(c.shapes).length;
        int[] names = {R.string.circle, R.string.square, R.string.cookie, R.string.squircle, R.string.drop, R.string.clover, R.string.flower, R.string.hexagon, R.string.diamond, R.string.arch, R.string.leaf, R.string.bare};
        final ShapeView[] all = new ShapeView[names.length + own];
        LinearLayout row = null;
        for (int i = 0; i < all.length; i++) {
            final int n = i;
            if (i % 4 == 0) card.addView(row = ui.row(), new LinearLayout.LayoutParams(-1, -2));
            LinearLayout one = ui.column();
            one.setGravity(Gravity.CENTER_HORIZONTAL);
            one.setPadding(0, ui.px(6), 0, ui.px(6));
            all[i] = new ShapeView(i, i == now);
            one.addView(all[i], new LinearLayout.LayoutParams(ui.px(54), ui.px(54)));
            String name = i < names.length ? Str.s(names[i]) : Str.s(R.string.own_shape) + " " + (i - names.length + 1);
            TextView t = ui.text(name, 12.5f, ui.p.text2, false);
            t.setGravity(Gravity.CENTER_HORIZONTAL);
            t.setSingleLine();
            t.setPadding(0, ui.px(4), 0, 0);
            one.addView(t);
            one.setContentDescription(name);
            one.setOnClickListener(v -> {
                // a second touch on an own one opens it
                if (n >= Art.SHAPES && all[n].on) {
                    made = n - Art.SHAPES;
                    go(FORM);
                    return;
                }
                for (int k = 0; k < all.length; k++) all[k].on(k == n);
                num("shape", n);
            });
            row.addView(one, new LinearLayout.LayoutParams(0, -2, 1));
        }
        for (int i = all.length; i % 4 != 0; i++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        if (own < Art.OWN) card.addView(ui.button("+ " + Str.s(R.string.own_shape), false, v -> {
            made = -1;
            go(FORM);
        }), Ui.gap(ui.px(10)));
        if (own > 0) ui.hint(card, Str.s(R.string.own_shape2));
    }

    // --- Own shapes

    /** Number of the shape that is changed now, -1 for a new one. */
    private int made = -1;

    private void form(LinearLayout body, Cfg c) {
        ui.head(body, Str.s(R.string.own_shape));
        final int[][] own = Art.own(c.shapes);
        final int[] now = made >= 0 && made < own.length ? own[made].clone() : new int[]{6, 16, 50, 0, 0};
        final Form picture = new Form(now);
        body.addView(picture, height(230));
        LinearLayout card = ui.card(body);
        final int[] names = {R.string.petals, R.string.petal_deep, R.string.roundness, R.string.turned}, most = {16, 45, 100, 359};
        for (int i = 0; i < 4; i++) {
            final int n = i;
            slide(card, Str.s(names[i]), now[i], 0, most[i], i == 0 ? "" : i == 3 ? "°" : "%", v -> {
                now[n] = v;
                picture.invalidate();
            });
        }
        ui.hint(card, Str.s(R.string.round_hint));
        body.addView(ui.button(Str.s(R.string.save), true, v -> {
            List<int[]> all = new ArrayList<>(java.util.Arrays.asList(Art.own(Cfg.load(this).shapes)));
            int at = made >= 0 && made < all.size() ? made : all.size();
            if (at == all.size()) all.add(now);
            else all.set(at, now);
            prefs.edit().putString("shapes", Art.write(all)).putInt("shape", Art.SHAPES + at).apply();
            onBackPressed();
        }), Ui.gap(ui.px(16)));
        if (made >= 0) body.addView(ui.button(Str.s(R.string.delete), false, v -> {
            List<int[]> all = new ArrayList<>(java.util.Arrays.asList(Art.own(Cfg.load(this).shapes)));
            int shape = Cfg.load(this).shape, mine = Art.SHAPES + made;
            if (made < all.size()) all.remove(made);
            prefs.edit().putString("shapes", Art.write(all)).putInt("shape", shape == mine ? Art.COOKIE : shape > mine ? shape - 1 : shape).apply();
            onBackPressed();
        }), Ui.gap(ui.px(8)));
    }

    /** The shape that is being made, large and as it looks on real icons. */
    private final class Form extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] now;

        Form(int[] now) {
            super(SettingsActivity.this);
            this.now = now;
            setBackground(ui.shape(ui.p.card2, 28));
        }

        @Override
        protected void onDraw(Canvas c) {
            float big = ui.px(150), small = ui.px(54), gap = ui.px(28), x = (getWidth() - big - gap - small) / 2, y = (getHeight() - big) / 2;
            one(c, x, y, big, ui.p.primary, ui.p.onPrimary, Art.HOME);
            one(c, x + big + gap, y + ui.px(8), small, ui.p.card, ui.p.primary, Art.CAMERA);
            one(c, x + big + gap, y + big - small - ui.px(8), small, ui.p.primaryC, ui.p.onPrimaryC, Art.NOTE);
        }

        private void one(Canvas c, float x, float y, float s, int plate, int sign, String icon) {
            c.save();
            c.translate(x, y);
            paint.setColor(plate);
            c.drawPath(Art.own(now, s), paint);
            c.restore();
            Art.icon(c, paint, icon, x + s * .28f, y + s * .28f, s * .44f, sign);
        }
    }

    // --- The island

    private void isle(LinearLayout body, Cfg c) {
        ui.head(body, Str.s(R.string.island));
        LinearLayout card = ui.card(body);
        ui.chips(card, new String[]{Str.s(R.string.island_no), Str.s(R.string.island_yes), Str.s(R.string.island_edge)}, c.island, n -> {
            num("island", n);
            Dots.wake(this);
            again();
        });
        card.addView(ui.button(Str.s(R.string.try_it), c.island == 0, v -> IslandService.show(host, Cfg.load(this), Math.max(1, Cfg.load(this).island))), Ui.gap(ui.px(14)));
        if (c.island == 0) return;
        if (!IslandService.ready()) {
            ui.hint(card, Str.s(Guide.enabled(this, IslandService.class) ? R.string.island_stuck : R.string.island_how));
            steps(card, Guide.ISLAND);
        } else {
            ui.hint(card, Str.s(R.string.island_use));
            card.addView(ui.button(Str.s(R.string.guide_show), false, v -> guide(Guide.ISLAND)), Ui.gap(ui.px(12)));
        }

        card = ui.card(body);
        ui.toggle(card, Str.s(R.string.island_music), Str.s(R.string.island_music2), c.islandMusic, n -> yes("islandMusic", n));
        ui.toggle(card, Str.s(R.string.island_charge), Str.s(R.string.island_charge2), c.islandCharge, n -> yes("islandCharge", n));
        ui.toggle(card, Str.s(R.string.island_notes), Str.s(R.string.island_notes2), c.islandNotes, n -> {
            yes("islandNotes", n);
            Dots.wake(this);
        });
        if (!Dots.allowed(this)) {
            ui.hint(card, Str.s(R.string.island_access));
            card.addView(ui.button(Str.s(R.string.allow), true, v -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))), Ui.gap(ui.px(12)));
        }

        card = ui.card(body);
        ui.toggle(card, Str.s(R.string.island_idle), Str.s(R.string.island_idle2), c.islandIdle, n -> yes("islandIdle", n));
        bar(card, Str.s(R.string.island_wide), "islandWide", c.islandWide, 0, 100, "%");
        bar(card, Str.s(R.string.island_down), "islandDown", c.islandDown, -24, 40, " dp");
    }

    void appPage() { open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", getPackageName(), null))); }

    // --- Quick buttons

    private void quick(LinearLayout body, Cfg c) {
        ui.head(body, Str.s(R.string.quicks));
        for (int part = 0; part < 2; part++) {
            final String key = part == 0 ? "quickApp" : "quickDesk";
            int[] names = part == 0 ? Quick.APP_NAMES : Quick.DESK_NAMES;
            LinearLayout card = ui.card(body);
            ui.section(card, Str.s(part == 0 ? R.string.quick_app : R.string.quick_desk));
            for (int i = 0; i < names.length; i++) {
                final int n = i;
                ui.toggle(card, Str.s(names[i]), null, Quick.has(part == 0 ? c.quickApp : c.quickDesk, i), on -> {
                    Cfg now = Cfg.load(this);
                    int set = key.equals("quickApp") ? now.quickApp : now.quickDesk;
                    num(key, on == 1 ? set | 1 << n : set & ~(1 << n));
                });
            }
            ui.hint(card, Str.s(part == 0 ? R.string.quick_app2 : R.string.quick_desk2));
        }
    }

    // --- Names of the apps

    private void words(LinearLayout to, int s) {
        TextView t = ui.text(Str.s(s), 16.5f, ui.p.text, false);
        t.setPadding(0, ui.px(16), 0, ui.px(4));
        to.addView(t);
    }

    /** Every typeface is written in itself. */
    private void fonts(LinearLayout card, Cfg c) {
        int[] names = {R.string.font_usual, R.string.font_thin, R.string.font_fat, R.string.font_slim, R.string.font_serif, R.string.font_mono, R.string.font_fun, R.string.font_hand};
        final TextView[] all = new TextView[names.length];
        LinearLayout row = null;
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            if (i % 4 == 0) card.addView(row = ui.row(), Ui.gap(ui.px(i == 0 ? 0 : 8)));
            TextView t = all[i] = ui.text(Str.s(names[i]), 14.5f, i == c.font ? ui.p.onPrimary : ui.p.text, false);
            t.setTypeface(Cfg.face(i));
            t.setSingleLine();
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(ui.px(48));
            t.setBackground(ui.shape(i == c.font ? ui.p.primary : ui.p.card2, 18));
            t.setOnClickListener(v -> {
                for (int k = 0; k < all.length; k++) {
                    all[k].setTextColor(k == n ? ui.p.onPrimary : ui.p.text);
                    all[k].setBackground(ui.shape(k == n ? ui.p.primary : ui.p.card2, 18));
                }
                num("font", n);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i % 4 > 0) lp.leftMargin = ui.px(8);
            row.addView(t, lp);
        }
    }

    private final class ShapeView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int shape;
        private boolean on;

        ShapeView(int shape, boolean on) {
            super(SettingsActivity.this);
            this.shape = shape;
            this.on = on;
        }

        void on(boolean now) {
            if (on == now) return;
            on = now;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = getWidth() - ui.px(8), g = s * (shape == Art.NONE ? .62f : .44f);
            c.translate(ui.px(4), ui.px(4));
            if (shape != Art.NONE) {
                paint.setColor(on ? ui.p.primary : ui.p.card2);
                c.drawPath(Art.plate(shape, s), paint);
            } else if (on) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(ui.px(2.5f));
                paint.setColor(ui.p.primary);
                c.drawPath(Art.plate(Art.SQUIRCLE, s), paint);
                paint.setStyle(Paint.Style.FILL);
            }
            Art.icon(c, paint, Art.HOME, (s - g) / 2, (s - g) / 2, g, on && shape != Art.NONE ? ui.p.onPrimary : ui.p.primary);
        }
    }

    private void grid(LinearLayout body, Cfg c) {
        ui.head(body, Str.s(R.string.grid));
        LinearLayout tabs = ui.column();
        ui.chips(tabs, new String[]{Str.s(R.string.desk), Str.s(R.string.menu)}, menu ? 1 : 0, n -> {
            menu = n == 1;
            again();
        });
        body.addView(tabs, Ui.gap(ui.px(8)));
        picture = new Sample(false);
        body.addView(picture, height(330));

        LinearLayout card = ui.card(body);
        if (menu) {
            step(card, Str.s(R.string.columns), "drawerCols", c.drawerCols, 3, most(7, Cfg.MOST));
        } else {
            step(card, Str.s(R.string.columns), "cols", c.cols, 3, most(7, Cfg.MOST));
            step(card, Str.s(R.string.rows), "rows", c.rows, 4, 9);
            step(card, Str.s(R.string.dock_icons), "dock", c.dock, 3, most(7, Cfg.MOST));
        }
        bar(card, Str.s(R.string.edge), "side", c.side, 0, 40, " dp");
        if (menu) return;
        bar(card, Str.s(R.string.dock_up), "dockUp", c.dockUp, 0, 80, " dp");
        card = ui.card(body);
        ui.toggle(card, Str.s(R.string.dock_card), null, c.card, n -> yes("card", n));
        ui.toggle(card, Str.s(R.string.fix_screen), Str.s(R.string.fix_screen2), c.fixed, n -> yes("fixed", n));
        ui.toggle(card, Str.s(R.string.half), Str.s(R.string.half2), c.half, n -> yes("half", n));
    }

    /** Tablets have room for more. */
    private int most(int phone, int tablet) { return Cfg.wide(this) ? tablet : phone; }

    private LinearLayout.LayoutParams height(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ui.px(dp));
        lp.topMargin = ui.px(12);
        return lp;
    }

    private void space(LinearLayout to) { to.addView(new View(this), new LinearLayout.LayoutParams(-1, ui.px(8))); }

    // --- Live picture

    /** What the chosen numbers look like: four real icons or a small phone with the grid. */
    private final class Sample extends View {
        private final boolean icons;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final List<App> apps = new ArrayList<>();
        private final List<Drawable> raw = new ArrayList<>();
        private final List<Bitmap> ready = new ArrayList<>();
        private String made = "";
        private Cfg c = Cfg.load(SettingsActivity.this);
        private Bitmap wall;
        private final Spring bump = new Spring(.42f, .52f, 1, v -> invalidate());

        Sample(boolean icons) {
            super(SettingsActivity.this);
            this.icons = icons;
            if (!icons) return;
            Store s = Store.get(SettingsActivity.this);
            for (Item i : s.items) if (!i.widget && !i.folder && apps.size() < 4 && s.byKey.get(i.key) != null && !apps.contains(s.byKey.get(i.key))) apps.add(s.byKey.get(i.key));
            for (App a : s.apps) if (apps.size() < 4 && !apps.contains(a) && !a.hidden) apps.add(a);
            for (App a : apps) raw.add(s.raw(a));
            if (c.pack.isEmpty()) return;
            // a pack is read for a while: the icons change when it is ready
            new Thread(() -> {
                s.dress(c);
                post(() -> {
                    made = "";
                    invalidate();
                });
            }).start();
        }

        void changed(boolean jump) {
            c = Cfg.load(SettingsActivity.this);
            if (jump && !c.turbo) {
                bump.value = .86f;
                bump.to(1, 0);
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (getWidth() == 0) return;
            if (wall == null) {
                wall = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
                Preset.wall(new Canvas(wall), getWidth(), getHeight(), ui.p.primaryC, Ui.blend(ui.p.primaryC, ui.p.primary, .28f), ui.p.third);
            }
            if (icons) four(canvas);
            else phone(canvas);
        }

        private void clipWall(Canvas c, RectF r, float round) {
            paint.setShader(new android.graphics.BitmapShader(wall, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
            paint.setColor(0xFF000000);
            c.drawRoundRect(r, round, round, paint);
            paint.setShader(null);
        }

        private void four(Canvas canvas) {
            clipWall(canvas, new RectF(0, 0, getWidth(), getHeight()), ui.px(28));
            String now = Art.key(c.shape) + " " + c.look + " " + c.hue + c.detail + c.signs + c.grad + "." + c.gradHue;
            if (!now.equals(made)) {
                made = now;
                ready.clear();
                for (int i = 0; i < raw.size(); i++) ready.add(Store.get(SettingsActivity.this).face(apps.get(i).name, raw.get(i), ui.px(74), c, c.look, new Fix(), Look.icons(SettingsActivity.this, c)));
            }
            float cell = getWidth() / 4f, s = Math.min(cell * .94f, ui.px(56) * c.icon / 100f) * bump.value, line = c.labels ? ui.px(c.text) * 1.35f + ui.px(6) : 0;
            for (int i = 0; i < ready.size(); i++) {
                float x = cell * (i + .5f), y = (getHeight() - line) / 2f;
                paint.setColor(0xFF000000);
                canvas.drawBitmap(ready.get(i), null, new RectF(x - s / 2, y - s / 2, x + s / 2, y + s / 2), paint);
                if (!c.labels) continue;
                android.text.TextPaint t = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
                t.setTextSize(ui.px(c.text));
                t.setTextAlign(Paint.Align.CENTER);
                t.setTypeface(c.face());
                t.setColor(c.textHue < 0 ? ui.p.onPrimaryC : Tone.of(Tone.lch(ui.p.onPrimaryC)[0] > 50 ? 86 : 30, c.textHue == 360 ? 0 : 42, Math.toRadians(c.textHue)));
                canvas.drawText(android.text.TextUtils.ellipsize(apps.get(i).label, t, cell - ui.px(4), android.text.TextUtils.TruncateAt.END).toString(), x, y + ui.px(56) * c.icon / 200f + ui.px(5) + ui.px(c.text), t);
            }
        }

        private void block(Canvas canvas, RectF r, boolean main, String text, float size) {
            paint.setColor(main ? ui.p.primary : ui.p.card);
            canvas.drawRoundRect(r, ui.px(11), ui.px(11), paint);
            paint.setColor(main ? ui.p.onPrimary : ui.p.primary);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(size);
            paint.setFakeBoldText(true);
            canvas.drawText(text, r.centerX(), r.centerY() + size * .36f, paint);
        }

        private void phone(Canvas canvas) {
            boolean tablet = Cfg.wide(SettingsActivity.this);
            boolean land = tablet && getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            float maxH = getHeight() - ui.px(8);
            float w = tablet ? Math.min(getWidth() - ui.px(24), maxH * (land ? 1.38f : .66f)) : maxH * .52f;
            float h = land ? Math.min(maxH, w / 1.38f) : maxH;
            float x0 = (getWidth() - w) / 2, y0 = (getHeight() - h) / 2;
            RectF body = new RectF(x0, y0, x0 + w, y0 + h);
            paint.setColor(ui.p.dark ? 0xFF000000 : ui.p.text);
            canvas.drawRoundRect(body.left - ui.px(6), body.top - ui.px(4), body.right + ui.px(6), body.bottom + ui.px(4), ui.px(30), ui.px(30), paint);
            clipWall(canvas, body, ui.px(25));
            float side = c.side * w / 390f, k = bump.value;
            paint.setColor(ui.p.card);
            if (menu) {
                canvas.drawRoundRect(x0 + ui.px(12), y0 + ui.px(14), x0 + w - ui.px(12), y0 + ui.px(34), ui.px(10), ui.px(10), paint);
                float uw = (w - 2 * side) / c.drawerCols, uh = uw * 1.16f, s = Math.min(uw * .7f, ui.px(30)) * c.icon / 100f * k;
                for (float y = y0 + ui.px(44); y + uh < y0 + h - ui.px(6); y += uh) for (int i = 0; i < c.drawerCols; i++) canvas.drawCircle(x0 + side + uw * (i + .5f), y + uh / 2, Math.min(s, uh * .8f) / 2, paint);
                return;
            }
            float up = c.dockUp * w / 390f, low = ui.px(38), top = y0 + ui.px(12), uw = (w - 2 * side) / c.cols, uh = (h - ui.px(24) - low - up) / c.rows, g = ui.px(3);
            // two widgets in three rows: one and a half each, or one and two
            float first = c.half ? 1.5f : 1;
            block(canvas, new RectF(x0 + side + g, top + g, x0 + w - side - g, top + uh * first - g), false, "17:45", Math.min(ui.px(18), uh * .6f));
            block(canvas, new RectF(x0 + side + g, top + uh * first + g, x0 + w - side - g, top + uh * 3 - g), true, "64%", Math.min(ui.px(18), uh * .6f));
            float s = Math.min(uw, uh) * .74f * Math.min(1.25f, c.icon / 100f) * k;
            paint.setColor(ui.p.card);
            for (int r = 3; r < c.rows; r++) for (int i = 0; i < c.cols; i++) canvas.drawCircle(x0 + side + uw * (i + .5f), top + uh * (r + .5f), s / 2, paint);
            float dy = y0 + h - ui.px(8) - low - up;
            if (c.card) canvas.drawRoundRect(x0 + ui.px(8), dy, x0 + w - ui.px(8), dy + low - ui.px(4), ui.px(14), ui.px(14), paint);
            float dw = (w - ui.px(24)) / c.dock, ds = Math.min(dw * .76f, ui.px(24)) * k;
            for (int i = 0; i < c.dock; i++) {
                paint.setColor(c.card ? ui.p.primaryC : ui.p.card);
                canvas.drawCircle(x0 + ui.px(12) + dw * (i + .5f), dy + low / 2 - ui.px(2), ds / 2, paint);
            }
        }
    }

    /** Ready colors and a strip with all of them. */
    private final class Colors extends View {
        private final int[] ready = {-1, 360, 25, 55, 85, 130, 165, 210, 250, 285, 315, 350};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Pal phone = Look.phone(SettingsActivity.this);
        private int hue;
        private boolean strip;

        Colors(int hue) {
            super(SettingsActivity.this);
            this.hue = hue;
            setContentDescription(Str.s(R.string.color));
        }

        private float r() { return Math.min(getWidth() / 6f, ui.px(56)) * .40f; }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth() / 6f, row = ui.px(56), r = r();
            for (int i = 0; i < ready.length; i++) {
                float x = w * (i % 6 + .5f), y = row * (i / 6 + .5f);
                Pal sys = phone;
                int[] two = ready[i] < 0 ? new int[]{sys.card2, sys.primary} : Look.tint(ready[i], sys.dark);
                if (hue == ready[i]) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(ui.px(2.5f));
                    paint.setColor(ui.p.primary);
                    c.drawCircle(x, y, r + ui.px(4), paint);
                    paint.setStyle(Paint.Style.FILL);
                }
                paint.setColor(two[1]);
                c.drawCircle(x, y, r, paint);
                paint.setColor(two[0]);
                if (ready[i] >= 0) {
                    c.drawArc(x - r, y - r, x + r, y + r, 90, 180, true, paint);
                } else {
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(r);
                    paint.setFakeBoldText(true);
                    c.drawText("A", x, y + r * .36f, paint);
                }
            }
            float top = row * 2 + ui.px(20), h = ui.px(24), in = ui.px(12), all = getWidth() - 2 * in;
            int n = 72;
            int[] colors = new int[n + 1];
            for (int i = 0; i <= n; i++) colors[i] = Tone.of(60, 60, Math.toRadians(359.0 * i / n));
            paint.setColor(0xFF000000);
            paint.setShader(new android.graphics.LinearGradient(in, 0, in + all, 0, colors, null, android.graphics.Shader.TileMode.CLAMP));
            c.drawRoundRect(in, top, in + all, top + h, h / 2, h / 2, paint);
            paint.setShader(null);
            if (hue < 0 || hue > 359) return;
            float x = in + all * hue / 359f;
            paint.setColor(ui.p.card);
            c.drawCircle(x, top + h / 2, ui.px(17), paint);
            paint.setColor(Tone.of(60, 60, Math.toRadians(hue)));
            c.drawCircle(x, top + h / 2, ui.px(13), paint);
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            float row = ui.px(56);
            int n = e.getActionMasked();
            if (n == android.view.MotionEvent.ACTION_DOWN) {
                strip = e.getY() > row * 2;
                if (strip) getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (strip) {
                float in = ui.px(12);
                set(Math.round(359 * Math.max(0, Math.min(1, (e.getX() - in) / (getWidth() - 2 * in)))), n == android.view.MotionEvent.ACTION_UP);
            } else if (n == android.view.MotionEvent.ACTION_UP) {
                int i = Math.min(5, Math.max(0, (int) (e.getX() / (getWidth() / 6f)))) + 6 * Math.min(1, Math.max(0, (int) (e.getY() / row)));
                set(ready[i], true);
            }
            return true;
        }

        private void set(int to, boolean done) {
            hue = to;
            invalidate();
            if (!done) return;
            num("hue", to);
            again();
        }
    }

    /** One line of hues: "A" for the usual color, grey, then all the others. */
    private final class Hues extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Ui.Pick pick;
        private int hue;
        private boolean strip;

        Hues(int hue, Ui.Pick pick) {
            super(SettingsActivity.this);
            this.hue = hue;
            this.pick = pick;
            setContentDescription(Str.s(R.string.color));
        }

        private float from() { return ui.px(96); }

        private android.graphics.Bitmap rainbow;

        /** Drawn once and then shown as a picture: a gradient of so many colors on every frame is hard on the graphics of some phones. */
        private android.graphics.Bitmap rainbow(int w, int h) {
            int[] line = new int[w];
            for (int i = 0; i < w; i++) line[i] = Tone.of(62, 58, Math.toRadians(359 * Math.max(0, Math.min(1, (i - h / 2f) / (w - h)))));
            android.graphics.Bitmap flat = android.graphics.Bitmap.createBitmap(line, w, 1, android.graphics.Bitmap.Config.ARGB_8888), out = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            Path round = new Path();
            round.addRoundRect(0, 0, w, h, h / 2f, h / 2f, Path.Direction.CW);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new android.graphics.BitmapShader(flat, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
            c.drawPath(round, p);
            return out;
        }

        private void dot(Canvas c, float x, int color, boolean on) {
            float y = getHeight() / 2f, r = ui.px(15);
            if (on) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(ui.px(2.5f));
                paint.setColor(ui.p.primary);
                c.drawCircle(x, y, r + ui.px(4), paint);
                paint.setStyle(Paint.Style.FILL);
            }
            paint.setColor(color);
            c.drawCircle(x, y, r, paint);
        }

        @Override
        protected void onDraw(Canvas c) {
            float y = getHeight() / 2f, h = ui.px(24), a = from(), b = getWidth() - ui.px(18);
            dot(c, ui.px(22), ui.p.card2, hue < 0);
            paint.setColor(ui.p.primary);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(ui.px(16));
            paint.setFakeBoldText(true);
            c.drawText("A", ui.px(22), y + ui.px(5.7f), paint);
            dot(c, ui.px(64), 0xFF8E8E93, hue == 360);
            if (rainbow == null || rainbow.getWidth() != Math.round(b - a + h)) rainbow = rainbow(Math.round(b - a + h), Math.round(h));
            c.drawBitmap(rainbow, a - h / 2, y - h / 2, null);
            if (hue < 0 || hue > 359) return;
            float x = a + (b - a) * hue / 359f;
            paint.setColor(ui.p.card);
            c.drawCircle(x, y, ui.px(16), paint);
            paint.setColor(Tone.of(62, 58, Math.toRadians(hue)));
            c.drawCircle(x, y, ui.px(12), paint);
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            int n = e.getActionMasked();
            float x = e.getX();
            if (n == android.view.MotionEvent.ACTION_DOWN) {
                strip = x > from() - ui.px(14);
                if (strip) getParent().requestDisallowInterceptTouchEvent(true);
            }
            if (strip) hue = Math.round(359 * Math.max(0, Math.min(1, (x - from()) / (getWidth() - ui.px(18) - from()))));
            else if (n == android.view.MotionEvent.ACTION_UP) hue = x < ui.px(43) ? -1 : 360;
            invalidate();
            if (n == android.view.MotionEvent.ACTION_UP) pick.pick(hue);
            return true;
        }
    }

    // --- Parts

    private void num(String key, int v) {
        prefs.edit().putInt(key, v).apply();
        if (picture != null) picture.changed(true);
    }

    private void yes(String key, int on) {
        prefs.edit().putBoolean(key, on == 1).apply();
        if (picture != null) picture.changed(true);
    }

    private void step(LinearLayout to, String name, String key, int start, int min, int max) {
        LinearLayout r = ui.row();
        r.setPadding(0, ui.px(4), 0, ui.px(4));
        r.addView(ui.text(name, 16.5f, ui.p.text, false), new LinearLayout.LayoutParams(0, -2, 1));
        final int[] now = {start};
        TextView n = ui.text(String.valueOf(start), 20, ui.p.primary, true);
        n.setGravity(Gravity.CENTER);
        final Spring roll = new Spring(.34f, .6f, 0, v -> {
            n.setTranslationY(v * ui.px(16));
            n.setAlpha(Math.max(0, 1 - Math.abs(v) * .9f));
        });
        TextView[] both = new TextView[2];
        for (int i = 0; i < 2; i++) {
            final int add = i == 0 ? -1 : 1;
            both[i] = ui.button(i == 0 ? "−" : "+", false, v -> {
                if (now[0] + add < min || now[0] + add > max) return;
                now[0] += add;
                n.setText(String.valueOf(now[0]));
                if (!Cfg.load(this).turbo) {
                    // the new number rolls in from the side it comes from
                    roll.value = add;
                    roll.to(0, 0);
                }
                num(key, now[0]);
            });
            both[i].setContentDescription(name + (i == 0 ? Str.s(R.string._less) : Str.s(R.string._more)));
            both[i].setPadding(0, ui.px(10), 0, ui.px(10));
        }
        r.addView(both[0], new LinearLayout.LayoutParams(ui.px(52), ui.px(48)));
        r.addView(n, new LinearLayout.LayoutParams(ui.px(48), -2));
        r.addView(both[1], new LinearLayout.LayoutParams(ui.px(52), ui.px(48)));
        to.addView(r);
    }

    private void bar(LinearLayout to, String name, String key, int now, int min, int max, String unit) {
        slide(to, name, now, min, max, unit, n -> {
            prefs.edit().putInt(key, n).apply();
            if (picture != null) picture.changed(false);
        });
    }

    private void slide(LinearLayout to, String name, int now, int min, int max, String unit, Ui.Pick pick) {
        LinearLayout r = ui.row();
        r.setPadding(0, ui.px(12), 0, 0);
        r.addView(ui.text(name, 16.5f, ui.p.text, false), new LinearLayout.LayoutParams(0, -2, 1));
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
            public void onProgressChanged(SeekBar b, int n, boolean user) {
                value.setText(n + min + unit);
                if (user) pick.pick(n + min);
            }

            @Override
            public void onStartTrackingTouch(SeekBar b) {}

            @Override
            public void onStopTrackingTouch(SeekBar b) {}
        });
        to.addView(bar);
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private boolean ours() { return WelcomeActivity.main(this); }

    private boolean tried(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    void open(Intent i) {
        if (!tried(i)) Toast.makeText(this, Str.s(R.string.not_here), Toast.LENGTH_LONG).show();
    }
}

package com.zatsm1ka.launcheryou;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** How to switch on what Android does not let an app switch on by itself: step by step, and every step knows whether it is done. */
final class Guide {
    static final int MAIN = 0, OWN = 1, PHONE = 2, ISLAND = 3, LOCK = 4, DOTS = 5;
    static final int[] NAMES = {R.string.guide_main, R.string.guide_own, R.string.guide_phone, R.string.guide_island, R.string.guide_lock, R.string.guide_dots};
    private static final int NO = 0, YES = 1, NOBODY_KNOWS = 2;

    private static final class Step {
        final String name, text;
        final int done;
        String button, where, what;
        Runnable go;

        Step(String name, String text, int done) {
            this.name = name;
            this.text = text;
            this.done = done;
        }

        Step button(int s, Runnable go) {
            button = Str.s(s);
            this.go = go;
            return this;
        }

        /** A small picture of the screen that opens: its title and the line to look for. */
        Step show(String where, String what) {
            this.where = where;
            this.what = what;
            return this;
        }
    }

    private final SettingsActivity a;
    private final Cfg c;
    private final List<Step> steps = new ArrayList<>();

    private Guide(SettingsActivity a) {
        this.a = a;
        c = Cfg.load(a);
    }

    static boolean fits(int topic) { return topic != PHONE || Build.VERSION.SDK_INT >= 31; }

    // --- What is known about this phone

    private static String maker() { return (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase(Locale.ROOT); }

    private static boolean made(String names) { return maker().matches(".*(" + names + ").*"); }

    /** Phones that draw an island of their own. */
    static boolean island() { return made("tecno|infinix|itel|xiaomi|redmi|poco|realme|oppo|oneplus|vivo|iqoo|honor"); }

    /** Switched on in the settings of the phone; whether it also runs is another question. */
    static boolean enabled(Context c, Class<?> service) {
        String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName n = new ComponentName(c, service);
        return s != null && (":" + s + ":").contains(":" + n.flattenToString() + ":") || s != null && (":" + s + ":").contains(":" + n.flattenToShortString() + ":");
    }

    static boolean free(Context c) { return ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(c.getPackageName()); }

    /** The list of accessibility services; on many phones it scrolls to ours and blinks. */
    static Intent services(Context c, Class<?> service) {
        String n = new ComponentName(c, service).flattenToString();
        Bundle b = new Bundle();
        b.putString(":settings:fragment_args_key", n);
        return new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).putExtra(":settings:fragment_args_key", n).putExtra(":settings:show_fragment_args", b);
    }

    // --- Steps

    private static int is(boolean v) { return v ? YES : NO; }

    private void service(Class<?> service, boolean runs, int name) {
        boolean stuck = !runs && enabled(a, service);
        String n = Str.s(name), list = Str.s(made("samsung") ? R.string.guide_list_samsung : R.string.guide_list);
        steps.add(new Step(Str.s(R.string.guide_service) + Str.s(R.string.guide_q).replace("#", n), Str.s(stuck ? R.string.guide_stuck : R.string.guide_service2).replace("#", list).replace("@", n), is(runs))
                .button(R.string.guide_open, () -> a.open(services(a, service))).show(list, n));
        if (Build.VERSION.SDK_INT >= 33) steps.add(new Step(Str.s(R.string.guide_limit), Str.s(R.string.guide_limit2), runs || stuck ? YES : NOBODY_KNOWS)
                .button(R.string.app_page, a::appPage));
    }

    private void alive() {
        int text = made("xiaomi|redmi|poco") ? R.string.guide_alive_mi : made("samsung") ? R.string.guide_alive_samsung : made("tecno|infinix|itel") ? R.string.guide_alive_tecno : R.string.guide_alive2;
        steps.add(new Step(Str.s(R.string.guide_alive), Str.s(text), free(a) ? YES : NOBODY_KNOWS).button(R.string.app_page, a::appPage));
    }

    private void notices() {
        steps.add(new Step(Str.s(R.string.guide_notes), Str.s(R.string.guide_notes2), is(Dots.allowed(a)))
                .button(R.string.allow, () -> a.open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).show(Str.s(R.string.guide_notes_list), "LauncherYou"));
    }

    private void fill(int topic) {
        boolean main = WelcomeActivity.main(a);
        switch (topic) {
            case MAIN:
                steps.add(new Step(Str.s(R.string.guide_choose), Str.s(R.string.guide_choose2), is(main)).button(R.string.choose, () -> a.open(new Intent(Settings.ACTION_HOME_SETTINGS))).show(Str.s(R.string.guide_home_list), "LauncherYou"));
                alive();
                if (main) steps.add(new Step(Str.s(R.string.guide_lost), Str.s(R.string.guide_lost2), NOBODY_KNOWS));
                break;
            case OWN:
                steps.add(new Step(Str.s(R.string.guide_need), Str.s(R.string.guide_need2), NOBODY_KNOWS));
                if (c.relay) steps.add(new Step(Str.s(R.string.guide_ours), Str.s(R.string.way_ours2), NO).button(R.string.turn_on, () -> a.set("relay", false)));
                service(SwipeService.class, SwipeService.ready(), R.string.swipes_name);
                steps.add(new Step(Str.s(R.string.guide_try), Str.s(R.string.guide_try_own), NOBODY_KNOWS));
                alive();
                steps.add(new Step(Str.s(R.string.buttons_off), Str.s(R.string.guide_buttons), SwipeService.bare(a) ? YES : NOBODY_KNOWS).button(R.string.guide_more, () -> a.go(SettingsActivity.SWIPES)));
                break;
            case PHONE: {
                String other = SwipeService.other(a);
                steps.add(new Step(Str.s(R.string.guide_mode), Str.s(R.string.guide_mode2), is(c.relay)).button(R.string.turn_on, () -> a.set("relay", true)));
                steps.add(new Step(Str.s(R.string.guide_host), Str.s(R.string.guide_host2), is(!other.isEmpty())).button(R.string.choose, () -> a.open(new Intent(Settings.ACTION_HOME_SETTINGS))));
                service(SwipeService.class, SwipeService.ready(), R.string.swipes_name);
                steps.add(new Step(Str.s(R.string.guide_nav), Str.s(R.string.guide_nav2), is(SwipeService.phone(a))).button(R.string.guide_open, a::navigation));
                steps.add(new Step(Str.s(R.string.guide_try), Str.s(R.string.guide_try_phone), NOBODY_KNOWS));
                alive();
                break;
            }
            case ISLAND:
                steps.add(new Step(Str.s(R.string.guide_form), Str.s(R.string.guide_form2), is(c.island > 0)).button(R.string.turn_on, () -> a.set("island", 1)));
                service(IslandService.class, IslandService.ready(), R.string.island_name);
                notices();
                steps.add(new Step(Str.s(R.string.guide_place), Str.s(R.string.guide_place2), NOBODY_KNOWS).button(R.string.guide_more, () -> a.go(SettingsActivity.ISLE)));
                if (island()) steps.add(new Step(Str.s(R.string.guide_two), Str.s(made("tecno|infinix|itel") ? R.string.guide_two_tecno : R.string.guide_two2), NOBODY_KNOWS).button(R.string.guide_phone_settings, () -> a.open(new Intent(Settings.ACTION_SETTINGS))));
                if (c.islandNotes) steps.add(new Step(Str.s(R.string.guide_double), Str.s(made("samsung") ? R.string.guide_double_samsung : R.string.guide_double2), NOBODY_KNOWS).button(R.string.guide_phone_settings, () -> a.open(new Intent(Settings.ACTION_SETTINGS))));
                alive();
                break;
            case LOCK:
                steps.add(new Step(Str.s(R.string.guide_tap), Str.s(R.string.guide_tap2), is(c.tap2 == HomeActivity.LOCK || c.down == HomeActivity.LOCK)).button(R.string.turn_on, () -> a.set("tap2", HomeActivity.LOCK)));
                service(LockService.class, LockService.ready(), R.string.app_name);
                steps.add(new Step(Str.s(R.string.guide_try), Str.s(R.string.guide_try_lock), NOBODY_KNOWS));
                break;
            case DOTS:
                steps.add(new Step(Str.s(R.string.guide_dots_on), Str.s(R.string.dots2), is(c.dots)).button(R.string.turn_on, () -> a.set("dots", true)));
                notices();
                if (Build.VERSION.SDK_INT >= 33) steps.add(new Step(Str.s(R.string.guide_limit), Str.s(R.string.guide_limit2), Dots.allowed(a) ? YES : NOBODY_KNOWS).button(R.string.app_page, a::appPage));
                alive();
                break;
        }
    }

    /** How many steps are still to be done. 0 when everything is ready. */
    static int left(SettingsActivity a, int topic) {
        Guide g = new Guide(a);
        g.fill(topic);
        int n = 0;
        for (Step s : g.steps) if (s.done == NO) n++;
        return n;
    }

    static void build(SettingsActivity a, Ui ui, LinearLayout body, int topic) {
        Guide g = new Guide(a);
        g.fill(topic);
        int left = left(a, topic);
        ui.hint(body, left == 0 ? Str.s(R.string.guide_ready) : Str.s(R.string.guide_left) + left).setTextColor(ui.onPage());
        boolean now = false;
        for (int i = 0; i < g.steps.size(); i++) {
            Step s = g.steps.get(i);
            // the first one that is not done is the one to do now
            boolean next = !now && s.done == NO;
            now |= next;
            LinearLayout card = ui.card(body), row = ui.row();
            row.setGravity(Gravity.TOP);
            TextView t = ui.text(String.valueOf(i + 1), 16, next ? ui.p.onPrimary : ui.p.onSecond, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(ui.shape(next ? ui.p.primary : ui.p.second, 17));
            View mark = s.done == YES ? new Tick(a, ui.p.primary, ui.p.onPrimary) : t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ui.px(34), ui.px(34));
            lp.rightMargin = ui.px(14);
            row.addView(mark, lp);
            LinearLayout words = ui.column();
            words.addView(ui.text(s.name, 17, ui.p.text, true));
            TextView about = ui.text(s.text, 14.5f, ui.p.text2, false);
            about.setPadding(0, ui.px(4), 0, 0);
            words.addView(about);
            row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            row.setContentDescription((i + 1) + ". " + s.name + (s.done == YES ? ", " + Str.s(R.string.guide_done) : ""));
            card.addView(row);
            if (s.done == YES) continue;
            if (s.what != null) card.addView(new Sketch(a, ui, s.where, s.what), sized(ui.px(132), ui.px(12)));
            if (s.button != null) card.addView(ui.button(s.button, next, v -> s.go.run()), Ui.gap(ui.px(12)));
        }
    }

    private static LinearLayout.LayoutParams sized(int h, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, h);
        lp.topMargin = top;
        return lp;
    }

    private static final class Tick extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int back, front;

        Tick(Context c, int back, int front) {
            super(c);
            this.back = back;
            this.front = front;
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = getWidth();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(back);
            c.drawCircle(s / 2, s / 2, s / 2, paint);
            paint.setColor(front);
            paint.setStrokeWidth(s * .085f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(s * .30f, s * .52f, s * .44f, s * .66f, paint);
            c.drawLine(s * .44f, s * .66f, s * .71f, s * .37f, paint);
        }
    }

    /** What the screen of the phone looks like, and a finger that touches the right line. It plays three times and stands then. */
    private static final class Sketch extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Ui ui;
        private final String where, what;
        private long from;

        Sketch(Context c, Ui ui, String where, String what) {
            super(c);
            this.ui = ui;
            this.where = where;
            this.what = what;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        private static float step(float t, float a, float b) {
            float v = Math.max(0, Math.min(1, (t - a) / (b - a)));
            return v * v * (3 - 2 * v);
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = ui.dp, w = getWidth(), h = getHeight();
            long now = android.os.SystemClock.uptimeMillis();
            if (from == 0) from = now;
            float time = (now - from) / 1000f;
            boolean stands = time > 7.8f || Cfg.load(getContext()).turbo;
            float t = stands ? 1.9f : time % 2.6f, on = step(t, 1.0f, 1.25f), press = step(t, .8f, 1) * (1 - step(t, 1.1f, 1.35f));
            paint.setColor(ui.p.card2);
            c.drawRoundRect(0, 0, w, h, 18 * d, 18 * d, paint);
            text.setTextSize(13 * d);
            text.setColor(ui.p.text2);
            c.drawText(TextUtils.ellipsize(where, text, w - 32 * d, TextUtils.TruncateAt.END).toString(), 16 * d, 24 * d, text);
            // other lines
            paint.setColor(Art.fade(ui.p.text2, 60));
            c.drawRoundRect(16 * d, 40 * d, w * .46f, 48 * d, 4 * d, 4 * d, paint);
            c.drawRoundRect(16 * d, h - 20 * d, w * .38f, h - 12 * d, 4 * d, 4 * d, paint);
            float top = 58 * d, low = h - 30 * d, mid = (top + low) / 2;
            paint.setColor(ui.p.card);
            c.drawRoundRect(8 * d, top, w - 8 * d, low, 14 * d, 14 * d, paint);
            paint.setColor(Art.fade(ui.p.primary, Math.round(40 + 60 * press)));
            c.drawRoundRect(8 * d, top, w - 8 * d, low, 14 * d, 14 * d, paint);
            text.setTextSize(15.5f * d);
            text.setColor(ui.p.text);
            c.drawText(TextUtils.ellipsize(what, text, w - 100 * d, TextUtils.TruncateAt.END).toString(), 20 * d, mid + 5.5f * d, text);
            // the switch
            float right = w - 22 * d, sw = 40 * d, sh = 24 * d;
            paint.setColor(Ui.blend(ui.p.second, ui.p.primary, on));
            c.drawRoundRect(right - sw, mid - sh / 2, right, mid + sh / 2, sh / 2, sh / 2, paint);
            paint.setColor(Ui.blend(ui.p.text2, ui.p.onPrimary, on));
            c.drawCircle(right - sw + sh / 2 + (sw - sh) * on, mid, 8 * d, paint);
            if (stands) return;
            float seen = step(t, .2f, .5f) * (1 - step(t, 1.5f, 1.8f)), way = step(t, .2f, .8f);
            paint.setColor(Art.fade(ui.p.text, Math.round(110 * seen)));
            c.drawCircle(right - sw / 2 - 40 * d * (1 - way), mid + 34 * d * (1 - way), (15 - 4 * press) * d, paint);
            postInvalidateOnAnimation();
        }
    }
}

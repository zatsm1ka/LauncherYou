package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Small set of Material You parts for menus and settings. */
final class Ui {
    final Activity a;
    final Pal p;
    final float dp;

    Ui(Activity a) {
        this.a = a;
        p = Look.pal(a);
        dp = a.getResources().getDisplayMetrics().density;
    }

    int px(float v) { return Math.round(v * dp); }

    private Cfg cfg() { return Cfg.load(a); }

    /** Gives way under the finger and springs back. */
    <T extends View> T soft(final T v) {
        if (cfg().turbo) return v;
        final Spring s = new Spring(.30f, .55f, 1, k -> {
            v.setScaleX(k);
            v.setScaleY(k);
        });
        v.setOnTouchListener((x, e) -> {
            int n = e.getActionMasked();
            if (n == android.view.MotionEvent.ACTION_DOWN) s.to(.95f, 0);
            else if (n == android.view.MotionEvent.ACTION_UP || n == android.view.MotionEvent.ACTION_CANCEL) s.to(1, 0);
            return false;
        });
        return v;
    }

    /** The cards of a new screen come up one after another. */
    void enter(final ViewGroup body) {
        if (cfg().turbo) return;
        final int n = Math.min(9, body.getChildCount());
        for (int i = 0; i < n; i++) body.getChildAt(i).setAlpha(0);
        final Spring s = new Spring(.62f, .86f, 0, v -> {
            for (int i = 0; i < n && i < body.getChildCount(); i++) {
                View c = body.getChildAt(i);
                float f = v == 1 ? 1 : v * (1 + .13f * i) - .13f * i;
                c.setTranslationY((1 - Math.max(0, f)) * px(56 + 8 * i));
                c.setAlpha(Math.max(0, Math.min(1, f * 1.8f)));
            }
        });
        s.to(1, 0);
    }

    /** Page behind the cards: a step darker than the cards, so they are always visible. */
    int page() {
        double[] l = Tone.lch(p.card);
        return Tone.of(p.dark ? Math.max(4, l[0] - 13) : Math.min(94, Math.max(l[0] - 5, 0)), l[1] + (p.dark ? 0 : 3), l[2]);
    }

    int onPage() { return Tone.lch(page())[0] < 55 ? 0xFFF2F0F4 : 0xFF1B1A1F; }

    /** On a tablet the cards stay in the middle: lines across the whole screen are hard to read. */
    int side() { return Math.max(px(16), (a.getResources().getDisplayMetrics().widthPixels - px(640)) / 2); }

    LinearLayout screen(boolean scroll, ViewGroup[] outer) {
        a.getWindow().setStatusBarColor(page());
        a.getWindow().setNavigationBarColor(page());
        boolean light = Tone.lch(page())[0] >= 55;
        a.getWindow().getDecorView().setSystemUiVisibility(light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        LinearLayout root = column();
        root.setBackgroundColor(page());
        root.setFitsSystemWindows(true);
        // takes the first focus, so a text field does not open the keyboard by itself
        root.setFocusableInTouchMode(true);
        LinearLayout body = column();
        body.setPadding(side(), px(4), side(), px(28));
        if (scroll) {
            ScrollView s = new ScrollView(a);
            s.setVerticalScrollBarEnabled(false);
            s.addView(body);
            root.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        outer[0] = root;
        return body;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(a);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout card(LinearLayout to) {
        LinearLayout l = column();
        l.setPadding(px(18), px(16), px(18), px(18));
        l.setBackground(shape(p.card, 26));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(12);
        to.addView(l, lp);
        return l;
    }

    TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(bold ? Typeface.create("sans-serif", Typeface.BOLD) : Typeface.create("sans-serif", Typeface.NORMAL));
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    TextView title(String s) {
        TextView t = text(s, 28, onPage(), true);
        t.setPadding(px(4), px(18), px(4), px(8));
        return t;
    }

    TextView section(LinearLayout card, String s) {
        TextView t = text(s, 18, p.text, true);
        t.setPadding(0, 0, 0, px(8));
        card.addView(t);
        return t;
    }

    void text(LinearLayout to, String s) { to.addView(text(s, 15.5f, p.text, false)); }

    TextView hint(LinearLayout to, String s) {
        TextView t = text(s, 14, p.text2, false);
        t.setPadding(0, px(8), 0, 0);
        to.addView(t);
        return t;
    }

    GradientDrawable shape(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(radius));
        return d;
    }

    private Drawable touch(int color, float radius, int on) {
        return new RippleDrawable(ColorStateList.valueOf(Art.fade(on, 45)), shape(color, radius), shape(0xFFFFFFFF, radius));
    }

    TextView button(String s, boolean main, View.OnClickListener click) {
        int on = main ? p.onPrimary : p.onSecond;
        TextView t = text(s, 16, on, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(px(20), px(14), px(20), px(14));
        t.setMinHeight(px(48));
        t.setBackground(touch(main ? p.primary : p.second, 26, on));
        t.setOnClickListener(click);
        return soft(t);
    }

    TextView chip(String s, boolean on, View.OnClickListener click) {
        int color = on ? p.onPrimary : p.text;
        TextView t = text(s, 14.5f, color, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(px(12), px(10), px(12), px(10));
        t.setMinHeight(px(48));
        t.setBackground(touch(on ? p.primary : p.card2, on ? 16 : 24, color));
        t.setOnClickListener(click);
        t.setSelected(on);
        return t;
    }

    /** Names in one line; the mark slides to the chosen one. */
    void chips(LinearLayout to, String[] names, int selected, final Pick pick) {
        final LinearLayout row = new Choice(names.length, selected);
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView t = text(names[i], 14.5f, i == selected ? p.onPrimary : p.text, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(px(4), px(10), px(4), px(10));
            t.setMinHeight(px(48));
            t.setSelected(i == selected);
            t.setOnClickListener(v -> {
                if (((Choice) row).choose(n)) pick.pick(n);
            });
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        to.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private final class Choice extends LinearLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int count;
        private final Spring mark;
        private int now;

        Choice(int count, int selected) {
            super(a);
            this.count = count;
            now = selected;
            setWillNotDraw(false);
            mark = new Spring(.36f, .74f, selected, v -> invalidate());
        }

        boolean choose(int n) {
            if (n == now) return false;
            ((TextView) getChildAt(now)).setTextColor(p.text);
            getChildAt(now).setSelected(false);
            now = n;
            ((TextView) getChildAt(n)).setTextColor(p.onPrimary);
            getChildAt(n).setSelected(true);
            if (cfg().turbo) mark.set(n);
            else mark.to(n, 0);
            return true;
        }

        @Override
        protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth() / (float) count, r = h / 2;
            paint.setColor(p.card2);
            c.drawRoundRect(0, 0, getWidth(), h, r, r, paint);
            // stretched while it moves, like a drop
            float x = mark.value * w, more = mark.running() ? Math.min(w * .22f, Math.abs(mark.target() - mark.value) * w * .3f) : 0, in = px(3);
            paint.setColor(p.primary);
            c.drawRoundRect(Math.max(in, x + in - more), in, Math.min(getWidth() - in, x + w - in + more), h - in, r, r, paint);
        }
    }

    /** A line with a switch. The whole line is the button. */
    void toggle(LinearLayout to, String name, String about, boolean on, final Pick pick) {
        final LinearLayout r = row();
        r.setMinimumHeight(px(58));
        LinearLayout words = column();
        words.addView(text(name, 16.5f, p.text, false));
        if (about != null) words.addView(text(about, 13.5f, p.text2, false));
        words.setPadding(0, px(6), px(12), px(6));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        final Knob k = new Knob(on, p.primary, p.onPrimary, p.dark ? p.card2 : Tone.of(82, 9, Tone.lch(p.primary)[2]));
        r.addView(k, new LinearLayout.LayoutParams(px(56), px(34)));
        r.setContentDescription(name + (on ? Str.s(R.string._on) : Str.s(R.string._off)));
        r.setOnClickListener(v -> {
            boolean now = k.flip();
            r.setContentDescription(name + (now ? Str.s(R.string._on) : Str.s(R.string._off)));
            pick.pick(now ? 1 : 0);
        });
        to.addView(r, new LinearLayout.LayoutParams(-1, -2));
    }

    final class Knob extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int yes, mark, no;
        private final Spring pos;
        private boolean on;

        Knob(boolean on, int yes, int mark, int no) {
            super(a);
            this.on = on;
            this.yes = yes;
            this.mark = mark;
            this.no = no;
            pos = new Spring(.34f, .68f, on ? 1 : 0, v -> invalidate());
        }

        boolean flip() {
            on = !on;
            if (cfg().turbo) pos.set(on ? 1 : 0);
            else pos.to(on ? 1 : 0, 0);
            return on;
        }

        @Override
        protected void onDraw(Canvas c) {
            float v = pos.value, k = Math.max(0, Math.min(1, v)), h = getHeight(), w = getWidth(), r = h / 2;
            paint.setColor(blend(no, yes, k));
            c.drawRoundRect(0, 0, w, h, r, r, paint);
            float small = h * .29f + h * .08f * k, move = pos.running() ? Math.min(px(7), Math.abs(pos.target() - v) * px(16)) : 0;
            float x = r + (w - h) * v;
            paint.setColor(blend(0xFFFFFFFF, mark, k));
            c.drawRoundRect(Math.max(px(3), x - small - move), h / 2 - small, Math.min(w - px(3), x + small + move), h / 2 + small, small, small, paint);
        }
    }

    static int blend(int a, int b, float t) {
        int out = 0;
        for (int s = 24; s >= 0; s -= 8) out |= Math.round((a >>> s & 255) * (1 - t) + (b >>> s & 255) * t) << s;
        return out;
    }

    private View sheet;

    /** @return false when no list is open */
    boolean closeSheet() {
        if (sheet == null) return false;
        sheet.performClick();
        return true;
    }

    /** A list from the bottom: one of the lines is chosen. */
    void sheet(String title, java.util.List<String> names, java.util.List<android.graphics.Bitmap> icons, int selected, final Pick pick) {
        if (sheet != null) return;
        final ViewGroup host = (ViewGroup) a.findViewById(android.R.id.content);
        final android.widget.FrameLayout all = new android.widget.FrameLayout(a);
        all.setBackgroundColor(0x66000000);
        final LinearLayout card = column();
        card.setBackground(shape(p.card, 28));
        card.setPadding(px(8), px(18), px(8), px(10));
        card.setClickable(true);
        TextView head = text(title, 19, p.text, true);
        head.setPadding(px(14), 0, px(14), px(8));
        card.addView(head);
        LinearLayout list = column();
        android.widget.ScrollView s = new android.widget.ScrollView(a) {
            @Override
            protected void onMeasure(int w, int h) { super.onMeasure(w, MeasureSpec.makeMeasureSpec(px(420), MeasureSpec.AT_MOST)); }
        };
        s.addView(list);
        card.addView(s, new LinearLayout.LayoutParams(-1, -2));
        final Spring move = new Spring(.36f, 1, 0, v -> {
            card.setTranslationY((1 - v) * Math.max(px(500), card.getHeight() + px(40)));
            all.getBackground().setAlpha(Math.max(0, Math.min(255, Math.round(0x66 * v))));
        });
        final boolean turbo = cfg().turbo;
        final Runnable close = () -> {
            sheet = null;
            if (turbo) host.removeView(all);
            else move.to(0, 0, () -> host.removeView(all));
        };
        for (int i = 0; i < names.size(); i++) {
            final int n = i;
            LinearLayout r = row();
            r.setMinimumHeight(px(54));
            r.setPadding(px(14), 0, px(14), 0);
            if (icons != null) {
                android.widget.ImageView v = new android.widget.ImageView(a);
                v.setImageBitmap(icons.get(i));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(38), px(38));
                lp.rightMargin = px(14);
                r.addView(v, lp);
            }
            r.addView(text(names.get(i), 16.5f, i == selected ? p.onSecond : p.text, i == selected), new LinearLayout.LayoutParams(0, -2, 1));
            r.setBackground(i == selected ? shape(p.second, 18) : null);
            r.setOnClickListener(v -> {
                close.run();
                pick.pick(n);
            });
            list.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lp.setMargins(Math.max(px(10), side() - px(16)), px(40), Math.max(px(10), side() - px(16)), px(56));
        all.addView(card, lp);
        all.setOnClickListener(v -> close.run());
        sheet = all;
        host.addView(all, new ViewGroup.LayoutParams(-1, -1));
        move.set(turbo ? 1 : 0);
        if (!turbo) move.to(1, 0);
    }

    /** A line that leads to another screen. */
    void link(LinearLayout to, String name, String about, final Runnable go) {
        LinearLayout r = row(), words = column();
        r.setMinimumHeight(px(62));
        words.addView(text(name, 17, p.text, false));
        words.addView(text(about, 13.5f, p.text2, false));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(new IconView(a, Art.GO, p.primary), new LinearLayout.LayoutParams(px(26), px(26)));
        r.setContentDescription(name);
        r.setOnClickListener(v -> go.run());
        to.addView(soft(r), new LinearLayout.LayoutParams(-1, -2));
    }

    /** Title with a round back button. */
    void head(LinearLayout to, String s) {
        LinearLayout r = row();
        r.setPadding(0, px(12), 0, px(4));
        IconView back = new IconView(a, Art.BACK, p.text);
        back.setBackground(shape(p.card, 24));
        back.setPadding(px(12), px(12), px(12), px(12));
        back.setContentDescription(Str.s(R.string.back));
        back.setOnClickListener(v -> a.onBackPressed());
        r.addView(soft(back), new LinearLayout.LayoutParams(px(48), px(48)));
        TextView t = text(s, 26, onPage(), true);
        t.setPadding(px(14), 0, 0, 0);
        r.addView(t);
        to.addView(r);
    }

    interface Pick { void pick(int n); }

    EditText field(String hint, String value, int lines) {
        EditText e = new EditText(a);
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(17);
        e.setTextColor(p.text);
        e.setHintTextColor(p.text2);
        e.setBackground(shape(p.card2, 18));
        e.setPadding(px(16), px(14), px(16), px(14));
        e.setMinLines(lines);
        e.setGravity(lines > 1 ? Gravity.TOP : Gravity.CENTER_VERTICAL);
        if (lines == 1) e.setSingleLine();
        return e;
    }

    static LinearLayout.LayoutParams gap(int px) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px;
        return lp;
    }

    /** One of the drawn icons as a view. */
    static final class IconView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String icon;
        private final int color;

        IconView(Context c, String icon, int color) {
            super(c);
            this.icon = icon;
            this.color = color;
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight()) - 2 * getPaddingLeft();
            Art.icon(c, paint, icon, (getWidth() - s) / 2, (getHeight() - s) / 2, s, color);
        }
    }

    static Drawable none() { return new ColorDrawable(0); }
}

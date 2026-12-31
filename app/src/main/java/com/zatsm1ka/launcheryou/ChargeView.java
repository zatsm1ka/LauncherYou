package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.ViewGroup;

/** A line that runs around the screen when the charger is put in: from the socket up both sides, then it melts away. */
final class ChargeView extends View {
    private static final float RUN = 1.0f, STAY = 3.0f, GONE = 3.6f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path all = new Path(), part = new Path();
    private final float dp, wide, round;
    private final int line, main, onMain, level;
    private final boolean rainbow;
    private final Runnable end;
    private PathMeasure way;
    private SweepGradient colors;
    private final android.graphics.Matrix turn = new android.graphics.Matrix();
    private final float[] at = new float[2], to = new float[2];
    private long start;

    private ChargeView(Context c, int level, Runnable end) {
        super(c);
        this.level = level;
        this.end = end;
        Cfg cfg = Cfg.load(c);
        Pal p = Look.pal(c);
        dp = getResources().getDisplayMetrics().density;
        wide = cfg.chargeWide * dp;
        line = cfg.chargeLine;
        rainbow = cfg.chargeColor == 2;
        main = cfg.chargeColor == 1 ? 0xFF3DDC6A : p.dark ? p.primary : Ui.blend(p.primary, 0xFFFFFFFF, .25f);
        onMain = Tone.lch(main)[0] > 60 ? 0xFF14161A : 0xFFFFFFFF;
        round = corner();
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** The screen of the phone has round corners itself: the line follows them. */
    private float corner() {
        int id = getResources().getIdentifier("rounded_corner_radius", "dimen", "android");
        return Math.max(20 * dp, id == 0 ? 0 : Math.min(60 * dp, getResources().getDimensionPixelSize(id)));
    }

    /** Over a screen of the launcher. */
    static void show(ViewGroup host, int level) {
        for (int i = host.getChildCount() - 1; i >= 0; i--) if (host.getChildAt(i) instanceof ChargeView) host.removeViewAt(i);
        final ChargeView[] v = new ChargeView[1];
        v[0] = new ChargeView(host.getContext(), level, () -> host.removeView(v[0]));
        v[0].setTranslationZ(60 * v[0].dp);
        host.addView(v[0], new ViewGroup.LayoutParams(-1, -1));
    }

    static ChargeView make(Context c, int level, Runnable end) { return new ChargeView(c, level, end); }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w == 0 || h == 0) return;
        float in = wide / 2 + (line == 1 ? 5 : 1) * dp, r = Math.max(4 * dp, round - in);
        // it starts and ends in the middle below
        all.rewind();
        all.moveTo(w / 2f, h - in);
        all.lineTo(w - in - r, h - in);
        all.quadTo(w - in, h - in, w - in, h - in - r);
        all.lineTo(w - in, in + r);
        all.quadTo(w - in, in, w - in - r, in);
        all.lineTo(in + r, in);
        all.quadTo(in, in, in, in + r);
        all.lineTo(in, h - in - r);
        all.quadTo(in, h - in, in + r, h - in);
        all.lineTo(w / 2f, h - in);
        way = new PathMeasure(all, false);
        int[] c = new int[13];
        for (int i = 0; i < c.length; i++) c[i] = Tone.of(72, 62, Math.toRadians(i * 30 % 360));
        colors = rainbow ? new SweepGradient(w / 2f, h / 2f, c, null) : null;
    }

    private static float ease(float t) { return t <= 0 ? 0 : t >= 1 ? 1 : 1 - (1 - t) * (1 - t) * (1 - t); }

    /** A piece of the way, even or as a wave that runs along it. */
    private void piece(float a, float b, float t) {
        if (line == 0) {
            way.getSegment(a, b, part, true);
            return;
        }
        float step = 5 * dp, high = 3.6f * dp, wave = 30 * dp, all = way.getLength();
        // a whole number of waves: the ends meet
        wave = all / Math.round(all / wave);
        boolean first = true;
        for (float s = a; ; s = Math.min(b, s + step)) {
            if (!way.getPosTan(s, at, to)) break;
            float o = (float) Math.sin(s / wave * 2 * Math.PI + t * 5) * high;
            float x = at[0] - to[1] * o, y = at[1] + to[0] * o;
            if (first) part.moveTo(x, y);
            else part.lineTo(x, y);
            first = false;
            if (s >= b) break;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (way == null) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (start == 0) start = now;
        float t = (float) ((now - start) / 1000.0 / Spring.pace);
        if (t >= GONE) {
            post(end);
            return;
        }
        float run = ease(t / RUN), off = Math.max(0, Math.min(1, (GONE - t) / (GONE - STAY))), breath = .8f + .2f * (float) Math.cos((t - RUN) * 3.2);
        float len = way.getLength(), half = len / 2 * run;
        part.rewind();
        if (run >= 1) piece(0, len, t);
        else {
            piece(0, half, t);
            piece(len - half, len, t);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        if (colors != null) {
            turn.setRotate(t * 70, getWidth() / 2f, getHeight() / 2f);
            colors.setLocalMatrix(turn);
        }
        // a soft light under the line: three wide pale ones are cheaper than a real blur
        for (int i = 3; i >= 0; i--) {
            float shine = i == 0 ? off : off * .13f * breath;
            paint.setColor(Art.fade(main, Math.round(255 * shine)));
            paint.setShader(colors);
            if (colors != null) paint.setAlpha(Math.round(255 * shine));
            paint.setStrokeWidth(wide * (1 + i * 1.3f));
            c.drawPath(part, paint);
        }
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        float up = ease((t - .15f) / .5f), hi = 44 * dp, y = getHeight() - (96 * dp) * up, a = up * off;
        paint.setTextSize(19 * dp);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.LEFT);
        String s = level + "%";
        float text = paint.measureText(s), w = text + 58 * dp, x = (getWidth() - w) / 2;
        paint.setColor(Art.fade(main, Math.round(255 * a)));
        c.drawRoundRect(x, y - hi / 2, x + w, y + hi / 2, hi / 2, hi / 2, paint);
        Art.icon(c, paint, Art.BOLT, x + 13 * dp, y - 12 * dp, 24 * dp, Art.fade(onMain, Math.round(255 * a)));
        paint.setColor(Art.fade(onMain, Math.round(255 * a)));
        c.drawText(s, x + 40 * dp, y + 6.8f * dp, paint);
        postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) { return false; }
}

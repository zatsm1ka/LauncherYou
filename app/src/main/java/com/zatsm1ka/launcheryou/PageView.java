package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

/** One page or the dock: children stand on half cells. The tag of a child is its Item. */
final class PageView extends ViewGroup {
    final int page;
    private final Grid grid;
    private final int side, gap;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float round;
    private int card, edge;

    /** The card behind the dock. */
    void card(int color, int edge, float round) {
        card = color;
        this.edge = edge;
        this.round = round;
        setWillNotDraw(false);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (card == 0) return;
        paint.setColor(card);
        c.drawRoundRect(edge, 0, getWidth() - edge, getHeight(), round, round, paint);
    }

    @Override
    public boolean hasOverlappingRendering() { return card != 0; }

    PageView(Context c, int page, Grid grid, int side, int gap) {
        super(c);
        this.page = page;
        this.grid = grid;
        this.side = side;
        this.gap = gap;
    }

    float unitX() { return (getWidth() - 2 * side) / (float) grid.width(page); }

    float unitY() { return getHeight() / (float) grid.height(page); }

    int side() { return side; }

    /** The dock is always in the middle: a missing icon leaves no hole. */
    float shift() { return page == Item.DOCK ? Math.max(0, grid.width(page) - 2 * getChildCount()) * unitX() / 2 : 0; }

    /** Widgets keep the same gap on every side, so their edges are in one line. */
    Rect place(int x, int y, int w, int h, boolean widget) {
        float ux = unitX(), uy = unitY(), side = this.side + shift();
        int g = widget ? gap : 0;
        return new Rect(Math.round(side + x * ux) + g, Math.round(y * uy) + g, Math.round(side + (x + w) * ux) - g, Math.round((y + h) * uy) - g);
    }

    Rect place(Item i) { return place(i.x, i.y, i.w, i.h, i.widget); }

    View under(float x, float y) {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View v = getChildAt(i);
            if (v.getVisibility() == VISIBLE && x >= v.getLeft() && x < v.getRight() && y >= v.getTop() && y < v.getBottom()) return v;
        }
        return null;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            Rect p = place((Item) v.getTag());
            v.measure(MeasureSpec.makeMeasureSpec(Math.max(0, p.width()), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(0, p.height()), MeasureSpec.EXACTLY));
            v.layout(p.left, p.top, p.right, p.bottom);
        }
    }

    @Override
    public boolean shouldDelayChildPressedState() { return true; }
}

package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/** A widget of another app. When its picture can not be made, it is tried once more in another way, and then it says so itself instead of a grey line of the system. */
final class Hosted extends AppWidgetHostView {
    interface Broken {
        /** @param asked the user has touched the plate */
        void again(Hosted v, boolean asked);
    }

    /** All widgets of the home screen. */
    static final class Host extends AppWidgetHost {
        private final Activity a;

        Host(Activity a, int id) {
            super(a, id);
            this.a = a;
        }

        @Override
        protected AppWidgetHostView onCreateView(Context c, int id, AppWidgetProviderInfo info) { return new Hosted(c, a); }
    }

    private Broken broken;
    private boolean bad;

    private final Activity a;

    private Hosted(Context c, Activity a) {
        super(c);
        this.a = a;
    }

    /** @param b told when the widget can not be shown, also when that has happened already */
    void watch(Broken b) {
        broken = b;
        if (bad) post(() -> tell(false));
    }

    private void tell(boolean asked) { if (broken != null && (bad || asked)) broken.again(this, asked); }

    @Override
    public void updateAppWidget(android.widget.RemoteViews v) {
        bad = false;
        // for the check on an emulator: a widget that can not be drawn
        super.updateAppWidget(v != null && android.util.Log.isLoggable("LauncherBadWidget", android.util.Log.VERBOSE) ? new android.widget.RemoteViews(a.getPackageName(), 1) : v);
    }

    @Override
    protected View getErrorView() {
        boolean first = !bad;
        bad = true;
        if (first) post(() -> tell(false));
        Ui ui = new Ui(a);
        TextView t = ui.text(Str.s(R.string.widget_bad), 14, ui.p.text, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(ui.px(12), ui.px(8), ui.px(12), ui.px(8));
        t.setBackground(ui.shape(ui.p.card, 24));
        t.setOnClickListener(x -> tell(true));
        t.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        return t;
    }
}

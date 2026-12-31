package com.zatsm1ka.launcheryou;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Choosing a widget. Those of WidgetsYou come first. */
public final class WidgetsActivity extends Activity {
    private static final String OURS = "com.zatsm1ka.widgetsyou";

    private static final class Row {
        AppWidgetProviderInfo info;
        String name, app;
        boolean shy;
    }

    private final List<Row> rows = new ArrayList<>();
    private final LruCache<String, Bitmap> pictures = new LruCache<>(24);
    private HandlerThread thread;
    private Handler work;
    private Ui ui;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        thread = new HandlerThread("previews");
        thread.start();
        work = new Handler(thread.getLooper());
        boolean ours = false;
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        for (UserHandle user : ((UserManager) getSystemService(USER_SERVICE)).getUserProfiles()) {
            for (AppWidgetProviderInfo i : m.getInstalledProvidersForProfile(user)) {
                Row r = new Row();
                // some makers hide their own clocks from other launchers: they are shown at the end, a try costs nothing
                r.shy = android.os.Build.VERSION.SDK_INT >= 28 && (i.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER) != 0;
                ours |= i.provider.getPackageName().equals(OURS);
                r.info = i;
                r.name = String.valueOf(i.loadLabel(getPackageManager()));
                r.app = i.provider.getPackageName();
                for (App a : Store.get(this).apps) if (a.name.getPackageName().equals(r.app)) r.app = a.label;
                rows.add(r);
            }
        }
        Collator order = Collator.getInstance();
        Collections.sort(rows, (x, y) -> {
            boolean a = x.info.provider.getPackageName().equals(OURS), c = y.info.provider.getPackageName().equals(OURS);
            if (a != c) return a ? -1 : 1;
            if (x.shy != y.shy) return x.shy ? 1 : -1;
            int n = order.compare(x.app, y.app);
            return n != 0 || a ? n : order.compare(x.name, y.name);
        });
        ViewGroup[] outer = new ViewGroup[1];
        LinearLayout body = ui.screen(false, outer);
        body.setPadding(ui.side(), 0, ui.side(), 0);
        ui.head(body, Str.s(R.string.widgets));
        if (!ours) {
            LinearLayout more = ui.card(body);
            ui.link(more, Str.s(R.string.more_widgets), Str.s(R.string.more_widgets2), () -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://t.me/zatsm1kachannel")));
                } catch (android.content.ActivityNotFoundException e) {
                    android.util.Log.i("LauncherYou", "no browser", e);
                }
            });
            body.addView(new View(this), new LinearLayout.LayoutParams(1, ui.px(12)));
        }
        ListView list = new ListView(this);
        list.setDivider(new ColorDrawable(0));
        list.setDividerHeight(ui.px(12));
        list.setSelector(new ColorDrawable(0));
        list.setVerticalScrollBarEnabled(false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, n, id) -> {
            setResult(RESULT_OK, new Intent().putExtra("provider", rows.get(n).info.provider).putExtra("user", rows.get(n).info.getProfile()));
            finish();
        });
        body.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        if (rows.isEmpty()) body.addView(ui.text(Str.s(R.string.no_widgets), 17, ui.onPage(), false), 1);
        setContentView(outer[0]);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        thread.quit();
    }

    private int risen;

    /** The first cards come up one after another. */
    private void rise(View v, int n) {
        if (risen++ > 6 || Cfg.load(this).turbo) return;
        v.setAlpha(0);
        v.setTranslationY(ui.px(70 + 26 * n));
        v.postDelayed(() -> new Spring(.55f, .84f, 0, k -> {
            v.setAlpha(Math.max(0, Math.min(1, k * 1.6f)));
            v.setTranslationY((1 - k) * ui.px(70 + 26 * n));
        }).to(1, 0), 30 + 45L * n);
    }

    private void picture(Row r, ImageView to) {
        String key = r.info.provider.flattenToString();
        to.setTag(key);
        Bitmap b = pictures.get(key);
        to.setImageBitmap(b);
        if (b != null) return;
        work.post(() -> {
            Bitmap made = null;
            try {
                Drawable d = r.info.loadPreviewImage(this, 0);
                if (d == null) d = r.info.loadIcon(this, 0);
                if (d != null) made = draw(d);
            } catch (RuntimeException | OutOfMemoryError e) {
                android.util.Log.i("LauncherYou", "preview " + key, e);
            }
            final Bitmap ready = made;
            to.post(() -> {
                if (ready == null) return;
                pictures.put(key, ready);
                if (key.equals(to.getTag())) to.setImageBitmap(ready);
            });
        });
    }

    private Bitmap draw(Drawable d) {
        int w = d.getIntrinsicWidth(), h = d.getIntrinsicHeight();
        if (w <= 0 || h <= 0) w = h = ui.px(96);
        float k = Math.min(1, Math.min(ui.px(260) / (float) w, ui.px(150) / (float) h));
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)), Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, b.getWidth(), b.getHeight());
        d.draw(new Canvas(b));
        return b;
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override
        public int getCount() { return rows.size(); }

        @Override
        public Object getItem(int n) { return rows.get(n); }

        @Override
        public long getItemId(int n) { return n; }

        @Override
        public View getView(int n, View old, ViewGroup to) {
            LinearLayout card = (LinearLayout) old;
            if (card == null) {
                card = ui.column();
                card.setBackground(ui.shape(ui.p.card, 26));
                rise(card, n);
                card.setPadding(ui.px(18), ui.px(16), ui.px(18), ui.px(16));
                ImageView i = new ImageView(WidgetsActivity.this);
                i.setScaleType(ImageView.ScaleType.FIT_CENTER);
                double[] l = Tone.lch(ui.p.primary);
                i.setBackground(ui.shape(Tone.of(ui.p.dark ? 34 : 70, Math.min(l[1], 26), l[2]), 18));
                i.setPadding(ui.px(10), ui.px(10), ui.px(10), ui.px(10));
                card.addView(i, new LinearLayout.LayoutParams(-1, ui.px(140)));
                TextView name = ui.text("", 17, ui.p.text, true);
                name.setGravity(Gravity.CENTER_HORIZONTAL);
                name.setPadding(0, ui.px(12), 0, 0);
                card.addView(name);
                TextView app = ui.text("", 14, ui.p.text2, false);
                app.setGravity(Gravity.CENTER_HORIZONTAL);
                card.addView(app);
            }
            Row r = rows.get(n);
            picture(r, (ImageView) card.getChildAt(0));
            ((TextView) card.getChildAt(1)).setText(r.name);
            ((TextView) card.getChildAt(2)).setText(r.shy ? r.app + " · " + Str.s(R.string.shy) : r.app);
            return card;
        }
    };
}

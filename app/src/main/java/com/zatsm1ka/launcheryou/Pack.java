package com.zatsm1ka.launcheryou;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.util.Log;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** An icon pack from the store, in the common format of ADW and Nova: a list "app - picture" and parts to dress the rest. */
final class Pack {
    private static final String[] SIGNS = {"org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme", "com.teslacoilsw.launcher.THEME"};

    final String name;
    private final Resources res;
    private final Map<String, String> pictures = new HashMap<>();
    private final List<String> backs = new ArrayList<>();
    private String mask, upon;
    private float scale = 1;

    private Pack(String name, Resources res) {
        this.name = name;
        this.res = res;
    }

    /** Label and package of every pack on the phone. */
    static Map<String, String> all(Context c) {
        PackageManager m = c.getPackageManager();
        Map<String, String> out = new TreeMap<>();
        for (String sign : SIGNS) {
            for (ResolveInfo r : m.queryIntentActivities(new Intent(sign), 0)) {
                if (r.activityInfo != null && !out.containsValue(r.activityInfo.packageName)) out.put(String.valueOf(r.activityInfo.applicationInfo.loadLabel(m)), r.activityInfo.packageName);
            }
        }
        return out;
    }

    /** @param wanted "package/activity" of the apps on this phone: packs know thousands of others. @return null when there is no such pack */
    static Pack load(Context c, String name, Set<String> wanted) {
        if (name.isEmpty()) return null;
        try {
            Resources res = c.getPackageManager().getResourcesForApplication(name);
            Pack p = new Pack(name, res);
            int id = res.getIdentifier("appfilter", "xml", name);
            if (id != 0) {
                p.read(res.getXml(id), wanted);
            } else {
                try (InputStream in = res.getAssets().open("appfilter.xml")) {
                    XmlPullParser x = XmlPullParserFactory.newInstance().newPullParser();
                    x.setInput(in, "UTF-8");
                    p.read(x, wanted);
                }
            }
            Log.i("LauncherYou", "pack " + name + ": " + p.pictures.size());
            return p;
        } catch (Exception e) {
            // removed or broken: the usual icons stay
            Log.i("LauncherYou", "pack " + name, e);
            return null;
        }
    }

    private void read(XmlPullParser x, Set<String> wanted) throws Exception {
        for (int e = x.getEventType(); e != XmlPullParser.END_DOCUMENT; e = x.next()) {
            if (e != XmlPullParser.START_TAG) continue;
            String tag = x.getName();
            if ("item".equals(tag)) {
                String app = app(x.getAttributeValue(null, "component")), to = x.getAttributeValue(null, "drawable");
                if (app != null && to != null && wanted.contains(app) && !pictures.containsKey(app)) pictures.put(app, to);
            } else if ("iconback".equals(tag)) {
                for (int i = 0; i < x.getAttributeCount(); i++) backs.add(x.getAttributeValue(i));
            } else if ("iconmask".equals(tag) && x.getAttributeCount() > 0) {
                mask = x.getAttributeValue(0);
            } else if ("iconupon".equals(tag) && x.getAttributeCount() > 0) {
                upon = x.getAttributeValue(0);
            } else if ("scale".equals(tag)) {
                try {
                    scale = Math.max(.3f, Math.min(1.5f, Float.parseFloat(x.getAttributeValue(null, "factor"))));
                } catch (RuntimeException b) {
                    scale = 1;
                }
            }
        }
    }

    /** "ComponentInfo{a/b}" to "a/b", short names of activities to full ones. */
    static String app(String s) {
        if (s == null) return null;
        int a = s.indexOf('{'), b = s.indexOf('}'), m = s.indexOf('/');
        if (a < 0 || b < a || m < a || m > b) return null;
        String p = s.substring(a + 1, m).trim(), c = s.substring(m + 1, b).trim();
        return p + "/" + (c.startsWith(".") ? p + c : c);
    }

    private Drawable get(String s) {
        if (s == null) return null;
        try {
            int id = res.getIdentifier(s, "drawable", name);
            return id == 0 ? null : res.getDrawable(id, null);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** @return null when the pack has nothing for this app */
    Bitmap draw(String app, Drawable own, int size, int shape, Fix fix, Pal p) {
        Drawable d = get(pictures.get(app));
        if (d instanceof AdaptiveIconDrawable) return Picture.draw(d, size, shape, Fix.OWN, fix, p);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (d != null) {
            put(c, d, size, fix.scale / 100f, fix.up);
            return b;
        }
        if (backs.isEmpty()) return null;
        // the pack does not know the app: its own icon gets the plate of the pack
        put(c, Picture.whole(own), size, scale * fix.scale / 100f, fix.up);
        Drawable m = get(mask);
        if (m != null) {
            Bitmap cut = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            put(new Canvas(cut), m, size, 1, 0);
            Paint out = new Paint(Paint.FILTER_BITMAP_FLAG);
            out.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            c.drawBitmap(cut, 0, 0, out);
            cut.recycle();
        }
        Drawable back = get(backs.get(Math.floorMod(app.hashCode(), backs.size())));
        if (back != null) {
            Bitmap under = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas u = new Canvas(under);
            put(u, back, size, 1, 0);
            u.drawBitmap(b, 0, 0, null);
            b.recycle();
            b = under;
            c = u;
        }
        Drawable top = get(upon);
        if (top != null) put(c, top, size, 1, 0);
        return b;
    }

    private static void put(Canvas c, Drawable d, int size, float k, float up) {
        int half = Math.round(size * k / 2), y = Math.round(size / 2f - up * size / 100);
        d.setBounds(size / 2 - half, y - half, size / 2 + half, y + half);
        d.draw(c);
    }
}

package com.zatsm1ka.launcheryou;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.util.Log;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** One-color signs that somebody has drawn: by the app itself or by the authors of Lawnicons (Apache License 2.0, see NOTICE). */
final class Signs {
    private Signs() {}

    /** Apps have such a sign since Android 13, but it lies in their files on every Android: the system just does not hand it out. */
    static Drawable official(Context c, ComponentName name) {
        try {
            PackageManager m = c.getPackageManager();
            ActivityInfo a = m.getActivityInfo(name, 0);
            int id = a.getIconResource();
            if (id == 0) return null;
            Resources r = m.getResourcesForApplication(a.applicationInfo);
            android.util.TypedValue v = new android.util.TypedValue();
            r.getValue(id, v, true);
            if (v.string == null || !v.string.toString().endsWith(".xml")) return null;
            try (XmlResourceParser x = r.getXml(id)) {
                for (int e = x.next(); e != XmlPullParser.END_DOCUMENT; e = x.next()) {
                    if (e != XmlPullParser.START_TAG || !"monochrome".equals(x.getName())) continue;
                    int sign = x.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "drawable", 0);
                    if (sign != 0) return r.getDrawable(sign, null);
                    // or it is written right here, inside of the tag
                    while ((e = x.next()) == XmlPullParser.TEXT) ;
                    return e == XmlPullParser.START_TAG ? Drawable.createFromXmlInner(r, x, x) : null;
                }
            }
        } catch (PackageManager.NameNotFoundException | IOException | XmlPullParserException | RuntimeException | OutOfMemoryError e) {
            // someone else's resources may be anything
            Log.i("LauncherYou", "sign " + name + ": " + e);
        }
        return null;
    }

    private static final class Set {
        final List<String> signs = new ArrayList<>(1400);
        final Map<String, Integer> apps = new HashMap<>(4096);
    }

    private static SoftReference<Set> set = new SoftReference<>(null);

    /** @return null when the app is not in the set */
    static synchronized Drawable drawn(Context c, ComponentName name) {
        Set s = set.get();
        if (s == null) {
            s = new Set();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(new GZIPInputStream(c.getResources().openRawResource(R.raw.signs)), "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null && !line.isEmpty()) s.signs.add(line);
                while ((line = r.readLine()) != null) {
                    int tab = line.indexOf('\t');
                    if (tab > 0) s.apps.put(line.substring(0, tab), Integer.parseInt(line.substring(tab + 1)));
                }
            } catch (IOException e) {
                Log.w("LauncherYou", "signs", e);
            }
            set = new SoftReference<>(s);
        }
        Integer n = s.apps.get(name.getPackageName() + "/" + name.getClassName());
        if (n == null) n = s.apps.get(name.getPackageName());
        return n == null ? null : new Sign(s.signs.get(n));
    }

    /** Lines on a field of 1920 by 1920. It is laid out like the layer of a new icon: the visible part is two thirds of it. */
    private static final class Sign extends Drawable {
        private final List<Path> paths = new ArrayList<>();
        /** Width of the line, 0 for a filled one. */
        private final List<Float> wide = new ArrayList<>();
        private final List<Paint.Cap> caps = new ArrayList<>();
        private final List<Paint.Join> joins = new ArrayList<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Sign(String data) {
            for (String s : data.split("\\|")) {
                boolean line = s.charAt(0) == 's';
                int from = line ? s.indexOf(':') + 1 : 1;
                Path p = Art.parse(s.substring(from));
                if (s.charAt(0) == 'e') p.setFillType(Path.FillType.EVEN_ODD);
                paths.add(p);
                wide.add(line ? Float.parseFloat(s.substring(3, from - 1)) : 0f);
                caps.add(!line || s.charAt(1) == 'r' ? Paint.Cap.ROUND : s.charAt(1) == 's' ? Paint.Cap.SQUARE : Paint.Cap.BUTT);
                joins.add(!line || s.charAt(2) == 'r' ? Paint.Join.ROUND : s.charAt(2) == 'b' ? Paint.Join.BEVEL : Paint.Join.MITER);
            }
        }

        @Override
        public void draw(Canvas c) {
            float k = getBounds().width() * .39f / 1600;
            c.save();
            c.translate(getBounds().exactCenterX(), getBounds().exactCenterY());
            c.scale(k, k);
            c.translate(-960, -960);
            for (int i = 0; i < paths.size(); i++) {
                paint.setStyle(wide.get(i) == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
                paint.setStrokeWidth(wide.get(i));
                paint.setStrokeCap(caps.get(i));
                paint.setStrokeJoin(joins.get(i));
                c.drawPath(paths.get(i), paint);
            }
            c.restore();
        }

        @Override
        public void setTintList(ColorStateList t) { if (t != null) paint.setColor(t.getDefaultColor()); }

        @Override
        public void setAlpha(int a) { paint.setAlpha(a); }

        @Override
        public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }

        @Override
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}

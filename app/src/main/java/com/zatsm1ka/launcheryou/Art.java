package com.zatsm1ka.launcheryou;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.HashMap;

/** Shapes and icons. Icons: Material Symbols Rounded, Google, Apache License 2.0, view box 0 -960 960 960. */
final class Art {
    static final String SEARCH = "M378-329q-108.16 0-183.08-75Q120-479 120-585t75-181q75-75 181.5-75t181 75Q632-691 632-584.85 632-542 618-502q-14 40-42 75l242 240q9 8.56 9 21.78T818-143q-9 9-22.22 9-13.22 0-21.78-9L533-384q-30 26-69.96 40.5Q423.08-329 378-329Zm-1-60q81.25 0 138.13-57.5Q572-504 572-585t-56.87-138.5Q458.25-781 377-781q-82.08 0-139.54 57.5Q180-666 180-585t57.46 138.5Q294.92-389 377-389Z";
    static final String BIG4 = "M200 -830h180q70 0 70 70v180q0 70 -70 70h-180q-70 0 -70 -70v-180q0 -70 70 -70ZM580 -830h180q70 0 70 70v180q0 70 -70 70h-180q-70 0 -70 -70v-180q0 -70 70 -70ZM200 -450h180q70 0 70 70v180q0 70 -70 70h-180q-70 0 -70 -70v-180q0 -70 70 -70ZM546 -450h68q36 0 36 36v68q0 36 -36 36h-68q-36 0 -36 -36v-68q0 -36 36 -36ZM546 -270h68q36 0 36 36v68q0 36 -36 36h-68q-36 0 -36 -36v-68q0 -36 36 -36ZM726 -450h68q36 0 36 36v68q0 36 -36 36h-68q-36 0 -36 -36v-68q0 -36 36 -36ZM726 -270h68q36 0 36 36v68q0 36 -36 36h-68q-36 0 -36 -36v-68q0 -36 36 -36Z";
    static final String BIG9 = "M180 -830h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM430 -830h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM680 -830h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM180 -580h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM430 -580h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM680 -580h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM180 -330h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM430 -330h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50ZM680 -330h100q50 0 50 50v100q0 50 -50 50h-100q-50 0 -50 -50v-100q0 -50 50 -50Z";
    static final String FIRST = "M480-790L760-510Q775-490 758-473Q740-456 720-472L510-682V-180Q510-150 480-150Q450-150 450-180V-682L240-472Q220-456 202-473Q185-490 200-510Z";
    static final String FOLDER = "M140-160q-24 0-42-18t-18-42v-520q0-24 18-42t42-18h281l60 60h339q24 0 42 18t18 42v460q0 24-18 42t-42 18H140Z";
    static final String LOCK = "M220-80q-24.75 0-42.37-17.63Q160-115.25 160-140v-434q0-24.75 17.63-42.38Q195.25-634 220-634h70v-96q0-78.85 55.61-134.42Q401.21-920 480.11-920q78.89 0 134.39 55.58Q670-808.85 670-730v96h70q24.75 0 42.38 17.62Q800-598.75 800-574v434q0 24.75-17.62 42.37Q764.75-80 740-80H220Zm130-554h260v-96q0-54.17-37.88-92.08-37.88-37.92-92-37.92T388-822.08q-38 37.91-38 92.08v96Z";
    static final String CLOSE = "M480-438 270-228q-9 9-21 9t-21-9q-9-9-9-21t9-21l210-210-210-210q-9-9-9-21t9-21q9-9 21-9t21 9l210 210 210-210q9-9 21-9t21 9q9 9 9 21t-9 21L522-480l210 210q9 9 9 21t-9 21q-9 9-21 9t-21-9L480-438Z";
    static final String WIDGETS = "M658-487 487-658q-5-5-7-10.13-2-5.14-2-11 0-5.87 2-10.87 2-5 7-10l171-171q5-5 10.13-7 5.14-2 11-2 5.87 0 10.87 2 5 2 10 7l171 171q5 5 7 10.13 2 5.14 2 11 0 5.87-2 10.87-2 5-7 10L700-487q-5 5-10.13 7-5.14 2-11 2-5.87 0-10.87-2-5-2-10-7Zm-538-81v-241q0-12.75 8.63-21.38Q137.25-839 150-839h241q12.75 0 21.38 8.62Q421-821.75 421-809v241q0 12.75-8.62 21.37Q403.75-538 391-538H150q-12.75 0-21.37-8.63Q120-555.25 120-568Zm418 418v-241q0-12.75 8.63-21.38Q555.25-421 568-421h241q12.75 0 21.38 8.62Q839-403.75 839-391v241q0 12.75-8.62 21.37Q821.75-120 809-120H568q-12.75 0-21.37-8.63Q538-137.25 538-150Zm-418 0v-241q0-12.75 8.63-21.38Q137.25-421 150-421h241q12.75 0 21.38 8.62Q421-403.75 421-391v241q0 12.75-8.62 21.37Q403.75-120 391-120H150q-12.75 0-21.37-8.63Q120-137.25 120-150Z";
    static final String WALL = "M180-120q-24 0-42-18t-18-42v-240q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v240h240q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H180Zm600 0H540q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h240v-240q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v240q0 24-18 42t-42 18ZM448-293l120-155q5-6 12-6t12 6l117 156q5 8 .75 16T697-268H268q-9 0-13.5-8t1.5-16l87-112q5-6 12-6t12 6l81 111ZM120-780q0-24 18-42t42-18h240q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H180v240q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63-8.5-8.62-8.5-21.37v-240Zm720 0v240q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63-8.5-8.62-8.5-21.37v-240H540q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h240q24 0 42 18t18 42ZM585.5-585.5Q570-601 570-624t15.5-38.5Q601-678 624-678t38.5 15.5Q678-647 678-624t-15.5 38.5Q647-570 624-570t-38.5-15.5Z";
    static final String TUNE = "M435.5-128.63Q427-137.25 427-150v-165q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v53h323q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H487v52q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63ZM150-202q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h187q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H150Zm165.5-174.63Q307-385.25 307-398v-52H150q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h157v-54q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v166q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63ZM457-450q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h353q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H457Zm144.5-173.63Q593-632.25 593-645v-165q0-12.75 8.68-21.38 8.67-8.62 21.5-8.62 12.82 0 21.32 8.62 8.5 8.63 8.5 21.38v52h157q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H653v53q0 12.75-8.68 21.37-8.67 8.63-21.5 8.63-12.82 0-21.32-8.63ZM150-698q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h353q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5H150Z";
    static final String REMOVE = "M310-453h340q12.75 0 21.38-8.68 8.62-8.67 8.62-21.5 0-12.82-8.62-21.32-8.63-8.5-21.38-8.5H310q-12.75 0-21.37 8.68-8.63 8.67-8.63 21.5 0 12.82 8.63 21.32 8.62 8.5 21.37 8.5ZM480.27-80q-82.74 0-155.5-31.5Q252-143 197.5-197.5t-86-127.34Q80-397.68 80-480.5t31.5-155.66Q143-709 197.5-763t127.34-85.5Q397.68-880 480.5-880t155.66 31.5Q709-817 763-763t85.5 127Q880-563 880-480.27q0 82.74-31.5 155.5Q817-252 763-197.68q-54 54.31-127 86Q563-80 480.27-80Z";
    static final String INFO = "M504.5-288.63q8.5-8.62 8.5-21.37v-180q0-12.75-8.68-21.38-8.67-8.62-21.5-8.62-12.82 0-21.32 8.62-8.5 8.63-8.5 21.38v180q0 12.75 8.68 21.37 8.67 8.63 21.5 8.63 12.82 0 21.32-8.63Zm-1-314.57q9.5-9.2 9.5-22.8 0-14.45-9.48-24.22-9.48-9.78-23.5-9.78t-23.52 9.78Q447-640.45 447-626q0 13.6 9.48 22.8 9.48 9.2 23.5 9.2t23.52-9.2ZM480.27-80q-82.74 0-155.5-31.5Q252-143 197.5-197.5t-86-127.34Q80-397.68 80-480.5t31.5-155.66Q143-709 197.5-763t127.34-85.5Q397.68-880 480.5-880t155.66 31.5Q709-817 763-763t85.5 127Q880-563 880-480.27q0 82.74-31.5 155.5Q817-252 763-197.68q-54 54.31-127 86Q563-80 480.27-80Z";
    static final String DELETE = "M261-120q-24.75 0-42.37-17.63Q201-155.25 201-180v-570h-11q-12.75 0-21.37-8.68-8.63-8.67-8.63-21.5 0-12.82 8.63-21.32 8.62-8.5 21.37-8.5h158q0-13 8.63-21.5 8.62-8.5 21.37-8.5h204q12.75 0 21.38 8.62Q612-822.75 612-810h158q12.75 0 21.38 8.68 8.62 8.67 8.62 21.5 0 12.82-8.62 21.32-8.63 8.5-21.38 8.5h-11v570q0 24.75-17.62 42.37Q723.75-120 699-120H261Zm157.5-154.63q8.5-8.62 8.5-21.37v-339q0-12.75-8.68-21.38-8.67-8.62-21.5-8.62-12.82 0-21.32 8.62-8.5 8.63-8.5 21.38v339q0 12.75 8.68 21.37 8.67 8.63 21.5 8.63 12.82 0 21.32-8.63Zm166 0q8.5-8.62 8.5-21.37v-339q0-12.75-8.68-21.38-8.67-8.62-21.5-8.62-12.82 0-21.32 8.62-8.5 8.63-8.5 21.38v339q0 12.75 8.68 21.37 8.67 8.63 21.5 8.63 12.82 0 21.32-8.63Z";
    static final String HOME = "M160-180v-390q0-14.25 6.38-27 6.37-12.75 17.62-21l260-195q15.68-12 35.84-12Q500-825 516-813l260 195q11.25 8.25 17.63 21 6.37 12.75 6.37 27v390q0 24.75-17.62 42.37Q764.75-120 740-120H590q-12.75 0-21.37-8.63Q560-137.25 560-150v-220q0-12.75-8.62-21.38Q542.75-400 530-400H430q-12.75 0-21.37 8.62Q400-382.75 400-370v220q0 12.75-8.62 21.37Q382.75-120 370-120H220q-24.75 0-42.37-17.63Q160-155.25 160-180Z";
    static final String RESIZE = "M450-198v-159q0-13 8.5-21.5T480-387q13 0 21.5 8.5T510-357v159l67-67q9-9 22-9t22 9q9 9 9 22t-9 22L501-101q-5 5-10 7t-11 2q-6 0-11-2t-10-7L339-221q-9-9-9-22t9-22q9-9 22-9t22 9l67 67ZM198-450l62 62q9 9 9 22t-9 22q-9 9-22 9t-22-9L101-459q-5-5-7-10t-2-11q0-6 2-11t7-10l116-116q9-9 22-9t22 9q9 9 9 22t-9 22l-63 63h159q13 0 21.5 8.5T387-480q0 13-8.5 21.5T357-450H198Zm564 0H604q-13 0-21.5-8.5T574-480q0-13 8.5-21.5T604-510h158l-62-62q-9-9-9-22t9-22q9-9 22-9t22 9l115 115q5 5 7 10t2 11q0 6-2 11t-7 10L744-344q-9 9-22 9t-22-9q-9-9-9-22t9-22l62-62ZM450-762l-62 62q-9 9-22 9t-22-9q-9-9-9-22t9-22l115-115q5-5 10-7t11-2q6 0 11 2t10 7l115 115q9 9 9 22t-9 22q-9 9-22 9t-22-9l-62-62v158q0 13-8.5 21.5T480-574q-13 0-21.5-8.5T450-604v-158Z";
    static final String GO = "M530-481 353-658q-9-9-8.5-21t9.5-21q9-9 21.5-9t21.5 9l198 198q5 5 7 10t2 11q0 6-2 11t-7 10L396-261q-9 9-21 8.5t-21-9.5q-9-9-9-21.5t9-21.5l176-176Z";
    static final String BOLT = "M420-360H260l300-520-40 320h180L380-80l40-280Z";
    static final String BACK = "m274-450 227 227q9 9 9 21t-9 21q-9 9-21 9t-21-9L181-459q-5-5-7-10t-2-11q0-6 2-11t7-10l278-278q9-9 21-9t21 9q9 9 9 21t-9 21L274-510h496q13 0 21.5 8.5T800-480q0 13-8.5 21.5T770-450H274Z";

    private static final HashMap<String, Path> PATHS = new HashMap<>();

    private Art() {}

    static int fade(int color, int alpha) { return color & 0xFFFFFF | ((color >>> 24) * alpha / 255) << 24; }

    static void icon(Canvas c, Paint paint, String data, float x, float y, float size, int color) {
        Path q = PATHS.get(data);
        if (q == null) PATHS.put(data, q = parse(data));
        c.save();
        c.translate(x, y);
        c.scale(size / 960, size / 960);
        c.translate(0, 960);
        paint.setColor(color);
        c.drawPath(q, paint);
        c.restore();
    }

    /** Plates of icons. NONE has no plate; where one is still needed it is a squircle. */
    static final int CIRCLE = 0, SQUARE = 1, COOKIE = 2, SQUIRCLE = 3, DROP = 4, CLOVER = 5, FLOWER = 6, HEXAGON = 7, DIAMOND = 8, ARCH = 9, LEAF = 10, NONE = 11, SHAPES = 12;

    private static final java.util.concurrent.ConcurrentHashMap<String, Path> PLATES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Made once for every size; nobody changes it afterwards. */
    static Path plate(int shape, float size) {
        String key = shape + " " + size;
        Path q = PLATES.get(key);
        if (q != null) return q;
        // a slider in the settings asks for many sizes
        if (PLATES.size() > 60) PLATES.clear();
        PLATES.put(key, q = make(shape, size));
        return q;
    }

    /** Degrees after which a turned plate looks the same again; 0 for those where turning makes no sense. */
    static int turns(int shape) {
        switch (shape) {
            case CIRCLE: case NONE: return 0;
            case COOKIE: return 40;
            case FLOWER: case HEXAGON: return 60;
            case LEAF: return 180;
            case DROP: case ARCH: return 360;
            default: return 90;
        }
    }

    /** The largest circle that stays inside of the plate however it is turned, as a part of its side. */
    static float inner(int shape) { return shape == FLOWER || shape == CLOVER ? .392f : shape == DIAMOND ? .41f : shape == COOKIE ? .43f : shape == HEXAGON ? .46f : .49f; }

    /** Four corners can hold small icons. */
    static int roomy(int shape) { return shape == COOKIE || shape == FLOWER || shape == DIAMOND || shape == NONE ? SQUARE : shape; }

    private static Path corners(float size, float a, float b, float c, float d) {
        Path q = new Path();
        a *= size; b *= size; c *= size; d *= size;
        q.addRoundRect(0, 0, size, size, new float[]{a, a, b, b, c, c, d, d}, Path.Direction.CW);
        return q;
    }

    /** A regular figure that stands on a corner, with soft corners, as large as the plate. */
    private static Path corner(int n, float size, float soft) {
        Path q = new Path();
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n, b = a - 2 * Math.PI / n, c = a + 2 * Math.PI / n;
            float x = (float) Math.sin(a), y = (float) -Math.cos(a);
            float x1 = x + ((float) Math.sin(b) - x) * soft, y1 = y + ((float) -Math.cos(b) - y) * soft;
            float x2 = x + ((float) Math.sin(c) - x) * soft, y2 = y + ((float) -Math.cos(c) - y) * soft;
            if (i == 0) q.moveTo(x1, y1);
            else q.lineTo(x1, y1);
            q.quadTo(x, y, x2, y2);
        }
        q.close();
        // the soft line ends a little before the corner: grown, so that it reaches the edge
        double s = Math.sin(Math.PI / n);
        float k = (float) (size / 2 / (1 - soft * s * s));
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(k, k);
        m.postTranslate(size / 2, size / 2);
        q.transform(m);
        return q;
    }

    private static Path make(int shape, float size) {
        float r = size / 2;
        switch (shape) {
            case SQUIRCLE:
            case NONE: {
                Path s = new Path();
                float k = size * .106f;
                s.moveTo(r, 0);
                s.cubicTo(size - k, 0, size, k, size, r);
                s.cubicTo(size, size - k, size - k, size, r, size);
                s.cubicTo(k, size, 0, size - k, 0, r);
                s.cubicTo(0, k, k, 0, r, 0);
                s.close();
                return s;
            }
            case DROP: return corners(size, .5f, .16f, .5f, .5f);
            case ARCH: return corners(size, .5f, .5f, .16f, .16f);
            case LEAF: return corners(size, .13f, .46f, .13f, .46f);
            case HEXAGON: return corner(6, size, .26f);
            case DIAMOND: return corner(4, size, .32f);
            case CLOVER: {
                Path s = new Path();
                for (int i = 0; i < 4; i++) s.addCircle(r + (i % 2 == 0 ? -.43f : .43f) * r, r + (i < 2 ? -.43f : .43f) * r, .57f * r, Path.Direction.CW);
                s.addCircle(r, r, .4f * r, Path.Direction.CW);
                return s;
            }
            case FLOWER: {
                Path s = new Path();
                for (int i = 0; i < 6; i++) s.addCircle(r + .59f * r * (float) Math.sin(i * Math.PI / 3), r - .59f * r * (float) Math.cos(i * Math.PI / 3), .41f * r, Path.Direction.CW);
                s.addCircle(r, r, .62f * r, Path.Direction.CW);
                return s;
            }
        }
        if (shape == 2) return cookiePath(r, r, r, 9, .07f, 0);
        Path q = new Path();
        if (shape == 1) q.addRoundRect(0, 0, size, size, size * .28f, size * .28f, Path.Direction.CW);
        else q.addCircle(r, r, r, Path.Direction.CW);
        return q;
    }

    static Path cookiePath(float x, float y, float r, int n, float k, float turn) {
        Path q = new Path();
        for (int i = 0; i < 240; i++) {
            double a = i / 240.0 * 2 * Math.PI, l = r * (1 + k * Math.cos(n * a)) / (1 + k);
            float px = (float) (x + l * Math.cos(a + turn)), py = (float) (y + l * Math.sin(a + turn));
            if (i == 0) q.moveTo(px, py);
            else q.lineTo(px, py);
        }
        q.close();
        return q;
    }

    /** SVG path data without arcs, which is all the icon set needs. */
    static Path parse(String s) {
        Path q = new Path();
        int i = 0, n = s.length();
        char cmd = 0;
        float x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0;
        char last = 0;
        float[] a = new float[6];
        while (true) {
            while (i < n && (s.charAt(i) == ' ' || s.charAt(i) == ',')) i++;
            if (i >= n) return q;
            if (Character.isLetter(s.charAt(i))) cmd = s.charAt(i++);
            char u = Character.toUpperCase(cmd);
            boolean rel = u != cmd;
            if (u == 'Z') {
                q.close();
                x = sx;
                y = sy;
                last = u;
                continue;
            }
            int need = u == 'H' || u == 'V' ? 1 : u == 'C' ? 6 : u == 'S' || u == 'Q' ? 4 : 2;
            for (int k = 0; k < need; k++) {
                while (s.charAt(i) == ' ' || s.charAt(i) == ',') i++;
                int from = i;
                if (s.charAt(i) == '-') i++;
                boolean dot = false;
                while (i < n && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.' && !dot)) dot |= s.charAt(i++) == '.';
                a[k] = Float.parseFloat(s.substring(from, i));
                if (rel) a[k] += u == 'V' || u != 'H' && k % 2 == 1 ? y : x;
            }
            float ox = x, oy = y;
            x = u == 'V' ? x : a[u == 'H' ? 0 : need - 2];
            y = u == 'H' ? y : a[need - 1];
            switch (u) {
                case 'M': q.moveTo(x, y); sx = x; sy = y; cmd = rel ? 'l' : 'L'; break;
                case 'Q': cx = a[0]; cy = a[1]; q.quadTo(cx, cy, x, y); break;
                case 'T':
                    cx = last == 'Q' || last == 'T' ? 2 * ox - cx : ox;
                    cy = last == 'Q' || last == 'T' ? 2 * oy - cy : oy;
                    q.quadTo(cx, cy, x, y);
                    break;
                case 'C': cx = a[2]; cy = a[3]; q.cubicTo(a[0], a[1], cx, cy, x, y); break;
                case 'S': {
                    boolean smooth = last == 'C' || last == 'S';
                    float bx = smooth ? 2 * ox - cx : ox, by = smooth ? 2 * oy - cy : oy;
                    cx = a[0];
                    cy = a[1];
                    q.cubicTo(bx, by, cx, cy, x, y);
                    break;
                }
                default: q.lineTo(x, y);
            }
            last = u;
        }
    }
}

package com.zatsm1ka.launcheryou;

/** Turns a colored icon into a one-color one. Plain Java on pixels: checked on a computer. */
final class Mono {
    private Mono() {}

    /** Strength of the drawing in every pixel, 0..255: how far the finished icon is from its own background. */
    static int[] layers(int[] full, int[] back) {
        int[] v = new int[full.length];
        for (int i = 0; i < full.length; i++) v[i] = far(full[i], back[i]);
        int n = (int) Math.round(Math.sqrt(full.length));
        int[] out = clean(v, 14);
        if (out != null && sum(out) <= 120) return out;
        // the drawing covers the whole plate: count from the colors at its edge instead
        int[] two = plate(full, n, 0, 0, n - 1, n - 1);
        return two != null && (out == null || sum(two) < sum(out)) ? two : out == null ? new int[full.length] : out;
    }

    /** An old icon in one piece, transparent around. */
    static int[] flat(int[] p, int n) {
        int seen = 0, l = n, t = n, r = -1, b = -1;
        for (int i = 0; i < p.length; i++) {
            if (p[i] >>> 24 < 128) continue;
            seen++;
            l = Math.min(l, i % n);
            r = Math.max(r, i % n);
            t = Math.min(t, i / n);
            b = Math.max(b, i / n);
        }
        int[] out = new int[p.length];
        if (r < 0) return out;
        if (seen > .72 * (r - l + 1) * (b - t + 1)) {
            int[] on = plate(p, n, l, t, r, b);
            if (on != null) return on;
        }
        for (int i = 0; i < p.length; i++) out[i] = p[i] >>> 24;
        return out;
    }

    /**
     * A drawing on a filled plate. The plate may be a gradient: a sloping color is fitted to its edge, and what is
     * still left of it there is cut off, so nothing of the background shines through.
     */
    private static int[] plate(int[] p, int n, int l, int t, int r, int b) {
        double[][] m = new double[3][4], k = new double[3][];
        double[][] right = new double[3][3];
        int[] ring = new int[96];
        int count = 0;
        for (int step = 0; step < 96; step++) {
            double a = step * Math.PI / 24, q = step < 48 ? .455 : .40;
            int x = (int) Math.round((l + r) / 2.0 + Math.cos(a) * (r - l) * q), y = (int) Math.round((t + b) / 2.0 + Math.sin(a) * (b - t) * q);
            int at = Math.max(0, Math.min(n - 1, y)) * n + Math.max(0, Math.min(n - 1, x));
            if (p[at] >>> 24 < 200) continue;
            ring[count++] = at;
            double[] v = {1, x / (double) n, y / (double) n};
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) m[i][j] += v[i] * v[j];
                for (int c = 0; c < 3; c++) right[c][i] += v[i] * (p[at] >> 16 - 8 * c & 255);
            }
        }
        if (count < 12) return null;
        for (int c = 0; c < 3; c++) {
            k[c] = solve(m, right[c]);
            if (k[c] == null) return null;
        }
        int[] v = new int[p.length];
        double cx = (l + r) / 2.0, cy = (t + b) / 2.0, w = r - l + 1, h = b - t + 1;
        for (int i = 0; i < p.length; i++) {
            // corners of the plate are never a part of the drawing
            boolean corner = Math.hypot((i % n - cx) / w, (i / n - cy) / h) > .5;
            v[i] = corner || p[i] >>> 24 < 40 ? 0 : far(p[i], color(k, i, n)) * (p[i] >>> 24) / 255;
        }
        int[] left = new int[count];
        for (int i = 0; i < count; i++) left[i] = v[ring[i]];
        java.util.Arrays.sort(left);
        return clean(v, Math.max(14, Math.min(90, left[count * 7 / 10] * 5 / 4)));
    }

    private static int color(double[][] k, int i, int n) {
        double x = i % n / (double) n, y = i / n / (double) n;
        int out = 0;
        for (int c = 0; c < 3; c++) out = out << 8 | (int) Math.max(0, Math.min(255, k[c][0] + k[c][1] * x + k[c][2] * y));
        return out | 0xFF000000;
    }

    private static double[] solve(double[][] m, double[] right) {
        double[][] a = new double[3][4];
        for (int i = 0; i < 3; i++) {
            System.arraycopy(m[i], 0, a[i], 0, 3);
            a[i][3] = right[i];
        }
        for (int i = 0; i < 3; i++) {
            int best = i;
            for (int j = i + 1; j < 3; j++) if (Math.abs(a[j][i]) > Math.abs(a[best][i])) best = j;
            double[] x = a[i];
            a[i] = a[best];
            a[best] = x;
            if (Math.abs(a[i][i]) < 1e-9) return null;
            for (int j = 0; j < 3; j++) {
                if (j == i) continue;
                double f = a[j][i] / a[i][i];
                for (int c = i; c < 4; c++) a[j][c] -= f * a[i][c];
            }
        }
        return new double[]{a[0][3] / a[0][0], a[1][3] / a[1][1], a[2][3] / a[2][2]};
    }

    /** The usual color a little inside the edge of the shape. */
    static int edge(int[] p, int n, int l, int t, int r, int b) {
        long sr = 0, sg = 0, sb = 0, k = 0;
        for (int step = 0; step < 24; step++) {
            double a = step * Math.PI / 12, q = .44;
            int x = (int) ((l + r) / 2.0 + Math.cos(a) * (r - l) * q), y = (int) ((t + b) / 2.0 + Math.sin(a) * (b - t) * q);
            int c = p[Math.max(0, Math.min(n - 1, y)) * n + Math.max(0, Math.min(n - 1, x))];
            if (c >>> 24 < 200) continue;
            sr += c >> 16 & 255;
            sg += c >> 8 & 255;
            sb += c & 255;
            k++;
        }
        if (k == 0) return p[(t + b) / 2 * n + (l + r) / 2] | 0xFF000000;
        return 0xFF000000 | (int) (sr / k) << 16 | (int) (sg / k) << 8 | (int) (sb / k);
    }

    private static int far(int a, int b) {
        int r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), l = (a & 255) - (b & 255);
        return (int) Math.min(255, Math.sqrt(.30 * r * r + .59 * g * g + .11 * l * l) * 1.6);
    }

    /** Average strength, 0..255. */
    private static int sum(int[] v) {
        long s = 0;
        for (int x : v) s += x;
        return (int) (s / v.length);
    }

    /** Flat like a drawn sign: background off, drawing solid, only a much weaker part a tone lighter. @return null when nothing is left */
    private static int[] clean(int[] v, int floor) {
        int[] count = new int[256];
        int all = 0, top = 255;
        for (int x : v) {
            count[x]++;
            if (x > floor + 10) all++;
        }
        if (all < v.length / 100) return null;
        for (int left = all / 4; top > floor + 30 && (left -= count[top]) > 0; ) top--;
        int[] out = new int[v.length];
        for (int i = 0; i < v.length; i++) {
            float x = (v[i] - floor) / (float) Math.max(1, top - floor);
            float body = step(x, .10f, .34f);
            out[i] = Math.round(255 * body * (.72f + .28f * step(x, .50f, .62f)));
        }
        return out;
    }

    private static float step(float x, float a, float b) {
        float t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }
}

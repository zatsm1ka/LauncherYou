package com.zatsm1ka.launcheryou;

/** Turns a colored icon into a one-color one. Plain Java on pixels: checked on a computer. */
final class Mono {
    private Mono() {}

    /** Strength of the drawing in every pixel, 0..255: how far the finished icon is from its own background. */
    static int[] layers(int[] full, int[] back) {
        int[] out = new int[full.length];
        for (int i = 0; i < full.length; i++) out[i] = far(full[i], back[i]);
        return stretch(out, full);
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
            // a filled plate: its color is the background, only the drawing on it stays
            int back = edge(p, n, l, t, r, b);
            for (int i = 0; i < p.length; i++) out[i] = far(p[i], back) * (p[i] >>> 24) / 255;
            return stretch(out, p);
        }
        for (int i = 0; i < p.length; i++) out[i] = (p[i] >>> 24) * (255 - light(p[i]) * 45 / 100) / 255;
        return out;
    }

    /** The usual color a little inside the edge of the shape. */
    static int edge(int[] p, int n, int l, int t, int r, int b) {
        int in = Math.max(1, (r - l) / 12);
        int[] at = {t + in, t + in * 2, b - in * 2, b - in};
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
        if (k == 0) return p[at[0] * n + (l + r) / 2] | 0xFF000000;
        return 0xFF000000 | (int) (sr / k) << 16 | (int) (sg / k) << 8 | (int) (sb / k);
    }

    private static int far(int a, int b) {
        int r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), l = (a & 255) - (b & 255);
        return (int) Math.min(255, Math.sqrt(.30 * r * r + .59 * g * g + .11 * l * l) * 1.6);
    }

    static int light(int c) { return (30 * (c >> 16 & 255) + 59 * (c >> 8 & 255) + 11 * (c & 255)) / 100; }

    /** The strongest parts become solid. A drawing that covers everything is shown by its light and shade. */
    private static int[] stretch(int[] v, int[] picture) {
        int[] count = new int[256];
        for (int x : v) count[x]++;
        int all = 0, top = 255;
        for (int x : v) if (x > 24) all++;
        if (all < v.length / 200) return shade(picture);
        for (int left = all / 5; top > 40 && (left -= count[top]) > 0; ) top--;
        long sum = 0;
        int[] out = new int[v.length];
        for (int i = 0; i < v.length; i++) {
            int x = Math.min(255, Math.max(0, v[i] - 10) * 255 / Math.max(1, top - 10));
            out[i] = x;
            sum += x;
        }
        return sum > 168L * v.length ? shade(picture) : out;
    }

    private static int[] shade(int[] p) {
        int lo = 255, hi = 0;
        long sum = 0;
        for (int c : p) {
            int l = light(c);
            lo = Math.min(lo, l);
            hi = Math.max(hi, l);
            sum += l;
        }
        boolean bright = sum / p.length > (lo + hi) / 2;
        int[] out = new int[p.length];
        for (int i = 0; i < p.length; i++) {
            int l = (light(p[i]) - lo) * 255 / Math.max(1, hi - lo);
            out[i] = (bright ? 255 - l : l) * (p[i] >>> 24) / 255;
        }
        return out;
    }
}

package com.zatsm1ka.launcheryou;

import java.util.Arrays;

/**
 * Makes a one-color sign out of a colored icon. The picture is cut into pieces along sharp edges; a gradient has none,
 * so it stays one piece. The background goes away, the pieces on it become solid, what lies on them becomes a hole and so on.
 */
final class Mono {
    private Mono() {}

    /**
     * @param p     the whole icon, n by n
     * @param mine  strength of the drawing 0..255: the front layer of a new icon or the opacity of an old one
     * @param layer true for a new icon with a separate background
     * @return true where the sign is
     */
    static boolean[] sign(int[] p, int[] mine, int n, boolean layer) {
        int all = n * n, front = 0;
        for (int v : mine) if (v >= 128) front++;
        // some icons keep everything on the back layer: then the whole picture is looked at
        if (front < all / 100) {
            mine = new int[all];
            Arrays.fill(mine, 255);
        }
        int[] id = new int[all], queue = new int[all];
        int count = 0;
        for (int limit : new int[]{7, 11, 17, 26, 40}) {
            count = pieces(p, mine, n, limit, id, queue);
            if (count <= 13) break;
        }
        grow(mine, n, id, queue);
        boolean[] out = new boolean[all];
        if (count == 0) {
            for (int i = 0; i < all; i++) out[i] = mine[i] >= 128;
            return out;
        }

        boolean plate = false;
        if (layer) {
            // the background may be painted on the front layer too
            int[] rim = new int[count + 1];
            for (int s = 0; s < 96; s++) {
                double a = s * Math.PI / 48;
                rim[id[at(n / 2.0 + Math.cos(a) * n * .47, n / 2.0 + Math.sin(a) * n * .47, n)]]++;
            }
            for (int k = 1; k <= count; k++) if (rim[k] >= 48) plate |= drop(id, k);
        }
        for (int turn = 0; turn < 2; turn++) {
            int k = under(id, n, count, layer || turn > 0);
            if (k == 0) break;
            plate |= drop(id, k);
        }
        if (layer || plate) scraps(id, n, count);

        int[] deep = depth(id, n, count);
        int gap = Math.max(1, Math.round(n / 64f)), seen = 0;
        for (int i = 0; i < all; i++) {
            if (deep[id[i]] % 2 == 0) continue;
            // two solid pieces side by side stay apart
            boolean cut = false;
            int x = i % n, y = i / n;
            for (int s = 0; s < 8 && !cut; s++) {
                int a = x + Math.round(gap * DX[s]), b = y + Math.round(gap * DY[s]);
                if (a < 0 || b < 0 || a >= n || b >= n) continue;
                int o = id[b * n + a];
                cut = o != id[i] && deep[o] % 2 == 1;
            }
            out[i] = !cut;
            if (!cut) seen++;
        }
        if (seen > all / 150) return out;
        for (int i = 0; i < all; i++) out[i] = mine[i] >= 128;
        return out;
    }

    private static final float[] DX = {1, -1, 0, 0, .7f, -.7f, .7f, -.7f}, DY = {0, 0, 1, -1, .7f, .7f, -.7f, -.7f};

    private static int at(double x, double y, int n) { return Math.max(0, Math.min(n - 1, (int) y)) * n + Math.max(0, Math.min(n - 1, (int) x)); }

    private static boolean drop(int[] id, int k) {
        for (int i = 0; i < id.length; i++) if (id[i] == k) id[i] = 0;
        return true;
    }

    /** Numbers the pieces from 1; 0 is the background, -1 a crumb between them. @return how many */
    private static int pieces(int[] p, int[] mine, int n, int limit, int[] id, int[] queue) {
        Arrays.fill(id, 0);
        int count = 0, small = Math.max(6, n * n / 700), max = limit * limit;
        for (int i = 0; i < id.length; i++) {
            if (id[i] != 0 || mine[i] < 128) continue;
            int end = 0;
            queue[end++] = i;
            id[i] = ++count;
            for (int k = 0; k < end; k++) {
                int c = queue[k], x = c % n, y = c / n;
                for (int s = 0; s < 4; s++) {
                    int a = x + (int) DX[s], b = y + (int) DY[s], o = b * n + a;
                    if (a < 0 || b < 0 || a >= n || b >= n || id[o] != 0 || mine[o] < 128 || far(p[c], p[o]) > max) continue;
                    id[o] = count;
                    queue[end++] = o;
                }
            }
            // a line one or two pixels wide is an edge, not a piece
            int body = 0;
            for (int k = 0; k < end; k++) {
                int c = queue[k], x = c % n, y = c / n;
                if (x > 0 && y > 0 && x < n - 1 && y < n - 1 && id[c - 1] == count && id[c + 1] == count && id[c - n] == count && id[c + n] == count) body++;
            }
            if (end >= small && body > end / 8) continue;
            for (int k = 0; k < end; k++) id[queue[k]] = -1;
            count--;
        }
        return count;
    }

    /** Crumbs, mostly the soft pixels of an edge, go to the nearest piece. */
    private static void grow(int[] mine, int n, int[] id, int[] queue) {
        int end = 0;
        for (int i = 0; i < id.length; i++) if (id[i] >= 0) queue[end++] = i;
        for (int k = 0; k < end; k++) {
            int c = queue[k], x = c % n, y = c / n;
            for (int s = 0; s < 4; s++) {
                int a = x + (int) DX[s], b = y + (int) DY[s], o = b * n + a;
                if (a < 0 || b < 0 || a >= n || b >= n || id[o] != -1) continue;
                id[o] = id[c];
                queue[end++] = o;
            }
        }
        for (int i = 0; i < id.length; i++) if (id[i] < 0) id[i] = 0;
    }

    /** @return the piece that is a plate under everything else, 0 when there is none */
    private static int under(int[] id, int n, int count, boolean layer) {
        int l = n, t = n, r = -1, b = -1, area = 0, line = 0;
        int[] size = new int[count + 1], edge = new int[count + 1];
        for (int i = 0; i < id.length; i++) {
            if (id[i] == 0) continue;
            int x = i % n, y = i / n;
            l = Math.min(l, x);
            r = Math.max(r, x);
            t = Math.min(t, y);
            b = Math.max(b, y);
            area++;
            size[id[i]]++;
            boolean out = x == 0 || y == 0 || x == n - 1 || y == n - 1 || id[i - 1] == 0 || id[i + 1] == 0 || id[i - n] == 0 || id[i + n] == 0;
            if (!out) continue;
            edge[id[i]]++;
            line++;
        }
        if (r < 0) return 0;
        int w = r - l + 1, h = b - t + 1;
        if (area < .70 * w * h || Math.max(w, h) > 1.25 * Math.min(w, h) || layer && Math.max(w, h) < .78 * n) return 0;
        for (int k = 1; k <= count; k++) if (edge[k] > .85 * line && area - size[k] > .03 * area) return k;
        return 0;
    }

    /** Bands and scraps at the rim belong to the background: a part of the sign comes near the middle. */
    private static void scraps(int[] id, int n, int count) {
        double[] near = new double[count + 1];
        Arrays.fill(near, n);
        for (int i = 0; i < id.length; i++) if (id[i] > 0) near[id[i]] = Math.min(near[id[i]], Math.hypot(i % n - n / 2.0, i / n - n / 2.0));
        for (int i = 0; i < id.length; i++) if (id[i] > 0 && near[id[i]] > .34 * n) id[i] = 0;
    }

    /** How many edges lie between a piece and the background. */
    private static int[] depth(int[] id, int n, int count) {
        int[][] touch = new int[count + 1][count + 1];
        for (int i = 0; i < id.length; i++) {
            int a = id[i];
            if (i % n < n - 1 && id[i + 1] != a) { touch[a][id[i + 1]]++; touch[id[i + 1]][a]++; }
            if (i / n < n - 1 && id[i + n] != a) { touch[a][id[i + n]]++; touch[id[i + n]][a]++; }
        }
        int[] deep = new int[count + 1];
        Arrays.fill(deep, -1);
        deep[0] = 0;
        for (int d = 0; d <= count; d++) {
            for (int a = 0; a <= count; a++) if (deep[a] == d) for (int b = 1; b <= count; b++) if (deep[b] < 0 && touch[a][b] > n / 28) deep[b] = d + 1;
        }
        for (int k = 0; k <= count; k++) if (deep[k] < 0) deep[k] = 1;
        return deep;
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

    /** Squared difference of two colors, 0..65025. */
    private static int far(int a, int b) {
        int r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), l = (a & 255) - (b & 255);
        return (3 * r * r + 5 * g * g + 2 * l * l) / 10;
    }
}

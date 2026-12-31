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
     * @return true where the sign is, null when it can not be told from its background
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
        if (count == 0) return faint(p, mine, n, layer);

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
        }
        engrave(p, id, deep, n, count, out);
        trim(out, n);
        for (boolean x : out) if (x) seen++;
        // a bare disc says nothing: the picture itself is better
        if ((layer || plate) && blank(out, n)) return faint(p, mine, n, layer);
        // almost everything is "sign": then it is a plate whose drawing was not noticed
        int body = 0;
        for (int v : mine) if (v >= 128) body++;
        if (seen > all / 150 && seen < .95 * body) return out;
        return faint(p, mine, n, layer);
    }

    /** One solid disc or square without any drawing in it. */
    static boolean blank(boolean[] v, int n) {
        int l = n, t = n, r = -1, b = -1, area = 0;
        for (int i = 0; i < v.length; i++) {
            if (!v[i]) continue;
            area++;
            l = Math.min(l, i % n);
            r = Math.max(r, i % n);
            t = Math.min(t, i / n);
            b = Math.max(b, i / n);
        }
        int w = r - l + 1, h = b - t + 1;
        if (area == 0) return true;
        if (Math.max(w, h) > 1.12 * Math.min(w, h) || area < .765 * w * h) return false;
        // corners cut off evenly, nothing missing inside
        int in = 0, full = 0;
        for (int y = t; y <= b; y++) for (int x = l; x <= r; x++) {
            if (Math.hypot((x - (l + r) / 2.0) / w, (y - (t + b) / 2.0) / h) > .47) continue;
            full++;
            if (v[y * n + x]) in++;
        }
        return in > .985 * full;
    }

    /** Thin or pale lines inside a large solid piece were too weak to be pieces themselves: they are cut out of it. */
    private static void engrave(int[] p, int[] id, int[] deep, int n, int count, boolean[] out) {
        int all = n * n, in = Math.max(2, n / 45);
        for (int k = 1; k <= count; k++) {
            if (deep[k] % 2 == 0) continue;
            boolean[] me = new boolean[all];
            int area = 0;
            for (int i = 0; i < all; i++) if (id[i] == k) {
                me[i] = true;
                area++;
            }
            if (area < all / 12) continue;
            // the soft rim of the piece has other colors anyway
            me = spread(me, n, in, false);
            int[] d = new int[all];
            double limit = 1e9;
            double[][] c3 = null;
            for (int turn = 0; turn < 3; turn++) {
                double[][] m = new double[3][3], right = new double[3][3];
                double sum = 0;
                int used = 0;
                for (int i = 0; i < all; i++) {
                    if (!me[i] || turn > 0 && d[i] > limit) continue;
                    double[] v = {1, i % n / (double) n, i / n / (double) n};
                    for (int x = 0; x < 3; x++) {
                        for (int y = 0; y < 3; y++) m[x][y] += v[x] * v[y];
                        for (int c = 0; c < 3; c++) right[c][x] += v[x] * (p[i] >> 16 - 8 * c & 255);
                    }
                    used++;
                }
                if (used < all / 40) return;
                c3 = new double[3][];
                for (int c = 0; c < 3; c++) if ((c3[c] = solve(m, right[c])) == null) return;
                used = 0;
                for (int i = 0; i < all; i++) {
                    if (!me[i]) continue;
                    int back = 0;
                    for (int c = 0; c < 3; c++) back = back << 8 | (int) Math.max(0, Math.min(255, c3[c][0] + c3[c][1] * (i % n) / n + c3[c][2] * (i / n) / n));
                    sum += d[i] = (int) Math.sqrt(far(p[i], back));
                    used++;
                }
                // what fits the slope of color stays for the next turn
                limit = Math.max(6, sum / Math.max(1, used) * 1.1);
            }
            double level = Math.max(15, limit * 1.6);
            boolean[] cut = new boolean[all];
            for (int i = 0; i < all; i++) cut[i] = me[i] && d[i] > level;
            int left = big(cut, n, Math.max(10, all / 900)), body = 0;
            for (boolean x : me) if (x) body++;
            if (left < .015 * body || left > .5 * body) continue;
            // a drawing has sharp edges; where the color only slides away it is a gradient
            int step = Math.max(2, n / 75), rim = 0, sharp = 0;
            for (int i = 0; i < all; i++) {
                int x = i % n, y = i / n;
                if (!cut[i] || x < step || y < step || x >= n - step || y >= n - step) continue;
                for (int s = 0; s < 4; s++) {
                    int near = i + (int) DX[s] + (int) DY[s] * n, out3 = i + step * ((int) DX[s] + (int) DY[s] * n), in3 = i - step / 2 * ((int) DX[s] + (int) DY[s] * n);
                    if (cut[near] || !me[out3]) continue;
                    rim++;
                    if (Math.sqrt(far(p[in3], p[out3])) > level * .8) sharp++;
                }
            }
            if (sharp < .55 * rim) continue;
            cut = spread(cut, n, 1, true);
            for (int i = 0; i < all; i++) if (cut[i] && me[i]) out[i] = false;
        }
    }

    /** Thin leftovers beside a massive sign are edges of a shadow or of a colored double, not a part of the drawing. */
    private static void trim(boolean[] v, int n) {
        int all = 0, core = 0;
        for (boolean x : v) if (x) all++;
        boolean[] fat = spread(v, n, Math.max(1, Math.round(n / 48f)), false);
        for (boolean x : fat) if (x) core++;
        // a sign made of lines only: nothing tells its parts from leftovers
        if (all == 0 || core < all / 7) return;
        boolean[] some = spread(v, n, Math.max(1, Math.round(n / 110f)), false), near = spread(fat, n, Math.round(n / 9f), true);
        boolean[] seen = new boolean[v.length];
        int[] queue = new int[v.length];
        for (int i = 0; i < v.length; i++) {
            if (!v[i] || seen[i]) continue;
            int end = 0, thick = 0, by = 0;
            queue[end++] = i;
            seen[i] = true;
            for (int k = 0; k < end; k++) {
                int c = queue[k], x = c % n, y = c / n;
                if (some[c]) thick++;
                if (near[c]) by++;
                for (int s = 0; s < 4; s++) {
                    int a = x + (int) DX[s], b = y + (int) DY[s], o = b * n + a;
                    if (a < 0 || b < 0 || a >= n || b >= n || !v[o] || seen[o]) continue;
                    seen[o] = true;
                    queue[end++] = o;
                }
            }
            if (end < all / 6 && thick < end / 12 && by > end / 2) for (int k = 0; k < end; k++) v[queue[k]] = false;
        }
    }

    /** Opacity of every point with an even edge: without it the steps of the cut are seen. */
    static int[] soft(boolean[] v, int n) {
        int g = Math.max(1, Math.round(n / 130f));
        float[] a = new float[v.length];
        for (int i = 0; i < a.length; i++) a[i] = v[i] ? 1 : 0;
        // three passes of an average are almost a bell
        for (int turn = 0; turn < 6; turn++) {
            int step = turn % 2 == 0 ? 1 : n;
            float[] o = new float[a.length];
            for (int line = 0; line < n; line++) {
                int first = step == 1 ? line * n : line;
                float sum = 0;
                for (int k = -g; k <= g; k++) sum += k < 0 || k >= n ? 0 : a[first + k * step];
                for (int k = 0; k < n; k++) {
                    o[first + k * step] = sum / (2 * g + 1);
                    if (k + g + 1 < n) sum += a[first + (k + g + 1) * step];
                    if (k - g >= 0) sum -= a[first + (k - g) * step];
                }
            }
            a = o;
        }
        int[] out = new int[a.length];
        for (int i = 0; i < out.length; i++) {
            // a thin line gets weaker by the average: it must not vanish
            float k = Math.max(0, Math.min(1, (a[i] - .5f) * 2.4f + (v[i] ? .62f : .5f)));
            out[i] = Math.round(255 * k);
        }
        return out;
    }

    /** Keeps only connected spots of this size and more. @return how many points are left */
    private static int big(boolean[] v, int n, int min) {
        boolean[] seen = new boolean[v.length];
        int[] queue = new int[v.length];
        int left = 0;
        for (int i = 0; i < v.length; i++) {
            if (!v[i] || seen[i]) continue;
            int end = 0;
            queue[end++] = i;
            seen[i] = true;
            for (int k = 0; k < end; k++) {
                int x = queue[k] % n, y = queue[k] / n;
                for (int a = Math.max(0, x - 1); a <= Math.min(n - 1, x + 1); a++) for (int b = Math.max(0, y - 1); b <= Math.min(n - 1, y + 1); b++) {
                    int o = b * n + a;
                    if (!v[o] || seen[o]) continue;
                    seen[o] = true;
                    queue[end++] = o;
                }
            }
            if (end >= min) left += end;
            else for (int k = 0; k < end; k++) v[queue[k]] = false;
        }
        return left;
    }

    /** No sharp edges: the background is taken as an even slope of color, the sign is whatever differs from it. */
    private static boolean[] faint(int[] p, int[] mine, int n, boolean layer) {
        int all = n * n, l = n, t = n, r = -1, b = -1, area = 0;
        boolean[] out = new boolean[all];
        for (int i = 0; i < all; i++) {
            if (mine[i] < 128) continue;
            out[i] = true;
            area++;
            l = Math.min(l, i % n);
            r = Math.max(r, i % n);
            t = Math.min(t, i / n);
            b = Math.max(b, i / n);
        }
        int w = r - l + 1, h = b - t + 1;
        // a shape of its own, not a plate
        if (area == 0 || area < .7 * w * h || Math.max(w, h) > 1.25 * Math.min(w, h) || layer && Math.max(w, h) < .78 * n) return area == 0 ? null : out;
        double[][] m = new double[3][3], right = new double[3][3];
        for (int s = 0; s < 192; s++) {
            double a = s * Math.PI / 48, q = s < 96 ? .46 : .42;
            int i = at((l + r) / 2.0 + Math.cos(a) * w * q, (t + b) / 2.0 + Math.sin(a) * h * q, n);
            if (mine[i] < 128) continue;
            double[] v = {1, i % n / (double) n, i / n / (double) n};
            for (int x = 0; x < 3; x++) {
                for (int y = 0; y < 3; y++) m[x][y] += v[x] * v[y];
                for (int c = 0; c < 3; c++) right[c][x] += v[x] * (p[i] >> 16 - 8 * c & 255);
            }
        }
        double[][] k = new double[3][];
        for (int c = 0; c < 3; c++) if ((k[c] = solve(m, right[c])) == null) return null;
        int[] d = new int[all];
        int top = 0;
        for (int i = 0; i < all; i++) {
            if (mine[i] < 128 || Math.hypot((i % n - (l + r) / 2.0) / w, (i / n - (t + b) / 2.0) / h) > .46) continue;
            int back = 0;
            for (int c = 0; c < 3; c++) back = back << 8 | (int) Math.max(0, Math.min(255, k[c][0] + k[c][1] * (i % n) / n + k[c][2] * (i / n) / n));
            top = Math.max(top, d[i] = (int) Math.sqrt(far(p[i], back)));
        }
        if (top < 14) return null;
        int level = Math.max(7, top / 7), seen = 0;
        for (int i = 0; i < all; i++) out[i] = d[i] > level;
        // where the sign crosses the color of the background a thin gap stays: it is closed
        int g = Math.max(1, n / 30);
        out = spread(spread(out, n, g, true), n, g, false);
        for (boolean x : out) if (x) seen++;
        return seen < all / 60 || seen > .6 * area ? null : out;
    }

    /** Grows the shape by g pixels or, with on false, shrinks it. */
    private static boolean[] spread(boolean[] v, int n, int g, boolean on) {
        for (int turn = 0; turn < 2; turn++) {
            int step = turn == 0 ? 1 : n;
            boolean[] o = new boolean[v.length];
            for (int i = 0; i < v.length; i++) {
                boolean hit = !on;
                int at = turn == 0 ? i % n : i / n;
                for (int s = -g; s <= g; s++) {
                    if (at + s < 0 || at + s >= n) continue;
                    if (v[i + s * step] == on) { hit = on; break; }
                }
                o[i] = hit;
            }
            v = o;
        }
        return v;
    }

    private static double[] solve(double[][] m, double[] v) {
        double a = m[0][0], b = m[0][1], c = m[0][2], d = m[1][0], e = m[1][1], f = m[1][2], g = m[2][0], h = m[2][1], i = m[2][2];
        double x = e * i - f * h, y = f * g - d * i, z = d * h - e * g, det = a * x + b * y + c * z;
        if (Math.abs(det) < 1e-6) return null;
        return new double[]{(x * v[0] + (c * h - b * i) * v[1] + (b * f - c * e) * v[2]) / det,
                (y * v[0] + (a * i - c * g) * v[1] + (c * d - a * f) * v[2]) / det,
                (z * v[0] + (b * g - a * h) * v[1] + (a * e - b * d) * v[2]) / det};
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

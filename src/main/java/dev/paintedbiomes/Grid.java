package dev.paintedbiomes;

import java.util.Arrays;

public final class Grid {
    private Grid() {}

    /** Hedef hücrelere yaklaşık öklid mesafesi (hücre), iki geçişli chamfer. */
    public static float[] dist(boolean[] t, int w, int h) {
        final float INF = 1e6f, D = 1.4142f;
        float[] d = new float[w * h];
        Arrays.fill(d, INF);
        for (int i = 0; i < d.length; i++) if (t[i]) d[i] = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x; float v = d[i];
            if (x > 0) v = Math.min(v, d[i - 1] + 1);
            if (y > 0) {
                v = Math.min(v, d[i - w] + 1);
                if (x > 0) v = Math.min(v, d[i - w - 1] + D);
                if (x < w - 1) v = Math.min(v, d[i - w + 1] + D);
            }
            d[i] = v;
        }
        for (int y = h - 1; y >= 0; y--) for (int x = w - 1; x >= 0; x--) {
            int i = y * w + x; float v = d[i];
            if (x < w - 1) v = Math.min(v, d[i + 1] + 1);
            if (y < h - 1) {
                v = Math.min(v, d[i + w] + 1);
                if (x < w - 1) v = Math.min(v, d[i + w + 1] + D);
                if (x > 0) v = Math.min(v, d[i + w - 1] + D);
            }
            d[i] = v;
        }
        return d;
    }
}

package dev.paintedbiomes;

import java.util.ArrayList;
import java.util.List;

/** Boş hücreleri iklime ve kıyı mesafesine göre otomatik doldurur. */
public final class AutoFill {
    private AutoFill() {}

    public interface Pal {
        int size();
        String id(int i);
        boolean land(int i);
        boolean auto(int i);
        float t(int i);
        float h(int i);
    }

    private static float hs(int x, int y, int s) {
        int n = x * 374761393 + y * 668265263 + s * 1274126177;
        n = (n ^ (n >>> 13)) * 1274126177;
        return (float) (((n ^ (n >>> 16)) & 0xFFFFFFFFL) / 4294967296.0);
    }

    private static float sst(float t) { return t * t * (3 - 2 * t); }

    private static float vn(float x, float y, int s) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = sst(x - ix), fy = sst(y - iy);
        float a = hs(ix, iy, s), b = hs(ix + 1, iy, s), c = hs(ix, iy + 1, s), d = hs(ix + 1, iy + 1, s);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    private static float fbm(float x, float y, float f, int s) {
        return 0.65f * vn(x / f, y / f, s) + 0.35f * vn(x / (f / 2.3f), y / (f / 2.3f), s + 7);
    }

    private static int find(Pal p, String id) {
        for (int i = 0; i < p.size(); i++) if (p.id(i).equals(id)) return i + 1;
        return 0;
    }

    /** tm: 0 ekvator ortada, 1 kuzey soğuk/güney sıcak, 2 düz. Dönen değer palet indeksi+1. */
    public static short[] resolve(int w, int h, int scale, short[] bio, byte[] mask, Pal pal, int tm, int seed, boolean beach) {
        int n = w * h;
        boolean[] land = new boolean[n], sea = new boolean[n];
        for (int i = 0; i < n; i++) {
            land[i] = bio[i] != 0 ? pal.land(bio[i] - 1) : mask[i] == 1;
            sea[i] = !land[i];
        }
        float[] dL = Grid.dist(land, w, h), dS = Grid.dist(sea, w, h);
        List<Integer> al = new ArrayList<>();
        for (int i = 0; i < pal.size(); i++) if (pal.land(i) && pal.auto(i) && pal.t(i) >= 0) al.add(i);
        float f = Math.max(6f, 1500f / scale);
        int plains = find(pal, "minecraft:plains");
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            if (bio[i] != 0) { out[i] = bio[i]; continue; }
            int x = i % w, y = i / w;
            float t = tm == 0 ? 1 - Math.abs(2f * y / h - 1) : tm == 1 ? (float) y / (h - 1) : 0.5f;
            t += (fbm(x, y, f * 1.6f, seed) - 0.5f) * (tm == 2 ? 1.6f : 0.5f);
            t = Math.max(0, Math.min(1, t));
            if (land[i]) {
                if (beach && dS[i] <= 1.01f) { out[i] = (short) find(pal, t < 0.2f ? "minecraft:snowy_beach" : "minecraft:beach"); if (out[i] != 0) continue; }
                float hum = fbm(x, y, f, seed + 99);
                int best = -1; float m = 9;
                for (int k : al) {
                    float e = (pal.t(k) - t) * (pal.t(k) - t) + (pal.h(k) - hum) * (pal.h(k) - hum);
                    if (e < m) { m = e; best = k; }
                }
                out[i] = (short) (best >= 0 ? best + 1 : plains);
            } else {
                boolean deep = dL[i] > 1e5f || dL[i] * scale >= 300;
                String k = t < .15f ? "frozen_" : t < .35f ? "cold_" : t < .65f ? "" : t < .85f ? "lukewarm_" : "warm_";
                String id = k.equals("warm_") ? "warm_ocean" : (deep ? "deep_" : "") + (k.isEmpty() ? "ocean" : k + "ocean");
                int idx = find(pal, "minecraft:" + id);
                out[i] = (short) (idx != 0 ? idx : find(pal, "minecraft:ocean"));
            }
        }
        return out;
    }
}

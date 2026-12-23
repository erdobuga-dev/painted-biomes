package dev.paintedbiomes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.core.Registry;
import net.minecraft.world.level.biome.Biome;
import org.slf4j.Logger;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/** map.json'u okur. Harita dünya merkezine (0,0) ortalanır. Sadece boyanmış dünya açıkken aktiftir. */
public final class PaintedMap {
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile PaintedMap active;
    private static volatile Registry<Biome> biomes;

    public final int w, h, scale;
    public final String[] ids;
    private final short[] biome;
    private final float[] cont;
    // arazi karakteri alanları (bulanıklaştırılmış): ağırlık/değer çiftleri
    private final float[] E, EA, RA, C, CA;

    // kıyıya işaretli mesafe (blok) -> continentalness. Kıyıda hızlı yükselir ki kara suyun altında kalmasın.
    private static final float[] SX = {-1600, -600, -250, -40, 0, 25, 100, 600, 1500};
    private static final float[] SY = {-1.0f, -0.6f, -0.4f, -0.27f, -0.2f, -0.02f, 0.1f, 0.3f, 0.5f};
    private static final float LAND_BOOST = 0.06f;

    private PaintedMap(int w, int h, int scale, String[] ids, short[] biome, float[] cont,
                       float[] E, float[] EA, float[] RA, float[] C, float[] CA) {
        this.w = w; this.h = h; this.scale = scale; this.ids = ids; this.biome = biome; this.cont = cont;
        this.E = E; this.EA = EA; this.RA = RA; this.C = C; this.CA = CA;
    }

    public static PaintedMap active() { return active; }
    public static Registry<Biome> biomes() { return biomes; }
    public static void setBiomes(Registry<Biome> r) { biomes = r; }
    public static void clear() { active = null; biomes = null; }

    public static void activate(Path file) {
        try {
            active = load(file);
            LOG.info("[PaintedBiomes] Harita yüklendi: {}x{} hücre, hücre={} blok", active.w, active.h, active.scale);
        } catch (Exception e) {
            active = null;
            LOG.error("[PaintedBiomes] map.json okunamadı ({}): {}", file, e.toString());
        }
    }

    private static int[] decode(JsonArray a, int n) {
        int[] out = new int[n];
        int p = 0;
        for (int i = 0; i + 1 < a.size() && p < n; i += 2) {
            int v = a.get(i).getAsInt(), c = a.get(i + 1).getAsInt();
            for (int k = 0; k < c && p < n; k++) out[p++] = v;
        }
        return out;
    }

    private static PaintedMap load(Path p) throws Exception {
        JsonObject o;
        try (Reader r = Files.newBufferedReader(p)) { o = JsonParser.parseReader(r).getAsJsonObject(); }
        int w = o.get("w").getAsInt(), h = o.get("h").getAsInt(), s = o.get("scale").getAsInt();
        JsonArray idsA = o.getAsJsonArray("ids");
        String[] ids = new String[idsA.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = idsA.get(i).getAsString();
        int[] b = decode(o.getAsJsonArray("biomes"), w * h);
        int[] l = decode(o.getAsJsonArray("land"), w * h);
        short[] biome = new short[w * h];
        boolean[] land = new boolean[w * h], sea = new boolean[w * h];
        for (int i = 0; i < w * h; i++) { biome[i] = (short) b[i]; land[i] = l[i] == 1; sea[i] = !land[i]; }
        float[] dSea = Grid.dist(sea, w, h), dLand = Grid.dist(land, w, h);
        int n = w * h;
        float[] cont = new float[n], E = new float[n], EA = new float[n], RA = new float[n], C = new float[n], CA = new float[n];
        float[][] prof = new float[ids.length][];
        for (int k = 0; k < ids.length; k++) prof[k] = TerrainProfile.of(ids[k]);
        for (int i = 0; i < n; i++) {
            float sd = land[i] ? (dSea[i] - 0.5f) * s : -(dLand[i] - 0.5f) * s;
            cont[i] = spline(sd) + (land[i] ? LAND_BOOST : 0f);
            int bi = biome[i];
            float[] pr = bi >= 0 && bi < prof.length ? prof[bi] : null;
            if (pr != null && land[i]) {
                E[i] = pr[0]; EA[i] = pr[0] * pr[1]; RA[i] = pr[0] * pr[2];
                float ramp = Math.max(0f, Math.min(1f, sd / 150f));
                C[i] = pr[3] * ramp; CA[i] = C[i] * pr[4];
            }
        }
        int r = Math.max(1, Math.round(200f / s));
        for (float[] a : new float[][]{E, EA, RA, C, CA}) { blur(a, w, h, r); blur(a, w, h, r); }
        return new PaintedMap(w, h, s, ids, biome, cont, E, EA, RA, C, CA);
    }

    /** Kutu bulanıklaştırma (ayrılabilir), kenar değerleri tekrarlanır. */
    private static void blur(float[] a, int w, int h, int r) {
        float[] t = new float[a.length];
        float inv = 1f / (2 * r + 1);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float sum = 0;
                for (int k = -r; k <= r; k++) sum += a[y * w + Math.max(0, Math.min(w - 1, x + k))];
                t[y * w + x] = sum * inv;
            }
        }
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                float sum = 0;
                for (int k = -r; k <= r; k++) sum += t[Math.max(0, Math.min(h - 1, y + k)) * w + x];
                a[y * w + x] = sum * inv;
            }
        }
    }

    private static float spline(float x) {
        if (x <= SX[0]) return SY[0];
        for (int i = 1; i < SX.length; i++)
            if (x <= SX[i]) return SY[i - 1] + (SY[i] - SY[i - 1]) * (x - SX[i - 1]) / (SX[i] - SX[i - 1]);
        return SY[SY.length - 1];
    }

    public int biomeAt(int bx, int bz) {
        int x = Math.floorDiv(bx + w * scale / 2, scale), z = Math.floorDiv(bz + h * scale / 2, scale);
        if (x < 0 || z < 0 || x >= w || z >= h) return -1;
        return biome[z * w + x];
    }

    /** Hücre merkezleri arasında çift doğrusal örnekleme. bx,bz harita yerel blok koordinatı. */
    private float sample(float[] a, int bx, int bz) {
        float fx = (bx + 0.5f) / scale - 0.5f, fz = (bz + 0.5f) / scale - 0.5f;
        int x0 = (int) Math.floor(fx), z0 = (int) Math.floor(fz);
        float tx = fx - x0, tz = fz - z0;
        int xa = Math.max(0, Math.min(w - 1, x0)), xb = Math.max(0, Math.min(w - 1, x0 + 1));
        int za = Math.max(0, Math.min(h - 1, z0)), zb = Math.max(0, Math.min(h - 1, z0 + 1));
        float p = a[za * w + xa], q = a[za * w + xb], r = a[zb * w + xa], t = a[zb * w + xb];
        float top = p + (q - p) * tx, bot = r + (t - r) * tx;
        return top + (bot - top) * tz;
    }

    public float continentalness(int bx, int bz) {
        bx += w * scale / 2; bz += h * scale / 2;
        float wc = Math.min(1f, sample(C, bx, bz));
        float v = sample(cont, bx, bz) * (1f - wc) + sample(CA, bx, bz);
        float out = Math.max(Math.max(-bx, bx - w * scale), Math.max(-bz, bz - h * scale));
        if (out > 0) { float t = Math.min(1f, out / 256f); v = v + (-1.05f - v) * t; }
        return v;
    }

    public float erosion(int bx, int bz, float vanilla) {
        bx += w * scale / 2; bz += h * scale / 2;
        float we = Math.min(1f, sample(E, bx, bz));
        return vanilla * (1f - we) + sample(EA, bx, bz);
    }

    public float ridges(int bx, int bz, float vanilla) {
        bx += w * scale / 2; bz += h * scale / 2;
        float we = Math.min(1f, sample(E, bx, bz));
        return vanilla * (1f - we) + sample(RA, bx, bz);
    }
}

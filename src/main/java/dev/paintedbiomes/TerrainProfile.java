package dev.paintedbiomes;

import java.util.Locale;

/**
 * Biyom adına göre arazi karakteri. Dönen dizi: {ağırlık, erozyon, sırt(ridges), kıta ağırlığı, hedef kıta değeri}.
 * Düşük erozyon = dağlık, yüksek erozyon = düz. Hedef kıta değeri yüksek = yüksek arazi.
 */
public final class TerrainProfile {
    private TerrainProfile() {}

    private static final float[] MOUNTAIN = {1f, -0.75f, 0.65f, 1f, 0.55f};
    private static final float[] SLOPE = {0.9f, -0.5f, 0.5f, 0.9f, 0.42f};
    private static final float[] PLATEAU = {0.8f, -0.3f, 0.1f, 0.6f, 0.33f};
    private static final float[] HILLS = {0.8f, -0.25f, 0.35f, 0.7f, 0.28f};
    private static final float[] WET = {1f, 0.75f, 0.1f, 1f, -0.1f};
    private static final float[] FLAT = {0.7f, 0.4f, 0.15f, 0.5f, 0.1f};

    private static boolean has(String s, String... k) {
        for (String x : k) if (s.contains(x)) return true;
        return false;
    }

    /** null = vanilla gürültüsü karar versin. */
    public static float[] of(String id) {
        String p = id.substring(id.indexOf(':') + 1).toLowerCase(Locale.ROOT);
        if (has(p, "ocean", "river", "beach", "shore", "lake", "lagoon", "reef", "mushroom")) return null;
        if (has(p, "peak", "mountain", "alps", "crag", "summit", "cliff", "volcano")) return MOUNTAIN;
        if (has(p, "slopes", "grove")) return SLOPE;
        if (has(p, "plateau", "badlands", "mesa")) return PLATEAU;
        if (has(p, "hill", "windswept", "highland", "meadow")) return HILLS;
        if (has(p, "swamp", "bog", "marsh", "wetland", "bayou", "fen", "muskeg", "floodplain", "mangrove")) return WET;
        if (has(p, "plains", "prairie", "field", "savanna", "steppe", "shrubland", "dryland", "desert", "tundra")) return FLAT;
        return null;
    }
}

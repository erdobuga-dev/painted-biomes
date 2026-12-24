package dev.paintedbiomes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Biyom adına göre arazi karakteri. Kurallar paintedbiomes/terrain.json dosyasından okunur
 * (yoksa varsayılanlar oraya yazılır). İlk eşleşen kural geçerlidir.
 *
 * we: ağırlık (0-1, 1 = vanilla gürültüsünü tamamen ez)
 * erosion: düşük = dağlık, yüksek = düz
 * ridges: sırt değeri (0.65 civarı = zirve)
 * wc: yükseklik ağırlığı (0-1)
 * height: hedef yükseklik değeri (-0.2 civarı = deniz seviyesi, 0.55 = yüksek dağ)
 */
public final class TerrainProfile {
    private TerrainProfile() {}

    private record Rule(String[] keys, boolean skip, float[] v) {}

    private static volatile List<Rule> rules = defaults();

    private static Rule r(String keys, float we, float e, float rd, float wc, float h) {
        return new Rule(keys.split(","), false, new float[]{we, e, rd, wc, h});
    }

    private static List<Rule> defaults() {
        List<Rule> l = new ArrayList<>();
        l.add(new Rule("ocean,river,beach,shore,lake,lagoon,reef,mushroom".split(","), true, null));
        l.add(r("peak,mountain,alps,crag,summit,cliff,volcano", 1f, -0.75f, 0.65f, 1f, 0.55f));
        l.add(r("slopes,grove", 0.9f, -0.5f, 0.5f, 0.9f, 0.42f));
        l.add(r("plateau,badlands,mesa", 0.8f, -0.3f, 0.1f, 0.6f, 0.33f));
        l.add(r("hill,windswept,highland,meadow", 0.8f, -0.25f, 0.35f, 0.7f, 0.28f));
        l.add(r("swamp,bog,marsh,wetland,bayou,fen,muskeg,floodplain,mangrove", 0.85f, 0.75f, 0.1f, 0.9f, -0.13f));
        l.add(r("plains,prairie,field,savanna,steppe,shrubland,dryland,desert,tundra", 0.7f, 0.4f, 0.15f, 0.5f, 0.1f));
        return l;
    }

    public static void load(Path file) {
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                JsonArray arr = new JsonArray();
                for (Rule rule : defaults()) {
                    JsonObject o = new JsonObject();
                    JsonArray m = new JsonArray();
                    for (String k : rule.keys()) m.add(k);
                    o.add("match", m);
                    if (rule.skip()) o.addProperty("skip", true);
                    else {
                        o.addProperty("we", rule.v()[0]); o.addProperty("erosion", rule.v()[1]);
                        o.addProperty("ridges", rule.v()[2]); o.addProperty("wc", rule.v()[3]);
                        o.addProperty("height", rule.v()[4]);
                    }
                    arr.add(o);
                }
                JsonObject root = new JsonObject();
                root.addProperty("_not", "Ilk eslesen kural gecerli. match: biyom adinda gecen kelimeler.");
                root.add("rules", arr);
                Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(root));
                rules = defaults();
                return;
            }
            JsonObject root;
            try (Reader rd = Files.newBufferedReader(file)) { root = JsonParser.parseReader(rd).getAsJsonObject(); }
            List<Rule> l = new ArrayList<>();
            for (JsonElement e : root.getAsJsonArray("rules")) {
                JsonObject o = e.getAsJsonObject();
                JsonArray m = o.getAsJsonArray("match");
                String[] keys = new String[m.size()];
                for (int i = 0; i < keys.length; i++) keys[i] = m.get(i).getAsString().toLowerCase(Locale.ROOT);
                if (o.has("skip") && o.get("skip").getAsBoolean()) { l.add(new Rule(keys, true, null)); continue; }
                l.add(new Rule(keys, false, new float[]{
                        o.get("we").getAsFloat(), o.get("erosion").getAsFloat(), o.get("ridges").getAsFloat(),
                        o.get("wc").getAsFloat(), o.get("height").getAsFloat()}));
            }
            rules = l;
        } catch (Exception ex) {
            LogUtils.getLogger().error("[PaintedBiomes] terrain.json okunamadi, varsayilanlar kullaniliyor: {}", ex.toString());
            rules = defaults();
        }
    }

    private static boolean has(String s, String[] keys) {
        for (String x : keys) if (!x.isEmpty() && s.contains(x)) return true;
        return false;
    }

    /** null = vanilla gürültüsü karar versin. */
    public static float[] of(String id) {
        String p = id.substring(id.indexOf(':') + 1).toLowerCase(Locale.ROOT);
        for (Rule rule : rules) if (has(p, rule.keys())) return rule.skip() ? null : rule.v();
        return null;
    }
}

package dev.paintedbiomes.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Vanilla biyomlar + yüklü modların jar'larında bulunan biyomlar. */
public final class BiomeCatalog {
    private BiomeCatalog() {}

    public static final class Entry {
        public final String id;
        public int color;
        public boolean land, auto;
        public float t, h;
        Entry(String id, int color, boolean land, float t, float h, boolean auto) {
            this.id = id; this.color = color; this.land = land; this.t = t; this.h = h; this.auto = auto;
        }
    }

    private static List<Entry> cache;

    private static final String VANILLA =
        "plains,8db360,l,.5,.35;sunflower_plains,b5db88,l,.55,.4;forest,056621,l,.5,.6;birch_forest,307444,l,.45,.55;dark_forest,40511a,l,.5,.75;flower_forest,2d8e49,l,.55,.5;"
      + "taiga,0b6659,l,.25,.6;old_growth_pine_taiga,596651,l,.28,.7;snowy_plains,ffffff,l,0,.3;snowy_taiga,31554a,l,.05,.55;ice_spikes,b4dcdc,l,0,.1;"
      + "desert,fa9418,l,1,0;savanna,bdb25f,l,.85,.3;savanna_plateau,a79d64,l,.9,.2;badlands,d94515,l,.95,.1;eroded_badlands,ff6d3d,l,1,.05;"
      + "jungle,537b09,l,.9,.9;bamboo_jungle,768e14,l,.9,.8;sparse_jungle,628b17,l,.85,.7;swamp,07f9b2,l,.6,.95;mangrove_swamp,67d57a,l,.8,.95;"
      + "meadow,83bb6d,l,.4,.45;cherry_grove,ff9fd0,l,.4,.55;windswept_hills,606060,l,.3,.45;windswept_forest,339287,l,.3,.55;windswept_savanna,e5da87,l,.85,.2;"
      + "stony_peaks,a0a0a0,l,.35,.3;jagged_peaks,dcdcdc,l,.05,.4;frozen_peaks,b8c8f0,l,0,.5;snowy_slopes,e6eef5,l,.05,.35;grove,d4e8e0,l,.15,.5;"
      + "mushroom_fields,ff00ff,l,-1,0;river,0000ff,s,-1,0;frozen_river,a0a0ff,s,-1,0;beach,fade55,l,-1,0;snowy_beach,faf0c0,l,-1,0;stony_shore,a2a284,l,-1,0;"
      + "ocean,000070,s,-1,0;deep_ocean,000030,s,-1,0;warm_ocean,0000ac,s,-1,0;lukewarm_ocean,000090,s,-1,0;deep_lukewarm_ocean,000040,s,-1,0;"
      + "cold_ocean,202070,s,-1,0;deep_cold_ocean,202038,s,-1,0;frozen_ocean,7070d6,s,-1,0;deep_frozen_ocean,404090,s,-1,0";

    private static final String[] SKIP = {"nether", "the_end", "end_", "crimson", "warped", "soul", "basalt", "void", "cave", "underground"};
    private static final String[] WATER = {"ocean", "sea", "river", "lake", "lagoon", "reef", "deep"};

    public static synchronized List<Entry> get() {
        if (cache != null) return cache;
        List<Entry> l = new ArrayList<>();
        for (String s : VANILLA.split(";")) {
            String[] p = s.split(",");
            l.add(new Entry("minecraft:" + p[0], Integer.parseInt(p[1], 16), p[2].equals("l"), Float.parseFloat(p[3]), Float.parseFloat(p[4]), Float.parseFloat(p[3]) >= 0));
        }
        Set<String> seen = new HashSet<>();
        for (IModInfo mi : ModList.get().getMods()) {
            try {
                Path data = mi.getOwningFile().getFile().findResource("data");
                if (!Files.isDirectory(data)) continue;
                List<Path> nss;
                try (var st = Files.list(data)) { nss = st.toList(); }
                for (Path ns : nss) {
                    String nsName = ns.getFileName().toString().replace("/", "");
                    if (nsName.equals("minecraft")) continue;
                    Path bd = ns.resolve("worldgen").resolve("biome");
                    if (!Files.isDirectory(bd)) continue;
                    List<Path> files;
                    try (var st = Files.walk(bd)) { files = st.filter(p -> p.toString().endsWith(".json")).toList(); }
                    for (Path p : files) {
                        String rel = bd.relativize(p).toString().replace('\\', '/');
                        rel = rel.substring(0, rel.length() - 5);
                        String id = nsName + ":" + rel;
                        if (!seen.add(id) || skip(rel)) continue;
                        l.add(fromJson(id, rel, p));
                    }
                }
            } catch (Throwable ignored) {}
        }
        return cache = l;
    }

    private static boolean skip(String path) {
        for (String s : SKIP) if (path.contains(s)) return true;
        return false;
    }

    private static Entry fromJson(String id, String path, Path p) {
        float temp = 0.8f, down = 0.4f;
        int color = Mth.hsvToRgb((Math.abs(id.hashCode()) % 360) / 360f, 0.5f, 0.8f);
        try (Reader r = Files.newBufferedReader(p)) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            if (o.has("temperature")) temp = o.get("temperature").getAsFloat();
            if (o.has("downfall")) down = o.get("downfall").getAsFloat();
            if (o.has("effects")) {
                JsonObject e = o.getAsJsonObject("effects");
                if (e.has("grass_color")) color = e.get("grass_color").getAsInt();
                else if (e.has("foliage_color")) color = e.get("foliage_color").getAsInt();
            }
        } catch (Throwable ignored) {}
        boolean water = false;
        for (String w : WATER) if (path.contains(w)) water = true;
        float t = Mth.clamp(0.5f + (temp - 0.8f) * 0.45f, 0f, 1f);
        return new Entry(id, color & 0xFFFFFF, !water, water ? -1 : t, Mth.clamp(down, 0f, 1f), !water);
    }
}

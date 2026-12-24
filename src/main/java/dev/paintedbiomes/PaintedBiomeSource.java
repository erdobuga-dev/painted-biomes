package dev.paintedbiomes;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.google.common.collect.ImmutableSet;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Yüzey biyomlarını boyanmış haritadan alır; yer altı biyomlarını (lush caves,
 * dripstone caves, deep dark) vanilla kaynaktan alır.
 */
public class PaintedBiomeSource extends BiomeSource {
    public static final Codec<PaintedBiomeSource> CODEC = RecordCodecBuilder.create(i -> i.group(
            Biome.CODEC.fieldOf("fallback").forGetter(s -> s.fallback),
            BiomeSource.CODEC.fieldOf("underground").forGetter(s -> s.underground)
    ).apply(i, PaintedBiomeSource::new));

    private final Holder<Biome> fallback;
    private final BiomeSource underground;
    private volatile List<Holder<Biome>> lut;
    private volatile PaintedMap lutFor;
    private volatile Set<Holder<Biome>> possible;
    private volatile PaintedMap possibleFor;

    public PaintedBiomeSource(Holder<Biome> fallback, BiomeSource underground) {
        this.fallback = fallback;
        this.underground = underground;
    }

    @Override
    protected Codec<? extends BiomeSource> codec() { return CODEC; }

    private Holder<Biome> resolve(String id) {
        Registry<Biome> reg = PaintedMap.biomes();
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (reg == null || rl == null) return fallback;
        return reg.getHolder(ResourceKey.create(Registries.BIOME, rl)).<Holder<Biome>>map(h -> h).orElse(fallback);
    }

    private synchronized List<Holder<Biome>> lut(PaintedMap m) {
        if (lut == null || lutFor != m) {
            List<Holder<Biome>> built = new ArrayList<>();
            for (String id : m.ids) built.add(resolve(id));
            lut = built;
            lutFor = m;
        }
        return lut;
    }

    /**
     * Minecraft, listede olmayan biyomları süslemeden (ağaç, bitki, cevher) atlar. Liste dünya yüklenirken
     * harita okunmadan hesaplanıp saklanabildiği için burada harita değişince yeniden hesaplıyoruz.
     */
    @Override
    public Set<Holder<Biome>> possibleBiomes() {
        PaintedMap m = PaintedMap.active();
        if (m == null) return super.possibleBiomes();
        Set<Holder<Biome>> p = possible;
        if (p == null || possibleFor != m) {
            synchronized (this) {
                if (possible == null || possibleFor != m) {
                    possible = collectPossibleBiomes().distinct().collect(ImmutableSet.toImmutableSet());
                    possibleFor = m;
                }
                p = possible;
            }
        }
        return p;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        List<Holder<Biome>> mapped = new ArrayList<>();
        PaintedMap m = PaintedMap.active();
        if (m != null) for (String id : m.ids) mapped.add(resolve(id));
        return Stream.of(mapped.stream(), Stream.of(fallback), underground.possibleBiomes().stream())
                .flatMap(s -> s).distinct();
    }

    private Holder<Biome> surface(int bx, int bz) {
        PaintedMap m = PaintedMap.active();
        if (m == null) return fallback;
        int id = m.biomeAt(bx, bz);
        if (id < 0) return fallback;
        List<Holder<Biome>> l = lut(m);
        return id < l.size() ? l.get(id) : fallback;
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        Holder<Biome> ug = underground.getNoiseBiome(qx, qy, qz, sampler);
        if (ug.is(Biomes.LUSH_CAVES) || ug.is(Biomes.DRIPSTONE_CAVES) || ug.is(Biomes.DEEP_DARK)) return ug;
        return surface(qx * 4 + 2, qz * 4 + 2);
    }
}

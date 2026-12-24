package dev.paintedbiomes;

import com.mojang.serialization.Codec;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.DeferredRegister;

import java.nio.file.Files;
import java.nio.file.Path;

@Mod(PaintedBiomes.ID)
public class PaintedBiomes {
    public static final String ID = "paintedbiomes";

    private static final DeferredRegister<Codec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, ID);
    private static final DeferredRegister<Codec<? extends DensityFunction>> DF_TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ID);

    public PaintedBiomes() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BIOME_SOURCES.register("painted", () -> PaintedBiomeSource.CODEC);
        DF_TYPES.register("painted_field", () -> PaintedField.CODEC.codec());
        BIOME_SOURCES.register(bus);
        DF_TYPES.register(bus);
        MinecraftForge.EVENT_BUS.addListener(this::onAboutToStart);
        MinecraftForge.EVENT_BUS.addListener(this::onStopped);
    }

    private void onAboutToStart(ServerAboutToStartEvent e) {
        MinecraftServer server = e.getServer();
        PaintedMap.setBiomes(server.registryAccess().registryOrThrow(Registries.BIOME));
        try {
            LevelStem stem = server.registryAccess().registryOrThrow(Registries.LEVEL_STEM).get(LevelStem.OVERWORLD);
            if (stem == null || !(stem.generator().getBiomeSource() instanceof PaintedBiomeSource)) return;
            Path worldFile = server.getWorldPath(LevelResource.ROOT).resolve("paintedbiomes").resolve("map.json");
            if (!Files.exists(worldFile)) {
                Path global = FMLPaths.GAMEDIR.get().resolve("paintedbiomes").resolve("map.json");
                if (Files.exists(global)) {
                    Files.createDirectories(worldFile.getParent());
                    Files.copy(global, worldFile);
                }
            }
            TerrainProfile.load(FMLPaths.GAMEDIR.get().resolve("paintedbiomes").resolve("terrain.json"));
            if (Files.exists(worldFile)) PaintedMap.activate(worldFile);
            else LogUtils.getLogger().error("[PaintedBiomes] Harita yok! Önce Painted Biomes boyayıcısında kaydet.");
        } catch (Exception ex) {
            LogUtils.getLogger().error("[PaintedBiomes] Başlatma hatası", ex);
        }
    }

    private void onStopped(ServerStoppedEvent e) {
        PaintedMap.clear();
    }
}

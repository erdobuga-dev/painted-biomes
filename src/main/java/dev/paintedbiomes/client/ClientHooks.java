package dev.paintedbiomes.client;

import dev.paintedbiomes.PaintedBiomes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PaintedBiomes.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientHooks {
    private ClientHooks() {}

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post e) {
        if (e.getScreen() instanceof TitleScreen || e.getScreen() instanceof CreateWorldScreen) {
            var screen = e.getScreen();
            e.addListener(Button.builder(Component.literal("\u270E Harita Boyayıcı"),
                    b -> Minecraft.getInstance().setScreen(new PainterScreen(screen)))
                    .bounds(6, 6, 120, 20).build());
        }
    }
}

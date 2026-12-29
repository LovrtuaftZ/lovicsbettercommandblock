package com.zhuhongming.bettercommandblock.preset;

import com.mojang.blaze3d.platform.InputConstants;
import com.zhuhongming.bettercommandblock.BetterCommandBlockMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.InterModProcessEvent;

@Mod.EventBusSubscriber(modid = BetterCommandBlockMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CommandPresetMenuKeyMappings {
    private static final KeyMapping OPEN = new KeyMapping("key.bettercommandblock.open_preset_menu",
            InputConstants.Type.KEYSYM, InputConstants.KEY_BACKSLASH, "key.categories.bettercommandblock");
    private static volatile Runnable studio;

    private CommandPresetMenuKeyMappings() {}

    static Runnable studio() {
        return studio;
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(OPEN);
    }

    @SubscribeEvent
    public static void receiveEditor(InterModProcessEvent event) {
        event.getIMCStream("viccolor:studio"::equals)
                .filter(message -> "viccolor".equals(message.senderModId()))
                .map(message -> message.messageSupplier().get())
                .filter(Runnable.class::isInstance).map(Runnable.class::cast)
                .findFirst().ifPresent(action -> studio = action);
    }

    @Mod.EventBusSubscriber(modid = BetterCommandBlockMod.MOD_ID, value = Dist.CLIENT)
    public static final class Input {
        private Input() {}

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft client = Minecraft.getInstance();
            while (OPEN.consumeClick()) {
                if (client.player != null && client.screen == null) {
                    client.setScreen(new CommandPresetMenuScreen());
                }
            }
        }
    }
}

package com.zhuhongming.bettercommandblock.network;

import com.zhuhongming.bettercommandblock.preset.CommandPreset;
import com.zhuhongming.bettercommandblock.preset.CommandPresetManager;
import com.zhuhongming.bettercommandblock.preset.CommandPresetStacks;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class CommandPresetNetworking {

    private CommandPresetNetworking() {}

    static void handleGivePreset(ServerPlayer player, GiveCommandPresetPacket packet) {
        if (player == null || !player.canUseGameMasterBlocks()) {
            return;
        }
        Optional<CommandPreset> preset = CommandPresetManager.getInstance().findByName(packet.presetName());
        if (preset.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("lovicsbettercommandblock.preset.give.not_found", packet.presetName()), false);
            return;
        }
        ItemStack stack = CommandPresetStacks.createPresetStack(preset.get());
        if (!player.getInventory().add(stack.copy())) {
            player.drop(stack, false);
        }
    }

    public record GiveCommandPresetPacket(String presetName) {

        public static void encode(GiveCommandPresetPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.presetName(), 128);
        }

        public static GiveCommandPresetPacket decode(FriendlyByteBuf buf) {
            return new GiveCommandPresetPacket(buf.readUtf(128));
        }
    }
}

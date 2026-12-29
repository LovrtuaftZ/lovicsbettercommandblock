package com.zhuhongming.bettercommandblock.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

public final class CommandPresetClientNetworking {

    private CommandPresetClientNetworking() {}

    public static void sendGivePreset(String presetName) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null) return;
        if (!client.player.canUseGameMasterBlocks()) {
            client.player.displayClientMessage(Component.translatable("advMode.notAllowed"), false);
            return;
        }
        if (presetName.length() > 128) {
            client.player.displayClientMessage(Component.translatable("lovicsbettercommandblock.preset.too_long"), false);
            return;
        }
        if (!client.hasSingleplayerServer() && !ClientPlayNetworking.canSend(CommandPresetNetworking.GIVE_PRESET_CHANNEL)) {
            client.player.displayClientMessage(Component.translatable("lovicsbettercommandblock.preset.unsupported"), false);
            return;
        }
        FriendlyByteBuf buf = PacketByteBufs.create();
        CommandPresetNetworking.GiveCommandPresetPacket.encode(
                new CommandPresetNetworking.GiveCommandPresetPacket(presetName), buf);
        ClientPlayNetworking.send(CommandPresetNetworking.GIVE_PRESET_CHANNEL, buf);
    }
}

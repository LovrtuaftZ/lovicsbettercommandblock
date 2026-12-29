package com.zhuhongming.bettercommandblock.network;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class CommandPresetClientNetworking {

    private CommandPresetClientNetworking() {}

    public static void sendGivePreset(String presetName) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null || presetName == null || presetName.isBlank()) {
            return;
        }
        if (!client.player.canUseGameMasterBlocks()) {
            client.player.displayClientMessage(Component.translatable("advMode.notAllowed"), false);
            return;
        }
        if (presetName.length() > 128) {
            client.player.displayClientMessage(Component.translatable("bettercommandblock.preset.too_long"), false);
            return;
        }
        if (!client.hasSingleplayerServer() && !BetterCommandBlockNetwork.PRESETS.isRemotePresent(client.getConnection().getConnection())) {
            client.player.displayClientMessage(Component.translatable("bettercommandblock.preset.unsupported"), false);
            return;
        }
        BetterCommandBlockNetwork.PRESETS.sendToServer(new CommandPresetNetworking.GiveCommandPresetPacket(presetName));
    }
}

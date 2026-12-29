package com.zhuhongming.bettercommandblock.network;

import com.zhuhongming.bettercommandblock.BetterCommandBlockMod;
import com.zhuhongming.bettercommandblock.network.CommandPresetNetworking.GiveCommandPresetPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class BetterCommandBlockNetwork {

    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(BetterCommandBlockMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    // Keep main:0 wire-compatible with 1.0.x. Old servers do not implement presets.
    static final SimpleChannel PRESETS = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(BetterCommandBlockMod.MOD_ID, "presets"),
            () -> PROTOCOL_VERSION,
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION),
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION));

    private BetterCommandBlockNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(SetCommandBlockCustomNamePacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SetCommandBlockCustomNamePacket::encode)
                .decoder(SetCommandBlockCustomNamePacket::decode)
                .consumerMainThread((packet, ctx) ->
                        SetCommandBlockCustomNamePacket.handleOnServer(packet, ctx.get().getSender()))
                .add();
        PRESETS.messageBuilder(GiveCommandPresetPacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GiveCommandPresetPacket::encode)
                .decoder(GiveCommandPresetPacket::decode)
                .consumerMainThread((packet, ctx) ->
                        CommandPresetNetworking.handleGivePreset(ctx.get().getSender(), packet))
                .add();
    }
}

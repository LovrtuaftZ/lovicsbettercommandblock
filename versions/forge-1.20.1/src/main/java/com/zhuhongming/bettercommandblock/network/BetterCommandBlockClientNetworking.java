package com.zhuhongming.bettercommandblock.network;

import com.zhuhongming.bettercommandblock.api.CommandBlockEntityNameAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import org.jetbrains.annotations.Nullable;

public final class BetterCommandBlockClientNetworking {

    private BetterCommandBlockClientNetworking() {}

    public static void sendCustomName(BlockPos pos, String name) {
        String payloadName = name == null ? "" : name;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !client.player.canUseGameMasterBlocks() || client.getConnection() == null
                || payloadName.length() > 128) {
            return;
        }
        applyCustomNameLocally(pos, payloadName);
        BetterCommandBlockNetwork.CHANNEL.sendToServer(new SetCommandBlockCustomNamePacket(pos, payloadName));
    }

    private static void applyCustomNameLocally(BlockPos pos, String name) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        BlockEntity blockEntity = minecraft.level.getBlockEntity(pos);
        if (!(blockEntity instanceof CommandBlockEntity)) {
            return;
        }

        CommandBlockEntityNameAccessor nameAccessor = (CommandBlockEntityNameAccessor) blockEntity;
        nameAccessor.bettercommandblock$setStoredCustomName(toCustomName(name));
    }

    @Nullable
    private static Component toCustomName(String name) {
        String trimmed = name.trim();
        return trimmed.isEmpty() ? null : Component.literal(trimmed);
    }
}

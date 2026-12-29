package com.zhuhongming.bettercommandblock.util;

import com.zhuhongming.bettercommandblock.api.CommandBlockEntityNameAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import org.jetbrains.annotations.Nullable;

public final class CommandBlockPlacementHelper {

    private CommandBlockPlacementHelper() {}

    public static void applyItemStackToPlacedBlock(
            Level level, BlockPos pos, @Nullable Player player, ItemStack stack) {
        if (player == null || !player.canUseGameMasterBlocks() || !CommandBlockItemData.isBlockItem(stack)) {
            return;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof CommandBlockEntity commandBlockEntity)) {
            return;
        }

        CompoundTag itemData = CommandBlockItemData.getStoredDataTag(stack);
        if (itemData != null) {
            CompoundTag merged = commandBlockEntity.saveWithoutMetadata();
            CompoundTag before = merged.copy();
            merged.merge(itemData);
            if (!merged.equals(before)) {
                commandBlockEntity.load(merged);
            }
        }

        Component displayName = CommandBlockItemData.getDisplayName(stack);
        if (displayName != null) {
            ((CommandBlockEntityNameAccessor) commandBlockEntity).bettercommandblock$setStoredCustomName(displayName);
        }

        commandBlockEntity.setChanged();
    }
}

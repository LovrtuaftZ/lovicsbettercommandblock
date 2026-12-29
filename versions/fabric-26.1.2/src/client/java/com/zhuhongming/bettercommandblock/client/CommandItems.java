package com.zhuhongming.bettercommandblock.client;

import com.zhuhongming.bettercommandblock.preset.CommandPreset;
import com.zhuhongming.bettercommandblock.preset.CommandPresets;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class CommandItems {
    private CommandItems() {}

    public static boolean canEdit(Minecraft mc) {
        return mc.player != null && mc.player.canUseGameMasterBlocks() && mc.player.isCreative()
                && mc.gameMode != null && mc.getConnection() != null;
    }

    public static boolean editable(ItemStack item) {
        return item.is(Items.COMMAND_BLOCK) || item.is(Items.CHAIN_COMMAND_BLOCK)
                || item.is(Items.REPEATING_COMMAND_BLOCK) || item.is(Items.COMMAND_BLOCK_MINECART);
    }

    public static Item variant(String type) {
        return switch (type) {
            case "repeat" -> Items.REPEATING_COMMAND_BLOCK;
            case "chain" -> Items.CHAIN_COMMAND_BLOCK;
            default -> Items.COMMAND_BLOCK;
        };
    }

    public static CompoundTag data(ItemStack stack) {
        TypedEntityData<?> data = stack.is(Items.COMMAND_BLOCK_MINECART)
                ? stack.get(DataComponents.ENTITY_DATA) : stack.get(DataComponents.BLOCK_ENTITY_DATA);
        return data == null ? new CompoundTag() : data.copyTagWithoutId();
    }

    public static ItemStack apply(ItemStack current, CommandPreset preset, boolean tracking) {
        boolean cart = current.is(Items.COMMAND_BLOCK_MINECART);
        ItemStack stack = cart ? current.copy() : current.transmuteCopy(variant(preset.getBlockType()));
        CompoundTag tag = data(stack);
        String command = preset.getCommand();
        if (!tag.getStringOr("Command", "").equals(command) || !tracking) tag.remove("LastOutput");
        tag.putString("Command", command);
        tag.putBoolean("TrackOutput", tracking);
        if (cart) {
            stack.set(DataComponents.ENTITY_DATA, TypedEntityData.of(EntityType.COMMAND_BLOCK_MINECART, tag));
        } else {
            tag.putBoolean("auto", preset.isAlwaysActive());
            stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(BlockEntityType.COMMAND_BLOCK, tag));
            stack.set(DataComponents.BLOCK_STATE, stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                    .with(CommandBlock.CONDITIONAL, preset.isConditional()));
        }
        if (preset.getName().isBlank()) stack.remove(DataComponents.CUSTOM_NAME);
        else stack.set(DataComponents.CUSTOM_NAME, Component.literal(preset.getName()));
        return stack;
    }

    /** Uses the vanilla creative-slot protocol. No command execution packet or operator grant. */
    public static Component give(Minecraft mc, CommandPreset preset) {
        if (!canEdit(mc)) return StudioUi.tr("permission");
        if (!CommandPresets.validCommand(preset.getCommand())) return StudioUi.tr("invalid_command");
        var inventory = mc.player.getInventory();
        int index = inventory.getFreeSlot();
        if (index < 0 || index > 35 || !inventory.getItem(index).isEmpty()) return StudioUi.tr("full");
        ItemStack stack = apply(new ItemStack(variant(preset.getBlockType())), preset, true);
        mc.gameMode.handleCreativeModeItemAdd(stack, index < 9 ? index + 36 : index);
        inventory.setItem(index, stack.copy());
        return null;
    }
}

package com.zhuhongming.bettercommandblock.client;

import com.zhuhongming.bettercommandblock.util.CommandBlockItemData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** The exact stack and slot for which an in-hand editor was opened. */
public final class CommandBlockItemInventorySync {
    private static final int HOTBAR_SLOT_START = 36;
    private static final int OFFHAND_SLOT = 45;

    public interface Editor {
        CommandBlockItemInventorySync bettercommandblock$target();
    }

    private final LocalPlayer owner;
    private final int slot;
    private final ItemStack original;

    public CommandBlockItemInventorySync(Minecraft minecraft, InteractionHand hand) {
        this.owner = minecraft.player;
        this.slot = hand == InteractionHand.OFF_HAND
                ? OFFHAND_SLOT : HOTBAR_SLOT_START + this.owner.getInventory().selected;
        this.original = this.owner.inventoryMenu.getSlot(this.slot).getItem().copy();
    }

    public ItemStack snapshot() {
        return this.original.copy();
    }

    public boolean canApply(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || player != this.owner || !player.canUseGameMasterBlocks()
                || !CommandBlockItemData.isCommandBlockItem(this.original)) return false;
        if (this.slot != OFFHAND_SLOT && this.slot != HOTBAR_SLOT_START + player.getInventory().selected) return false;
        return ItemStack.matches(player.inventoryMenu.getSlot(this.slot).getItem(), this.original);
    }

    public void applyEditedStack(Minecraft minecraft, ItemStack updated) {
        // onDone handles user feedback. Recheck at the packet boundary as well.
        if (!this.canApply(minecraft)) return;
        this.owner.connection.send(new ServerboundSetCreativeModeSlotPacket(this.slot, updated));
        this.owner.inventoryMenu.getSlot(this.slot).set(updated.copy());
    }
}

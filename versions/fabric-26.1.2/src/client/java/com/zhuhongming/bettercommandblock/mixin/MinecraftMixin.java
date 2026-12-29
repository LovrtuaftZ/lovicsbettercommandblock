package com.zhuhongming.bettercommandblock.mixin;

import com.zhuhongming.bettercommandblock.client.CommandEditorScreen;
import com.zhuhongming.bettercommandblock.client.CommandItems;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    private void lovicbcb$editHeldItem(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.hasControlDown() || !CommandItems.canEdit(mc)) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = mc.player.getItemInHand(hand);
            if (!CommandItems.editable(stack)) continue;
            int slot = hand == InteractionHand.MAIN_HAND ? mc.player.getInventory().getSelectedSlot() + 36 : 45;
            mc.setScreen(CommandEditorScreen.held(stack.copy(), slot));
            ci.cancel();
            return;
        }
    }
}

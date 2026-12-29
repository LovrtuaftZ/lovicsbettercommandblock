package com.zhuhongming.bettercommandblock.mixin;

import com.zhuhongming.bettercommandblock.client.CommandEditorScreen;
import com.zhuhongming.bettercommandblock.client.CommandItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.vehicle.minecart.MinecartCommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "openCommandBlock", at = @At("HEAD"), cancellable = true)
    private void lovicbcb$openBlock(CommandBlockEntity block, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (CommandItems.canEdit(mc)) {
            mc.setScreen(CommandEditorScreen.block(block));
            ci.cancel();
        }
    }

    @Inject(method = "openMinecartCommandBlock", at = @At("HEAD"), cancellable = true)
    private void lovicbcb$openCart(MinecartCommandBlock cart, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (CommandItems.canEdit(mc)) {
            mc.setScreen(CommandEditorScreen.minecart(cart));
            ci.cancel();
        }
    }
}

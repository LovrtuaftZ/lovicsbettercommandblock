package com.zhuhongming.bettercommandblock.mixin;

import com.zhuhongming.bettercommandblock.client.CommandEditorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "handleBlockEntityData", at = @At("TAIL"))
    private void lovicbcb$initialData(ClientboundBlockEntityDataPacket packet, CallbackInfo ci) {
        if (packet.getType() == BlockEntityType.COMMAND_BLOCK
                && Minecraft.getInstance().screen instanceof CommandEditorScreen editor) {
            editor.onBlockData(packet.getPos());
        }
    }
}

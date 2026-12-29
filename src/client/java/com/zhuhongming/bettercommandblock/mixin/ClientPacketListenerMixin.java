package com.zhuhongming.bettercommandblock.mixin;

import com.zhuhongming.bettercommandblock.util.CommandBlockNameSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    // Vanilla loads the whole tag and invokes updateGui on ANY open command block editor.
    // Consume only name deltas before either operation. Authorized editor packets stay vanilla.
    @Inject(method = "handleBlockEntityData", at = @At("HEAD"), cancellable = true)
    private void bettercommandblock$applyCommandBlockName(
            ClientboundBlockEntityDataPacket packet, CallbackInfo ci) {
        CompoundTag tag = packet.getTag();
        if (packet.getType() != BlockEntityType.COMMAND_BLOCK || !CommandBlockNameSync.isNameOnly(tag)) {
            return;
        }

        ClientPacketListener listener = (ClientPacketListener) (Object) this;
        PacketUtils.ensureRunningOnSameThread(packet, listener, this.minecraft);
        ci.cancel();
        if (this.minecraft.getConnection() == listener && this.minecraft.level != null
                && this.minecraft.level.getBlockEntity(packet.getPos()) instanceof CommandBlockEntity commandBlock) {
            CommandBlockNameSync.apply(commandBlock, tag);
        }
    }
}

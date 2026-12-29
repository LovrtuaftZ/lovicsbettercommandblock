package com.zhuhongming.bettercommandblock.mixin;

import com.zhuhongming.bettercommandblock.api.CommandBlockEntityNameAccessor;
import com.zhuhongming.bettercommandblock.util.CommandBlockCustomNamePersistence;
import com.zhuhongming.bettercommandblock.util.CommandBlockItemData;
import com.zhuhongming.bettercommandblock.util.CommandBlockNameSync;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.jetbrains.annotations.Nullable;

@Mixin(CommandBlockEntity.class)
public abstract class CommandBlockEntityMixin extends BlockEntity implements CommandBlockEntityNameAccessor {

    @Unique
    @Nullable
    private Component bettercommandblock$customName;

    @Unique
    private boolean bettercommandblock$namePending;

    protected CommandBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void bettercommandblock$saveCustomName(CompoundTag tag, CallbackInfo ci) {
        CommandBlockCustomNamePersistence.writeToTag(tag, this.bettercommandblock$customName);
    }

    // Chunk data is applied by LevelChunk, outside ClientPacketListener.handleBlockEntityData.
    @Inject(method = "load", at = @At("HEAD"), cancellable = true)
    private void bettercommandblock$readChunkName(CompoundTag tag, CallbackInfo ci) {
        if (this.getLevel() != null && this.getLevel().isClientSide() && CommandBlockNameSync.isNameOnly(tag)) {
            CommandBlockNameSync.apply((CommandBlockEntity) (Object) this, tag);
            ci.cancel();
        }
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void bettercommandblock$loadCustomName(CompoundTag tag, CallbackInfo ci) {
        CommandBlockCustomNamePersistence.readIntoEntity((CommandBlockEntity) (Object) this, tag);
    }

    @Override
    @Nullable
    public Component bettercommandblock$getStoredCustomName() {
        return this.bettercommandblock$customName;
    }

    @Override
    public void bettercommandblock$setStoredCustomName(@Nullable Component name) {
        Component normalized = CommandBlockItemData.normalizeCustomDisplayName(name);
        if (Objects.equals(this.bettercommandblock$customName, normalized)) {
            return;
        }
        this.bettercommandblock$customName = normalized;
        if (this.getLevel() instanceof ServerLevel serverLevel) {
            this.setChanged();
            // ChunkHolder sends the block state before its entity update, including on placement.
            this.bettercommandblock$namePending = true;
            serverLevel.getChunkSource().blockChanged(this.getBlockPos());
        }
    }

    @Override
    @Nullable
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        if (!this.bettercommandblock$namePending) {
            return super.getUpdatePacket();
        }
        this.bettercommandblock$namePending = false;
        return ClientboundBlockEntityDataPacket.create(this,
                ignored -> CommandBlockNameSync.updateTag(this.bettercommandblock$customName));
    }
}

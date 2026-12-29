package com.zhuhongming.bettercommandblock;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.minecart.MinecartCommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;

public final class BetterCommandBlockMod implements ModInitializer {
    public static final String MOD_ID = "lovicsbettercommandblock";

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(Rename.ID, Rename.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(NameRequest.ID, NameRequest.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(NameResponse.ID, NameResponse.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(NameRequest.ID, (request, context) ->
                context.server().execute(() -> request.reply(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(Rename.ID, (request, context) ->
                context.server().execute(() -> request.apply(context.player())));
    }

    private static CommandBlockEntity nearbyBlock(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        if (!player.isAlive() || !player.canUseGameMasterBlocks() || !player.isCreative()
                || !player.isWithinBlockInteractionRange(pos, 1.0) || !level.isLoaded(pos)
                || !player.mayInteract(level, pos)) return null;
        return level.getBlockEntity(pos) instanceof CommandBlockEntity block ? block : null;
    }

    /** Chunk sync omits command block data. Only return a bounded, plain name to the viewer. */
    public record NameRequest(BlockPos position) implements CustomPacketPayload {
        public static final Type<NameRequest> ID = new Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "read_name"));
        public static final StreamCodec<FriendlyByteBuf, NameRequest> CODEC = StreamCodec.ofMember(
                (request, buf) -> buf.writeBlockPos(request.position), buf -> new NameRequest(buf.readBlockPos()));

        @Override public Type<NameRequest> type() { return ID; }

        private void reply(ServerPlayer player) {
            CommandBlockEntity block = nearbyBlock(player, position);
            if (block == null || !ServerPlayNetworking.canSend(player, NameResponse.ID)) return;
            Component name = block.getCommandBlock().getCustomName();
            ServerPlayNetworking.send(player, new NameResponse(position, name == null ? "" : name.getString(100)));
        }
    }

    public record NameResponse(BlockPos position, String name) implements CustomPacketPayload {
        public static final Type<NameResponse> ID = new Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "display_name"));
        public static final StreamCodec<FriendlyByteBuf, NameResponse> CODEC = StreamCodec.ofMember(
                (message, buf) -> {
                    buf.writeBlockPos(message.position);
                    buf.writeUtf(message.name, 100);
                }, buf -> new NameResponse(buf.readBlockPos(), buf.readUtf(100)));

        @Override public Type<NameResponse> type() { return ID; }
    }

    /** Command text and mode always use vanilla packets. This channel can only change the name. */
    public record Rename(BlockPos position, int cartId, String name) implements CustomPacketPayload {
        public static final Type<Rename> ID = new Type<>(Identifier.fromNamespaceAndPath(MOD_ID, "rename"));
        public static final StreamCodec<FriendlyByteBuf, Rename> CODEC = StreamCodec.ofMember(
                (request, buf) -> {
                    buf.writeBlockPos(request.position);
                    buf.writeVarInt(request.cartId);
                    buf.writeUtf(request.name, 100);
                }, buf -> new Rename(buf.readBlockPos(), buf.readVarInt(), buf.readUtf(100)));

        @Override public Type<Rename> type() { return ID; }

        private void apply(ServerPlayer player) {
            if (!player.isAlive() || !player.canUseGameMasterBlocks() || !player.isCreative()
                    || name.codePoints().anyMatch(Character::isISOControl)) return;
            ServerLevel level = player.level();
            Component value = name.isBlank() ? null : Component.literal(name);
            if (cartId >= 0) {
                if (level.getEntity(cartId) instanceof MinecartCommandBlock cart && cart.isAlive()
                        && player.isWithinEntityInteractionRange(cart, 1.0) && player.mayInteract(level, cart.blockPosition())) {
                    cart.setCustomName(value);
                    cart.getCommandBlock().setCustomName(value);
                    cart.getCommandBlock().onUpdated(level);
                }
            } else {
                CommandBlockEntity block = nearbyBlock(player, position);
                if (block == null) return;
                block.getCommandBlock().setCustomName(value);
                block.setChanged();
                block.getCommandBlock().onUpdated(level);
            }
        }
    }
}

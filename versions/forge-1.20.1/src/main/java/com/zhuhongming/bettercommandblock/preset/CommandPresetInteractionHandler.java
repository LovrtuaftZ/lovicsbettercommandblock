package com.zhuhongming.bettercommandblock.preset;

import com.zhuhongming.bettercommandblock.BetterCommandBlockMod;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BetterCommandBlockMod.MOD_ID)
public final class CommandPresetInteractionHandler {

    private CommandPresetInteractionHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        CompoundTag tag = event.getItemStack().getTag();
        if (event.getUseItem() == Event.Result.DENY || tag == null
                || !(tag.getBoolean(CommandPresetStacks.PRESET_MARKER_TAG) || tag.getBoolean("BCBCommandPresetItem"))) {
            return;
        }
        // Never allow the backing icon item to place its ordinary block in addition to the preset.
        // Forge resets both use flags to DENY when an event is canceled.
        InteractionResult result = usePreset(event);
        event.setCanceled(true);
        event.setCancellationResult(result);
    }

    private static InteractionResult usePreset(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!player.canUseGameMasterBlocks()) {
            return InteractionResult.FAIL;
        }
        Level level = event.getLevel();
        if (event.getUseBlock() == Event.Result.ALLOW
                || (event.getUseBlock() != Event.Result.DENY && !player.isSecondaryUseActive())) {
            BlockState clicked = level.getBlockState(event.getPos());
            InteractionResult result = clicked.use(level, player, event.getHand(), event.getHitVec());
            if (result != InteractionResult.PASS) {
                return result;
            }
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        // Resolve by name on the server. Never copy a command supplied by a client.
        CommandPreset preset = CommandPresetStacks.getPreset(event.getItemStack()).orElse(null);
        if (preset == null) {
            player.displayClientMessage(Component.translatable("bettercommandblock.preset.missing"), false);
            return InteractionResult.FAIL;
        }

        Item block = switch (preset.getBlockType()) {
            case "chain" -> Items.CHAIN_COMMAND_BLOCK;
            case "repeat" -> Items.REPEATING_COMMAND_BLOCK;
            case "pulse" -> Items.COMMAND_BLOCK;
            default -> null;
        };
        if (block == null) {
            return InteractionResult.FAIL;
        }
        ItemStack placementStack = new ItemStack(block);
        CompoundTag serverData = CommandPresetStacks.createPresetStack(preset).getOrCreateTag();
        placementStack.addTagElement("BlockEntityTag", serverData.getCompound("BlockEntityTag"));
        CompoundTag state = serverData.getCompound("BlockStateTag");
        state.putString("facing", player.getDirection().getOpposite().getName());
        placementStack.addTagElement("BlockStateTag", state);

        UseOnContext context = new UseOnContext(level, player, event.getHand(), placementStack, event.getHitVec());
        BlockPos target = new BlockPlaceContext(context).getClickedPos();
        if (!level.isInWorldBounds(target) || !level.getWorldBorder().isWithinBounds(target)
                || !level.mayInteract(player, target)
                || !player.mayUseItemAt(target, context.getClickedFace(), placementStack)) {
            return InteractionResult.FAIL;
        }
        // Running the native placement path preserves Forge's cancellable block-place event,
        // protection plugins, collision checks, snapshot rollback and block-entity initialization.
        return placementStack.useOn(context);
    }
}

package com.zhuhongming.bettercommandblock;

import com.mojang.blaze3d.platform.InputConstants;
import com.zhuhongming.bettercommandblock.client.CommandItems;
import com.zhuhongming.bettercommandblock.client.CommandNames;
import com.zhuhongming.bettercommandblock.client.StudioUi;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.CommandBlock;
import com.zhuhongming.bettercommandblock.preset.CommandPresetMenuScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class BetterCommandBlockClient implements ClientModInitializer {
    private static final String ID = BetterCommandBlockMod.MOD_ID;
    private static final KeyMapping OPEN_PRESET_MENU = new KeyMapping(
            "key." + ID + ".open_preset_menu", InputConstants.Type.KEYSYM,
            InputConstants.KEY_BACKSLASH, KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, ID)));
    private static Runnable studio;
    private boolean altCHeld;

    public static Runnable studio() { return studio; }

    @Override
    public void onInitializeClient() {
        studio = FabricLoader.getInstance().getEntrypointContainers("lovicsbettercommandblock:studio", Runnable.class)
                .stream().filter(entry -> "viccolor".equals(entry.getProvider().getMetadata().getId()))
                .findFirst().map(entry -> entry.getEntrypoint()).orElse(null);
        KeyMappingHelper.registerKeyMapping(OPEN_PRESET_MENU);
        CommandNames.register();
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (!CommandItems.editable(stack)) return;
            Minecraft mc = Minecraft.getInstance();
            if (CommandItems.canEdit(mc)) {
                lines.add(Component.empty().append(StudioUi.tr("held_hint")).withStyle(ChatFormatting.DARK_AQUA));
            }
            if (!stack.has(DataComponents.BLOCK_ENTITY_DATA) && !stack.has(DataComponents.ENTITY_DATA)) return;
            if (!mc.hasControlDown()) {
                lines.add(Component.empty().append(StudioUi.tr("details_hint")).withStyle(ChatFormatting.GRAY));
                return;
            }
            var tag = CommandItems.data(stack);
            String command = tag.getStringOr("Command", "");
            if (!command.isBlank()) {
                lines.add(Component.literal(StudioUi.fit(Minecraft.getInstance().font, command, 220)).withStyle(ChatFormatting.AQUA));
            }
            if (!stack.is(Items.COMMAND_BLOCK_MINECART) && !tag.isEmpty()) {
                boolean conditional = Boolean.TRUE.equals(stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                        .get(CommandBlock.CONDITIONAL));
                boolean automatic = tag.getBooleanOr("auto", stack.is(Items.CHAIN_COMMAND_BLOCK));
                String mode = stack.is(Items.CHAIN_COMMAND_BLOCK) ? "chain" : stack.is(Items.REPEATING_COMMAND_BLOCK) ? "repeat" : "pulse";
                lines.add(Component.empty().append(StudioUi.tr(mode)).append(" · ")
                        .append(StudioUi.tr(conditional ? "conditional" : "unconditional")).append(" · ")
                        .append(StudioUi.tr(automatic ? "always" : "redstone")).append(" · ")
                        .append(StudioUi.tr(tag.getBooleanOr("TrackOutput", true) ? "tracking" : "silent")).withStyle(ChatFormatting.GRAY));
            }
        });
    }

    private void tick(Minecraft mc) {
        while (OPEN_PRESET_MENU.consumeClick()) {
            if (mc.player != null && mc.screen == null) mc.setScreen(new CommandPresetMenuScreen());
        }
        var window = mc.getWindow();
        boolean down = mc.player != null && mc.screen == null && mc.isWindowActive()
                && (InputConstants.isKeyDown(window, InputConstants.KEY_LALT)
                || InputConstants.isKeyDown(window, InputConstants.KEY_RALT))
                && InputConstants.isKeyDown(window, InputConstants.KEY_C);
        if (down && !altCHeld && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            String coordinates = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            mc.keyboardHandler.setClipboard(coordinates);
            mc.player.sendSystemMessage(Component.translatable("lovicsbettercommandblock.copy_block_coords.success", coordinates));
        }
        altCHeld = down;
    }
}

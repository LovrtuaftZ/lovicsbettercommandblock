package com.zhuhongming.bettercommandblock.client;

import com.zhuhongming.bettercommandblock.BetterCommandBlockMod;
import com.zhuhongming.bettercommandblock.BetterCommandBlockMod.NameRequest;
import com.zhuhongming.bettercommandblock.BetterCommandBlockMod.NameResponse;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A single projected label for the command block in the crosshair. */
public final class CommandNames {
    private CommandBlockEntity target;
    private String name = "";
    private int cooldown;
    private boolean requested;

    private CommandNames() {}

    public static void register() {
        var overlay = new CommandNames();
        ClientTickEvents.END_CLIENT_TICK.register(overlay::update);
        ClientPlayNetworking.registerGlobalReceiver(NameResponse.ID, (response, context) -> {
            if (overlay.target != null && overlay.target.getLevel() == context.client().level
                    && overlay.target.getBlockPos().equals(response.position())) {
                overlay.name = response.name();
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(BetterCommandBlockMod.MOD_ID, "name"),
                (graphics, delta) -> overlay.draw(graphics));
    }

    private static CommandBlockEntity viewedBlock(Minecraft mc) {
        if (mc.level != null && mc.screen == null && !mc.options.hideGui && CommandItems.canEdit(mc)
                && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && mc.level.getBlockEntity(hit.getBlockPos()) instanceof CommandBlockEntity block) return block;
        return null;
    }

    private void update(Minecraft mc) {
        if (cooldown > 0) cooldown--;
        CommandBlockEntity block = viewedBlock(mc);
        if (target != block) {
            target = block;
            requested = false;
            name = target == null || target.getCommandBlock().getCustomName() == null
                    ? "" : target.getCommandBlock().getCustomName().getString(100);
        }
        if (block != null && !requested && cooldown == 0 && ClientPlayNetworking.canSend(NameRequest.ID)) {
            requested = true;
            cooldown = 5;
            ClientPlayNetworking.send(new NameRequest(block.getBlockPos()));
        }
    }

    private void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null || name.isBlank() || mc.options.hideGui || mc.screen != null || target.getLevel() != mc.level) return;
        Vec3 screen = mc.gameRenderer.projectPointToScreen(Vec3.atCenterOf(target.getBlockPos()).add(0, 0.7, 0));
        if (!Double.isFinite(screen.x) || !Double.isFinite(screen.y) || Math.abs(screen.x) >= 1 || Math.abs(screen.y) >= 1) return;
        String text = StudioUi.fit(mc.font, name, Math.min(240, g.guiWidth() - 16));
        int width = mc.font.width(text);
        int x = (int)((screen.x + 1.0) * 0.5 * g.guiWidth()) - width / 2;
        int y = (int)((1.0 - screen.y) * 0.5 * g.guiHeight()) - 4;
        g.fill(x - 4, y - 3, x + width + 4, y + 11, 0xdf0b121f);
        g.text(mc.font, text, x, y, StudioUi.AQUA, false);
    }
}

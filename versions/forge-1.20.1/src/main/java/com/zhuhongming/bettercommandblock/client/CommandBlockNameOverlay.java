package com.zhuhongming.bettercommandblock.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zhuhongming.bettercommandblock.BetterCommandBlockMod;
import com.zhuhongming.bettercommandblock.api.CommandBlockEntityNameAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = BetterCommandBlockMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CommandBlockNameOverlay {

    // Only flush this label. Shared level buffers may still contain geometry from other mods.
    private static final MultiBufferSource.BufferSource LABELS = MultiBufferSource.immediate(new BufferBuilder(4096));

    private CommandBlockNameOverlay() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }

        HitResult hitResult = minecraft.hitResult;
        if (!(hitResult instanceof BlockHitResult blockHitResult) || hitResult.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = blockHitResult.getBlockPos();
        BlockEntity blockEntity = minecraft.level.getBlockEntity(pos);
        if (!(blockEntity instanceof CommandBlockEntity commandBlockEntity)) {
            return;
        }

        Component name = ((CommandBlockEntityNameAccessor) commandBlockEntity).bettercommandblock$getStoredCustomName();
        if (name == null) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        Vec3 labelPos = Vec3.atCenterOf(pos).add(0.0D, 0.75D, 0.0D);
        if (cameraPos.distanceToSqr(labelPos) > 64.0D * 64.0D) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        int light = LevelRenderer.getLightColor(minecraft.level, pos.above());

        poseStack.pushPose();
        poseStack.translate(labelPos.x - cameraPos.x, labelPos.y - cameraPos.y, labelPos.z - cameraPos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-camera.getYRot()));
        poseStack.mulPose(Axis.XP.rotationDegrees(camera.getXRot()));
        float scale = 0.025F;
        poseStack.scale(-scale, -scale, scale);

        Font font = minecraft.font;
        float opacity = minecraft.options.getBackgroundOpacity(0.25F);
        int backgroundColor = (int) (opacity * 255.0F) << 24;
        float textX = -font.width(name) / 2.0F;
        Matrix4f matrix = poseStack.last().pose();
        font.drawInBatch(
                name,
                textX,
                0.0F,
                -1,
                false,
                matrix,
                LABELS,
                Font.DisplayMode.SEE_THROUGH,
                backgroundColor,
                light);
        poseStack.popPose();
        LABELS.endBatch();
    }
}

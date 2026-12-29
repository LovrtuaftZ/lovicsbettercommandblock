package com.zhuhongming.bettercommandblock.mixin;

import com.zhuhongming.bettercommandblock.api.AbstractCommandBlockEditScreenAccess;
import com.zhuhongming.bettercommandblock.api.CommandBlockEditScreenModeAccess;
import com.zhuhongming.bettercommandblock.client.CommandBlockScreenLayouts;
import com.zhuhongming.bettercommandblock.network.BetterCommandBlockClientNetworking;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.spongepowered.asm.mixin.Unique;

@Mixin(CommandBlockEditScreen.class)
public abstract class CommandBlockEditScreenMixin implements CommandBlockEditScreenModeAccess, CommandBlockScreenLayouts.ModeSource {

    @Shadow
    private CommandBlockEntity.Mode mode;

    @Shadow
    private boolean conditional;

    @Shadow
    private boolean autoexec;

    @Shadow
    private void enableControls(boolean enabled) { throw new AssertionError(); }

    @Unique
    private boolean betterCommandBlock$receivedBlockData;

    @Unique
    @Override
    public CommandBlockEntity.Mode bettercommandblock$getEditedMode() { return this.mode; }

    @Unique
    @Override
    public boolean bettercommandblock$isEditedConditional() { return this.conditional; }

    @Unique
    @Override
    public boolean bettercommandblock$isEditedAutomatic() { return this.autoexec; }

    @Shadow
    private CycleButton<CommandBlockEntity.Mode> modeButton;

    @Shadow
    private CycleButton<Boolean> conditionalButton;

    @Shadow
    private CycleButton<Boolean> autoexecButton;

    @Inject(method = "populateAndSendPacket", at = @At("TAIL"))
    private void betterCommandBlock$sendCustomName(BaseCommandBlock commandBlock, CallbackInfo ci) {
        String customName = ((AbstractCommandBlockEditScreenAccess) this).bettercommandblock$getCustomNameValue();
        CommandBlockEntity commandBlockEntity =
                ((CommandBlockEditScreenAccessor) this).bettercommandblock$getCommandBlockEntity();
        BetterCommandBlockClientNetworking.sendCustomName(commandBlockEntity.getBlockPos(), customName);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void betterCommandBlock$relayoutButtons(CallbackInfo ci) {
        AbstractCommandBlockEditScreenAccess editor = (AbstractCommandBlockEditScreenAccess) this;
        if (editor.bettercommandblock$shouldRestoreItemModeFields()) {
            this.bettercommandblock$applyImportedModeFields(editor.bettercommandblock$getSavedMode(),
                    editor.bettercommandblock$getSavedConditional(), editor.bettercommandblock$getSavedAutomatic());
        }
        editor.bettercommandblock$applyExportReturnRestore();
        this.enableControls(this.betterCommandBlock$receivedBlockData);
        CommandBlockScreenLayouts.relayoutModeButtons(
                (ScreenAccessor) this, this.modeButton, this.conditionalButton, this.autoexecButton);
    }

    @Inject(method = "updateGui", at = @At("TAIL"))
    private void betterCommandBlock$syncCustomFieldsAfterUpdateGui(CallbackInfo ci) {
        this.betterCommandBlock$receivedBlockData = true;
        ((AbstractCommandBlockEditScreenAccess) this).bettercommandblock$refreshEditorFieldsFromSource();
    }

    @Inject(method = "resize", at = @At("TAIL"))
    private void betterCommandBlock$restoreControlsAfterResize(CallbackInfo ci) {
        this.enableControls(this.betterCommandBlock$receivedBlockData);
    }

    @Override
    @Unique
    public void bettercommandblock$applyImportedModeFields(
            CommandBlockEntity.Mode mode, boolean conditional, boolean autoexec) {
        this.mode = mode;
        this.conditional = conditional;
        this.autoexec = autoexec;
        if (this.modeButton != null) {
            this.modeButton.setValue(mode);
        }
        if (this.conditionalButton != null) {
            this.conditionalButton.setValue(conditional);
        }
        if (this.autoexecButton != null) {
            this.autoexecButton.setValue(autoexec);
        }
    }
}

package com.zhuhongming.bettercommandblock.mixin;

import com.zhuhongming.bettercommandblock.client.command.CommandArgumentSpan;
import com.zhuhongming.bettercommandblock.client.command.CommandSyntaxHintResolver;
import com.zhuhongming.bettercommandblock.client.widget.BetterCommandMultiLineEditBox;
import com.zhuhongming.bettercommandblock.client.widget.BetterCommandSingleLineEditBox;
import com.zhuhongming.bettercommandblock.client.widget.BetterReadonlyWrapPane;
import com.zhuhongming.bettercommandblock.client.widget.BetterSuggestionPane;
import com.zhuhongming.bettercommandblock.client.CommandBlockItemEditScreen;
import com.zhuhongming.bettercommandblock.client.CommandBlockItemInventorySync;
import com.zhuhongming.bettercommandblock.client.CommandBlockScreenLayouts;
import com.zhuhongming.bettercommandblock.client.CommandBlockScreenLayouts.Kind;
import com.zhuhongming.bettercommandblock.client.CommandBlockScreenLayouts.Layout;
import com.zhuhongming.bettercommandblock.client.CommandBlockScreenLayouts.ModeSource;
import net.minecraft.client.gui.Font;
import static com.zhuhongming.bettercommandblock.client.CommandBlockScreenLayouts.*;
import com.zhuhongming.bettercommandblock.api.CommandBlockItemEditScreenAccess;
import com.zhuhongming.bettercommandblock.api.AbstractCommandBlockEditScreenAccess;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import com.mojang.brigadier.suggestion.Suggestion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractCommandBlockEditScreen;
import net.minecraft.network.chat.Component;
import com.zhuhongming.bettercommandblock.api.CommandBlockEntityNameAccessor;
import com.zhuhongming.bettercommandblock.api.CommandBlockEditScreenModeAccess;
import com.zhuhongming.bettercommandblock.preset.CommandPreset;
import com.zhuhongming.bettercommandblock.preset.CommandPresetExportContext;
import com.zhuhongming.bettercommandblock.client.input.MouseInputCleanup;
import com.zhuhongming.bettercommandblock.preset.CommandPresetExportScreen;
import com.zhuhongming.bettercommandblock.preset.CommandPresetMenuScreen;
import com.zhuhongming.bettercommandblock.util.CommandBlockItemData;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Mixin(AbstractCommandBlockEditScreen.class)
public abstract class AbstractCommandBlockEditScreenMixin extends Screen implements AbstractCommandBlockEditScreenAccess {

    protected AbstractCommandBlockEditScreenMixin(Component title) {
        super(title);
    }

    @Unique
    private static final Component EXIT_FOCUS_HINT = Component.translatable("bettercommandblock.studio.exit_focus");
    @Unique
    private static final Component SUGGESTION_LABEL = Component.translatable("bettercommandblock.studio.suggestions");
    @Unique
    private static final Component DETAIL_LABEL = Component.translatable("bettercommandblock.studio.details");
    @Unique
    private static final Pattern SYNTAX_ELEMENT_PATTERN = Pattern.compile("<[^<>]+>");

    @Unique
    private boolean betterCommandBlock$changedItem;

    @Shadow
    protected abstract void onDone();

    @Shadow
    protected EditBox commandEdit;

    @Shadow
    CommandSuggestions commandSuggestions;

    @Shadow
    protected EditBox previousEdit;

    @Shadow
    protected net.minecraft.client.gui.components.Button doneButton;

    @Shadow
    protected net.minecraft.client.gui.components.Button cancelButton;

    @Shadow
    protected net.minecraft.client.gui.components.CycleButton<Boolean> outputButton;

    @Shadow
    protected abstract void updatePreviousOutput(boolean trackOutput);

    @Shadow
    public abstract BaseCommandBlock getCommandBlock();

    @Unique
    private boolean betterCommandBlock$exportReturnRestorePending;
    @Unique
    private String betterCommandBlock$savedCommandForExportReturn = "";
    @Unique
    private String betterCommandBlock$savedNameForExportReturn = "";
    @Unique
    private CommandBlockEntity.Mode betterCommandBlock$savedMode = CommandBlockEntity.Mode.REDSTONE;
    @Unique
    private boolean betterCommandBlock$savedConditional;
    @Unique
    private boolean betterCommandBlock$savedAutomatic;
    @Unique
    private boolean betterCommandBlock$savedModeFieldsValid;

    @Unique
    private CommandPreset betterCommandBlock$pendingImportPreset;

    @Unique
    private BetterCommandMultiLineEditBox betterCommandBlock$multilineEdit;

    @Unique
    private BetterCommandSingleLineEditBox betterCommandBlock$nameEdit;

    @Unique
    private int betterCommandBlock$commandLabelY;

    @Unique
    private boolean betterCommandBlock$supportsCustomName;

    @Unique
    private boolean betterCommandBlock$syncing;
    @Unique
    private boolean betterCommandBlock$wasInputFocused;
    @Unique
    private int betterCommandBlock$lastSyncedCursor = -1;
    @Unique
    private String betterCommandBlock$lastSyncedCommand = "";
    @Unique
    private CommandSyntaxHintResolver.State betterCommandBlock$cachedSyntaxHints = CommandSyntaxHintResolver.State.empty();
    @Unique
    private String betterCommandBlock$cachedSyntaxHintCommand = "";
    @Unique
    private int betterCommandBlock$cachedSyntaxHintCursor = -1;
    @Unique
    private String betterCommandBlock$cachedRootSelection = "";
    @Unique
    private List<String> betterCommandBlock$lastDetailLines = List.of();
    @Unique
    private int betterCommandBlock$lastDetailHighlight = -2;

    @Unique
    private Layout betterCommandBlock$layout;
    @Unique
    private boolean betterCommandBlock$savedOutput;
    @Unique
    private int betterCommandBlock$savedCursor;
    @Unique
    private int betterCommandBlock$savedNameCursor;
    @Unique
    private boolean betterCommandBlock$savedNameFocus;
    @Unique
    private boolean betterCommandBlock$savedCommandFocus;
    @Unique
    private int betterCommandBlock$hintBandY;
    @Unique
    private BetterSuggestionPane betterCommandBlock$suggestionPane;
    @Unique
    private CommandSuggestions.SuggestionsList betterCommandBlock$visibleSuggestions;
    @Unique
    private BetterReadonlyWrapPane betterCommandBlock$suggestionDetailPane;
    @Unique
    private int betterCommandBlock$exitButtonX;
    @Unique
    private int betterCommandBlock$exitButtonY;
    @Unique
    private int betterCommandBlock$exitButtonW;
    @Unique
    private int betterCommandBlock$exitButtonH;
    @Unique
    private Button betterCommandBlock$commandTabButton;
    @Unique
    private Button betterCommandBlock$exportTabButton;
    @Unique
    private Button betterCommandBlock$importTabButton;

    @Unique
    @Override
    public CommandPresetExportContext bettercommandblock$buildExportContext() {
        String command = this.betterCommandBlock$getEditedCommandValue();
        String name = this.bettercommandblock$getCustomNameValue();
        if ((Object) this instanceof ModeSource block) {
            return new CommandPresetExportContext(
                    name, command, betterCommandBlock$modeToBlockType(block.bettercommandblock$getEditedMode()),
                    block.bettercommandblock$isEditedConditional(), block.bettercommandblock$isEditedAutomatic());
        }
        if ((Object) this instanceof CommandBlockItemEditScreenAccess itemScreen) {
            return new CommandPresetExportContext(
                    name,
                    command,
                    betterCommandBlock$modeToBlockType(itemScreen.bettercommandblock$getEditedMode()),
                    itemScreen.bettercommandblock$isEditedConditional(),
                    itemScreen.bettercommandblock$isEditedAutomatic());
        }
        return new CommandPresetExportContext(name, command, "pulse", false, false);
    }

    @Unique
    private static String betterCommandBlock$modeToBlockType(CommandBlockEntity.Mode mode) {
        if (mode == CommandBlockEntity.Mode.SEQUENCE) {
            return "chain";
        }
        if (mode == CommandBlockEntity.Mode.AUTO) {
            return "repeat";
        }
        return "pulse";
    }

    @Unique
    @Override
    public String bettercommandblock$getCustomNameValue() {
        if (this.betterCommandBlock$nameEdit == null) {
            return "";
        }
        return this.betterCommandBlock$nameEdit.getValue();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void betterCommandBlock$injectInit(CallbackInfo ci) {
        ScreenAccessor screenAccessor = (ScreenAccessor) this;
        int screenWidth = screenAccessor.bettercommandblock$getWidth();
        int screenHeight = screenAccessor.bettercommandblock$getHeight();
        this.betterCommandBlock$supportsCustomName = (Object) this instanceof CommandBlockEditScreen
                || (Object) this instanceof CommandBlockItemEditScreenAccess;
        Layout layout = CommandBlockScreenLayouts.measure(screenWidth, screenHeight,
                (Object) this instanceof CommandBlockEditScreen || (Object) this instanceof CommandBlockItemEditScreen);
        this.betterCommandBlock$layout = layout;
        int boxX = layout.left();
        int boxWidth = layout.inner();
        int boxHeight = layout.editorHeight();
        int boxY = layout.editorY();
        this.betterCommandBlock$commandLabelY = boxY - 12;
        this.betterCommandBlock$wasInputFocused = false;
        this.betterCommandBlock$cachedSyntaxHintCursor = -1;
        this.betterCommandBlock$lastDetailLines = List.of();
        this.betterCommandBlock$lastDetailHighlight = -2;

        if (this.betterCommandBlock$supportsCustomName) {
            this.betterCommandBlock$nameEdit = new BetterCommandSingleLineEditBox(
                    screenAccessor.bettercommandblock$getMinecraft(),
                    screenAccessor.bettercommandblock$getFont(),
                    layout.nameX(),
                    layout.y() + 4,
                    layout.right() - layout.nameX() - 2 * layout.actionWidth() - 2 * GAP,
                    Component.translatable("lovicsbettercommandblock.command_block.name.placeholder"),
                    Component.translatable("lovicsbettercommandblock.command_block.name.placeholder"));
            screenAccessor.bettercommandblock$getRenderables().add(this.betterCommandBlock$nameEdit);
            screenAccessor.bettercommandblock$getChildren().add(this.betterCommandBlock$nameEdit);
            screenAccessor.bettercommandblock$getNarratables().add(this.betterCommandBlock$nameEdit);

            Component storedName = this.betterCommandBlock$resolveStoredCustomName();
            if (storedName != null) {
                this.betterCommandBlock$nameEdit.setValue(storedName.getString());
            }
        }

        this.betterCommandBlock$multilineEdit = new BetterCommandMultiLineEditBox(
                screenAccessor.bettercommandblock$getMinecraft(),
                screenAccessor.bettercommandblock$getFont(),
                boxX,
                boxY,
                boxWidth,
                boxHeight,
                Component.empty(),
                Component.translatable("advMode.command"));
        screenAccessor.bettercommandblock$getRenderables().add(this.betterCommandBlock$multilineEdit);
        screenAccessor.bettercommandblock$getChildren().add(this.betterCommandBlock$multilineEdit);
        screenAccessor.bettercommandblock$getNarratables().add(this.betterCommandBlock$multilineEdit);
        // Retain invalid drafts for correction. The edit buffer extends past both
        // the packet limit and the NBT byte limit, never truncating to a valid command.
        this.betterCommandBlock$multilineEdit.setCharacterLimit(65_536);
        this.commandEdit.setMaxLength(65_536);
        this.betterCommandBlock$multilineEdit.setValue(this.commandEdit.getValue());
        this.betterCommandBlock$multilineEdit.resetUndoBaseline();
        this.betterCommandBlock$multilineEdit.setValueListener(this::betterCommandBlock$onMultilineEdited);
        int paneY = layout.paneY();
        int paneHeight = layout.paneHeight();
        int leftPaneWidth = (boxWidth - 6) / 2;
        this.betterCommandBlock$suggestionPane = new BetterSuggestionPane(
                screenAccessor.bettercommandblock$getFont(),
                boxX,
                paneY,
                leftPaneWidth,
                paneHeight);
        this.betterCommandBlock$suggestionPane.visible = false;
        this.betterCommandBlock$visibleSuggestions = null;
        this.betterCommandBlock$suggestionPane.setClickSuggestionListener(this::betterCommandBlock$applySuggestionByMouseClick);
        screenAccessor.bettercommandblock$getRenderables().add(this.betterCommandBlock$suggestionPane);
        screenAccessor.bettercommandblock$getChildren().add(this.betterCommandBlock$suggestionPane);
        screenAccessor.bettercommandblock$getNarratables().add(this.betterCommandBlock$suggestionPane);
        this.betterCommandBlock$suggestionDetailPane = new BetterReadonlyWrapPane(
                screenAccessor.bettercommandblock$getFont(),
                boxX + leftPaneWidth + 6,
                paneY,
                boxWidth - leftPaneWidth - 6,
                paneHeight);
        this.betterCommandBlock$suggestionDetailPane.visible = false;
        screenAccessor.bettercommandblock$getRenderables().add(this.betterCommandBlock$suggestionDetailPane);
        screenAccessor.bettercommandblock$getChildren().add(this.betterCommandBlock$suggestionDetailPane);
        screenAccessor.bettercommandblock$getNarratables().add(this.betterCommandBlock$suggestionDetailPane);

        this.commandEdit.setVisible(false);
        this.commandEdit.setFocused(false);
        this.commandEdit.setEditable(true);
        this.commandEdit.setX(boxX);
        this.betterCommandBlock$hintBandY = boxY + boxHeight + 6;
        this.commandEdit.setY(this.betterCommandBlock$hintBandY);
        this.commandEdit.setWidth(boxWidth);
        ((Screen) (Object) this).setFocused(this.betterCommandBlock$multilineEdit);

        this.commandSuggestions = new CommandSuggestions(
                screenAccessor.bettercommandblock$getMinecraft(),
                (Screen) (Object) this,
                this.commandEdit,
                screenAccessor.bettercommandblock$getFont(),
                true,
                true,
                0,
                6,
                false,
                Integer.MIN_VALUE);
        this.commandSuggestions.setAllowSuggestions(true);
        this.commandSuggestions.updateCommandInfo();

        int outputY = layout.paneY() + 5;
        place(this.previousEdit, boxX + 5, outputY, boxWidth - 42);
        place(this.outputButton, layout.right() - 28, outputY - 5, 28);
        place(this.doneButton, layout.right() - layout.actionWidth(), layout.y() + 3, layout.actionWidth());
        place(this.cancelButton, this.doneButton.getX() - GAP - layout.actionWidth(), layout.y() + 3, layout.actionWidth());
        this.previousEdit.setBordered(false);
        this.previousEdit.setTextColorUneditable(MUTED);
        this.betterCommandBlock$initTabButtons(screenAccessor);
        this.betterCommandBlock$syncLowerAreaVisibility(true);
        this.bettercommandblock$refreshEditorFieldsFromSource();
    }

    @Override
    @Unique
    public void bettercommandblock$refreshEditorFieldsFromSource() {
        if (this.betterCommandBlock$multilineEdit == null) {
            return;
        }

        String commandEditValue = this.commandEdit.getValue();
        String blockCommand = this.getCommandBlock().getCommand();
        if (blockCommand == null) {
            blockCommand = "";
        }

        if (commandEditValue.isEmpty() && !blockCommand.isEmpty()) {
            this.betterCommandBlock$syncing = true;
            try {
                this.commandEdit.setValue(blockCommand);
                commandEditValue = blockCommand;
            } finally {
                this.betterCommandBlock$syncing = false;
            }
        }

        String multilineValue = this.betterCommandBlock$multilineEdit.getValue();
        if (multilineValue.isEmpty() && !commandEditValue.isEmpty()) {
            this.betterCommandBlock$syncing = true;
            try {
                this.betterCommandBlock$multilineEdit.setValueFromSync(commandEditValue);
            } finally {
                this.betterCommandBlock$syncing = false;
            }
        }

        this.betterCommandBlock$hydrateNameFieldIfEmpty();
    }

    @Unique
    private void betterCommandBlock$hydrateNameFieldIfEmpty() {
        if (this.betterCommandBlock$nameEdit == null || !this.betterCommandBlock$supportsCustomName) {
            return;
        }
        if (!this.betterCommandBlock$nameEdit.getValue().isEmpty()) {
            return;
        }

        Component storedName = this.betterCommandBlock$resolveStoredCustomName();
        if (storedName != null) {
            this.betterCommandBlock$nameEdit.setValue(storedName.getString());
        }
    }

    @Unique
    @Nullable
    private Component betterCommandBlock$resolveStoredCustomName() {
        if ((Object) this instanceof CommandBlockItemEditScreenAccess itemScreen) {
            return CommandBlockItemData.getDisplayName(itemScreen.bettercommandblock$getEditedItemStack());
        }
        if ((Object) this instanceof CommandBlockEditScreen) {
            CommandBlockEntity commandBlockEntity =
                    ((CommandBlockEditScreenAccessor) this).bettercommandblock$getCommandBlockEntity();
            return ((CommandBlockEntityNameAccessor) commandBlockEntity).bettercommandblock$getStoredCustomName();
        }
        return null;
    }

    @Unique
    private String betterCommandBlock$getEditedCommandValue() {
        if (this.betterCommandBlock$multilineEdit != null) {
            return this.betterCommandBlock$multilineEdit.getValue();
        }
        return this.commandEdit.getValue();
    }

    @Unique
    private void betterCommandBlock$saveEditorState() {
        if (this.betterCommandBlock$multilineEdit == null || this.betterCommandBlock$exportReturnRestorePending) {
            return;
        }
        this.betterCommandBlock$savedCursor = this.betterCommandBlock$multilineEdit.getCursorPosition();
        this.betterCommandBlock$savedNameCursor = this.betterCommandBlock$nameEdit == null ? 0 :
                this.betterCommandBlock$nameEdit.getCursorPosition();
        this.betterCommandBlock$savedOutput = this.outputButton.getValue();
        this.betterCommandBlock$savedNameFocus = this.betterCommandBlock$nameEdit != null && this.betterCommandBlock$nameEdit.isFocused();
        this.betterCommandBlock$savedCommandFocus = this.betterCommandBlock$shouldShowHints();
        String command = this.betterCommandBlock$getEditedCommandValue();
        if (command == null) {
            command = "";
        }
        this.betterCommandBlock$savedCommandForExportReturn = command;
        this.betterCommandBlock$savedNameForExportReturn = this.bettercommandblock$getCustomNameValue();
        this.betterCommandBlock$exportReturnRestorePending = true;
        if ((Object) this instanceof ModeSource block) {
            this.betterCommandBlock$savedMode = block.bettercommandblock$getEditedMode();
            this.betterCommandBlock$savedConditional = block.bettercommandblock$isEditedConditional();
            this.betterCommandBlock$savedAutomatic = block.bettercommandblock$isEditedAutomatic();
            this.betterCommandBlock$savedModeFieldsValid = true;
        } else if ((Object) this instanceof CommandBlockItemEditScreen itemScreen) {
            this.betterCommandBlock$savedMode = itemScreen.bettercommandblock$getEditedMode();
            this.betterCommandBlock$savedConditional = itemScreen.bettercommandblock$isEditedConditional();
            this.betterCommandBlock$savedAutomatic = itemScreen.bettercommandblock$isEditedAutomatic();
            this.betterCommandBlock$savedModeFieldsValid = true;
        } else {
            this.betterCommandBlock$savedModeFieldsValid = false;
        }
    }

    @Override
    @Unique
    public void bettercommandblock$applyExportReturnRestore() {
        // Subclasses initialise their mode buttons after super.init(). Restore only
        // once those buttons exist, then apply a selected preset over the draft.
        if (this.betterCommandBlock$exportReturnRestorePending) {
            String command = this.betterCommandBlock$savedCommandForExportReturn;
            if (CommandPreset.validCommand(command)) this.commandEdit.setValue(command);
            this.betterCommandBlock$multilineEdit.setValueFromSync(command);
            this.betterCommandBlock$multilineEdit.setCursorPosition(this.betterCommandBlock$savedCursor);
            this.betterCommandBlock$multilineEdit.resetUndoBaseline();
            if (this.betterCommandBlock$nameEdit != null) {
                this.betterCommandBlock$nameEdit.setValueFromSync(this.betterCommandBlock$savedNameForExportReturn);
                this.betterCommandBlock$nameEdit.setCursorPosition(this.betterCommandBlock$savedNameCursor);
            }
            this.outputButton.setValue(this.betterCommandBlock$savedOutput);
            this.getCommandBlock().setTrackOutput(this.betterCommandBlock$savedOutput);
            this.updatePreviousOutput(this.betterCommandBlock$savedOutput);
            if (this.betterCommandBlock$savedNameFocus) {
                this.betterCommandBlock$focusNameEdit();
            } else if (!this.betterCommandBlock$savedCommandFocus) {
                this.betterCommandBlock$clearInputFocusAndHints();
            }
            this.betterCommandBlock$exportReturnRestorePending = false;
        }
        this.betterCommandBlock$applyPendingPresetImport();
    }

    @Override
    @Unique
    public boolean bettercommandblock$shouldRestoreItemModeFields() {
        return this.betterCommandBlock$exportReturnRestorePending && this.betterCommandBlock$savedModeFieldsValid;
    }

    @Override
    @Unique
    public CommandBlockEntity.Mode bettercommandblock$getSavedMode() {
        return this.betterCommandBlock$savedMode;
    }

    @Override
    @Unique
    public boolean bettercommandblock$getSavedConditional() {
        return this.betterCommandBlock$savedConditional;
    }

    @Override
    @Unique
    public boolean bettercommandblock$getSavedAutomatic() {
        return this.betterCommandBlock$savedAutomatic;
    }

    @Override
    @Unique
    public void bettercommandblock$schedulePresetImport(CommandPreset preset) {
        this.betterCommandBlock$pendingImportPreset = preset;
    }

    @Unique
    private void betterCommandBlock$applyPendingPresetImport() {
        CommandPreset preset = this.betterCommandBlock$pendingImportPreset;
        if (preset == null) {
            return;
        }
        this.betterCommandBlock$pendingImportPreset = null;
        this.betterCommandBlock$applyImportedPreset(preset);
        this.betterCommandBlock$focusInputAndKeepHints();
    }

    @Unique
    private void betterCommandBlock$applyImportedPreset(CommandPreset preset) {
        String command = preset.getCommand();
        if (CommandPreset.validCommand(command)) this.commandEdit.setValue(command);
        if (this.betterCommandBlock$multilineEdit != null) {
            this.betterCommandBlock$multilineEdit.setValue(command);
            this.betterCommandBlock$multilineEdit.resetUndoBaseline();
        }
        if (this.betterCommandBlock$nameEdit != null) {
            this.betterCommandBlock$nameEdit.setValue(preset.displayName().getString());
        }

        CommandBlockEntity.Mode mode = this.betterCommandBlock$blockTypeToMode(preset.getBlockType());
        boolean conditional = preset.isConditional();
        boolean autoexec = preset.isAlwaysActive();
        if ((Object) this instanceof CommandBlockEditScreenModeAccess modeAccess) {
            modeAccess.bettercommandblock$applyImportedModeFields(mode, conditional, autoexec);
        } else if ((Object) this instanceof CommandBlockItemEditScreen itemScreen) {
            itemScreen.bettercommandblock$restoreEditorMode(mode, conditional, autoexec);
        }
    }

    @Unique
    private static CommandBlockEntity.Mode betterCommandBlock$blockTypeToMode(String blockType) {
        if ("chain".equals(blockType)) {
            return CommandBlockEntity.Mode.SEQUENCE;
        }
        if ("repeat".equals(blockType)) {
            return CommandBlockEntity.Mode.AUTO;
        }
        return CommandBlockEntity.Mode.REDSTONE;
    }

    @Unique
    private void betterCommandBlock$initTabButtons(ScreenAccessor screenAccessor) {
        Layout layout = this.betterCommandBlock$layout;
        this.betterCommandBlock$commandTabButton = Button.builder(
                        Component.translatable("lovicsbettercommandblock.tab.command_edit"),
                        button -> this.betterCommandBlock$focusInputAndKeepHints())
                .bounds(layout.columnX(0), layout.tabY(), layout.columnWidth(0), 20)
                .build();
        this.betterCommandBlock$importTabButton = Button.builder(
                        Component.translatable("lovicsbettercommandblock.tab.import_template"),
                        button -> this.betterCommandBlock$openImportScreen())
                .bounds(layout.columnX(1), layout.tabY(), layout.columnWidth(1), 20)
                .build();
        this.betterCommandBlock$exportTabButton = Button.builder(
                        Component.translatable("lovicsbettercommandblock.tab.export_template"),
                        button -> this.betterCommandBlock$openExportScreen())
                .bounds(layout.columnX(2), layout.tabY(), layout.columnWidth(2), 20)
                .build();
        screenAccessor.bettercommandblock$getRenderables().add(this.betterCommandBlock$commandTabButton);
        screenAccessor.bettercommandblock$getChildren().add(this.betterCommandBlock$commandTabButton);
        screenAccessor.bettercommandblock$getNarratables().add(this.betterCommandBlock$commandTabButton);
        screenAccessor.bettercommandblock$getRenderables().add(this.betterCommandBlock$importTabButton);
        screenAccessor.bettercommandblock$getChildren().add(this.betterCommandBlock$importTabButton);
        screenAccessor.bettercommandblock$getNarratables().add(this.betterCommandBlock$importTabButton);
        screenAccessor.bettercommandblock$getRenderables().add(this.betterCommandBlock$exportTabButton);
        screenAccessor.bettercommandblock$getChildren().add(this.betterCommandBlock$exportTabButton);
        screenAccessor.bettercommandblock$getNarratables().add(this.betterCommandBlock$exportTabButton);
    }

    @Unique
    private void betterCommandBlock$openImportScreen() {
        this.betterCommandBlock$saveEditorState();
        Screen screen = (Screen) (Object) this;
        ScreenAccessor screenAccessor = (ScreenAccessor) this;
        screenAccessor.bettercommandblock$getMinecraft()
                .setScreen(new CommandPresetMenuScreen(screen, CommandPresetMenuScreen.Mode.IMPORT_TO_EDITOR));
    }

    @Unique
    private void betterCommandBlock$openExportScreen() {
        this.betterCommandBlock$saveEditorState();
        Screen screen = (Screen) (Object) this;
        ScreenAccessor screenAccessor = (ScreenAccessor) this;
        screenAccessor.bettercommandblock$getMinecraft()
                .setScreen(new CommandPresetExportScreen(screen, this.bettercommandblock$buildExportContext()));
    }

    @Inject(method = "resize", at = @At("HEAD"))
    private void betterCommandBlock$saveBeforeResize(Minecraft minecraft, int width, int height, CallbackInfo ci) {
        this.betterCommandBlock$saveEditorState();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void betterCommandBlock$injectTick(CallbackInfo ci) {
        if (this.betterCommandBlock$nameEdit != null) {
            this.betterCommandBlock$nameEdit.tick();
        }
        if (this.betterCommandBlock$multilineEdit != null) {
            this.betterCommandBlock$multilineEdit.tick();
            if (this.betterCommandBlock$changedItem
                    && (Object) this instanceof CommandBlockItemInventorySync.Editor held
                    && held.bettercommandblock$target().canApply(this.minecraft)) {
                this.betterCommandBlock$changedItem = false;
            }
            if (this.betterCommandBlock$multilineEdit.invalidCommand()) return;
            boolean focused = this.betterCommandBlock$shouldShowHints();
            this.betterCommandBlock$syncLowerAreaVisibility(focused);
            if (focused && !this.betterCommandBlock$wasInputFocused) {
                this.betterCommandBlock$cachedSyntaxHintCursor = -1;
                this.betterCommandBlock$syncCommandEditFromMultiline(true);
                this.commandSuggestions.updateCommandInfo();
                this.commandSuggestions.showSuggestions(false);
            } else if (focused) {
                this.betterCommandBlock$refreshSuggestionsIfCursorMoved();
            }
            this.betterCommandBlock$updateCachedSyntaxHints();
            this.betterCommandBlock$refreshSuggestionPane();
            this.betterCommandBlock$wasInputFocused = focused;
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void betterCommandBlock$injectRenderSync(
            GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        // Placed minecarts have no BCB subclass init hook.
        if (this.betterCommandBlock$exportReturnRestorePending || this.betterCommandBlock$pendingImportPreset != null) {
            this.bettercommandblock$applyExportReturnRestore();
        }
        if (this.betterCommandBlock$syncing || this.betterCommandBlock$multilineEdit == null
                || this.betterCommandBlock$multilineEdit.invalidCommand()) {
            return;
        }

        String commandEditValue = this.commandEdit.getValue();
        String multilineValue = this.betterCommandBlock$multilineEdit.getValue();
        if (commandEditValue.equals(multilineValue)) {
            return;
        }
        if (commandEditValue.isEmpty() && !multilineValue.isEmpty()) {
            this.betterCommandBlock$syncCommandEditFromMultiline(false);
            return;
        }
        if (!commandEditValue.isEmpty()) {
            this.betterCommandBlock$syncing = true;
            try {
                this.betterCommandBlock$multilineEdit.setValueFromSync(commandEditValue);
            } finally {
                this.betterCommandBlock$syncing = false;
            }
        }
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void betterCommandBlock$injectRenderCustom(
            GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (this.betterCommandBlock$multilineEdit == null) {
            return;
        }

        ScreenAccessor accessor = (ScreenAccessor) this;
        Layout layout = this.betterCommandBlock$layout;
        Font font = accessor.bettercommandblock$getFont();
        boolean focused = this.betterCommandBlock$shouldShowHints();
        this.betterCommandBlock$syncLowerAreaVisibility(focused);
        guiGraphics.fillGradient(0, 0, accessor.bettercommandblock$getWidth(),
                accessor.bettercommandblock$getHeight(), 0x58070e1d, 0xa0040a12);
        frame(guiGraphics, font, layout, this.betterCommandBlock$nameEdit != null);

        button(guiGraphics, font, this.doneButton, mouseX, mouseY, Kind.PRIMARY);
        button(guiGraphics, font, this.cancelButton, mouseX, mouseY, Kind.NORMAL);
        button(guiGraphics, font, this.betterCommandBlock$commandTabButton, mouseX, mouseY, Kind.SELECTED);
        button(guiGraphics, font, this.betterCommandBlock$importTabButton, mouseX, mouseY, Kind.TAB);
        button(guiGraphics, font, this.betterCommandBlock$exportTabButton, mouseX, mouseY, Kind.TAB);
        for (Renderable renderable : accessor.bettercommandblock$getRenderables()) {
            if (renderable instanceof CycleButton<?> cycle && cycle != this.outputButton) {
                button(guiGraphics, font, cycle, mouseX, mouseY, Kind.MODE);
            }
        }

        if (this.betterCommandBlock$nameEdit != null) {
            this.betterCommandBlock$nameEdit.render(guiGraphics, mouseX, mouseY, partialTick);
        }
        guiGraphics.drawString(font, Component.translatable("advMode.command"),
                layout.left(), this.betterCommandBlock$commandLabelY, MUTED, false);
        this.betterCommandBlock$renderExitFocusHints(guiGraphics, accessor, mouseX, mouseY, focused);
        this.betterCommandBlock$multilineEdit.render(guiGraphics, mouseX, mouseY, partialTick);

        boolean invalid = this.betterCommandBlock$multilineEdit.invalidCommand();
        if (invalid || this.betterCommandBlock$changedItem) {
            Component error = Component.translatable(invalid
                    ? "bettercommandblock.studio.invalid_command" : "bettercommandblock.studio.changed_item");
            guiGraphics.drawString(font, fit(font, error.getString(), layout.inner()),
                    layout.left(), this.betterCommandBlock$hintBandY, 0xffff8794, false);
        }
        if (focused) {
            this.betterCommandBlock$resetDefaultCursor();
            if (!invalid && !this.betterCommandBlock$changedItem) {
                this.betterCommandBlock$updateCachedSyntaxHints();
                this.betterCommandBlock$renderSyntaxUsageAboveSuggestions(guiGraphics, accessor);
            }
            int captionY = layout.paneY() - 12;
            guiGraphics.drawString(font, SUGGESTION_LABEL, layout.left(), captionY, MUTED, false);
            guiGraphics.drawString(font, DETAIL_LABEL, this.betterCommandBlock$suggestionDetailPane.getX(), captionY, MUTED, false);
            this.betterCommandBlock$suggestionPane.render(guiGraphics, mouseX, mouseY, partialTick);
            this.betterCommandBlock$suggestionPane.applyCursorStyle(mouseX, mouseY);
            this.betterCommandBlock$suggestionDetailPane.render(guiGraphics, mouseX, mouseY, partialTick);
        } else {
            int y = layout.paneY();
            guiGraphics.drawString(font, Component.translatable("advMode.previousOutput"), layout.left(), y - 12, MUTED, false);
            guiGraphics.fill(layout.left(), y, this.outputButton.getX() - GAP, y + 20, FIELD);
            this.previousEdit.render(guiGraphics, mouseX, mouseY, partialTick);
            button(guiGraphics, font, this.outputButton, mouseX, mouseY,
                    this.outputButton.getValue() ? Kind.MODE : Kind.NORMAL);
        }
        ci.cancel();
    }

    @Inject(method = "onDone", at = @At("HEAD"), cancellable = true)
    private void betterCommandBlock$verifyBeforeSave(CallbackInfo ci) {
        if (!this.doneButton.active || !CommandPreset.validCommand(this.betterCommandBlock$getEditedCommandValue())) {
            ci.cancel();
            return;
        }
        if ((Object) this instanceof CommandBlockItemInventorySync.Editor held
                && !held.bettercommandblock$target().canApply(this.minecraft)) {
            this.betterCommandBlock$changedItem = true;
            ci.cancel();
            return;
        }
        this.betterCommandBlock$syncCommandEditFromMultiline(false);
    }

    @Unique
    private void betterCommandBlock$onMultilineEdited(String value) {
        if (this.betterCommandBlock$multilineEdit.invalidCommand()) {
            this.betterCommandBlock$resetHints();
            return;
        }
        if (this.betterCommandBlock$syncing) {
            return;
        }

        this.betterCommandBlock$syncCommandEditFromMultiline(true);
    }

    @Unique
    private void betterCommandBlock$syncCommandEditFromMultiline(boolean refreshSuggestions) {
        if (this.betterCommandBlock$syncing || this.betterCommandBlock$multilineEdit == null
                || this.betterCommandBlock$multilineEdit.invalidCommand()) {
            return;
        }

        String value = this.betterCommandBlock$multilineEdit.getValue();
        int cursor = this.betterCommandBlock$multilineEdit.getCursorPosition();
        this.betterCommandBlock$syncing = true;
        try {
            if (!value.equals(this.commandEdit.getValue())) {
                this.commandEdit.setValue(value);
            }
            this.commandEdit.setCursorPosition(Math.min(cursor, value.length()));
        } finally {
            this.betterCommandBlock$syncing = false;
        }

        this.betterCommandBlock$lastSyncedCommand = value;
        this.betterCommandBlock$lastSyncedCursor = cursor;
        if (refreshSuggestions && this.betterCommandBlock$shouldShowHints()) {
            this.commandSuggestions.updateCommandInfo();
            this.commandSuggestions.showSuggestions(false);
        }
    }

    @Unique
    private void betterCommandBlock$refreshSuggestionsIfCursorMoved() {
        if (this.betterCommandBlock$multilineEdit == null) {
            return;
        }

        String value = this.betterCommandBlock$multilineEdit.getValue();
        int cursor = this.betterCommandBlock$multilineEdit.getCursorPosition();
        if (value.equals(this.betterCommandBlock$lastSyncedCommand)
                && cursor == this.betterCommandBlock$lastSyncedCursor) {
            return;
        }

        this.betterCommandBlock$syncCommandEditFromMultiline(true);
    }

    @Unique
    private void betterCommandBlock$syncMultilineFromCommandEdit() {
        if (this.betterCommandBlock$syncing || this.betterCommandBlock$multilineEdit == null) {
            return;
        }

        String value = this.commandEdit.getValue();
        int cursor = this.commandEdit.getCursorPosition();
        this.betterCommandBlock$syncing = true;
        try {
            if (!value.equals(this.betterCommandBlock$multilineEdit.getValue())) {
                this.betterCommandBlock$multilineEdit.setValueFromSync(value);
            }
            this.betterCommandBlock$multilineEdit.setCursorPosition(cursor);
        } finally {
            this.betterCommandBlock$syncing = false;
        }

        this.betterCommandBlock$lastSyncedCommand = value;
        this.betterCommandBlock$lastSyncedCursor = cursor;
    }

    @Unique
    private void betterCommandBlock$resetDefaultCursor() {
        ScreenAccessor screenAccessor = (ScreenAccessor) this;
        long window = screenAccessor.bettercommandblock$getMinecraft().getWindow().getWindow();
        GLFW.glfwSetCursor(window, 0L);
    }

    @Unique
    private void betterCommandBlock$updateCachedSyntaxHints() {
        if (this.betterCommandBlock$multilineEdit == null || !this.betterCommandBlock$shouldShowHints()) {
            return;
        }

        ScreenAccessor screenAccessor = (ScreenAccessor) this;
        if (screenAccessor.bettercommandblock$getMinecraft().player == null
                || screenAccessor.bettercommandblock$getMinecraft().player.connection == null) {
            return;
        }

        String command = this.betterCommandBlock$multilineEdit.getValue();
        int cursor = this.betterCommandBlock$multilineEdit.getCursorPosition();
        int firstSpace = command.indexOf(' ');
        boolean atRoot = firstSpace == -1 || cursor <= firstSpace;
        String selection = "";
        if (atRoot) {
            CommandSuggestions.SuggestionsList popup =
                    ((CommandSuggestionsStateAccessor) (Object) this.commandSuggestions).bettercommandblock$getSuggestionsList();
            if (popup != null) {
                CommandSuggestionsListAccessor rows = (CommandSuggestionsListAccessor) (Object) popup;
                int index = rows.bettercommandblock$getCurrent();
                List<Suggestion> suggestions = rows.bettercommandblock$getSuggestionList();
                if (index >= 0 && index < suggestions.size()) selection = suggestions.get(index).getText();
            }
        }
        if (command.equals(this.betterCommandBlock$cachedSyntaxHintCommand)
                && cursor == this.betterCommandBlock$cachedSyntaxHintCursor
                && selection.equals(this.betterCommandBlock$cachedRootSelection)) {
            return;
        }

        this.betterCommandBlock$cachedRootSelection = selection;
        if (atRoot) {
            // getSmartUsage(root) starts with the first registered command, which
            // need not even match the prefix. Follow the actual selected row.
            String first = firstSpace < 0 ? command : command.substring(0, firstSpace);
            String root = selection.isEmpty() ? first : selection;
            if (root.startsWith("/")) root = root.substring(1);
            var connection = screenAccessor.bettercommandblock$getMinecraft().player.connection;
            var dispatcher = connection.getCommands();
            var node = dispatcher.getRoot().getChild(root);
            if (node == null) {
                this.betterCommandBlock$cachedSyntaxHints = CommandSyntaxHintResolver.State.empty();
            } else {
                List<String> branches = List.copyOf(dispatcher.getSmartUsage(node, connection.getSuggestionsProvider()).values());
                String usage = branches.isEmpty() ? root : root + " " + String.join(" | ", branches);
                this.betterCommandBlock$cachedSyntaxHints = new CommandSyntaxHintResolver.State(usage, branches, -1);
            }
            this.betterCommandBlock$cachedSyntaxHintCommand = command;
            this.betterCommandBlock$cachedSyntaxHintCursor = cursor;
            return;
        }

        CommandSyntaxHintResolver.State previous = this.betterCommandBlock$cachedSyntaxHints;
        CommandSyntaxHintResolver.State resolved =
                CommandSyntaxHintResolver.resolve(
                        command,
                        cursor,
                        screenAccessor.bettercommandblock$getMinecraft().player.connection.getCommands(),
                        screenAccessor.bettercommandblock$getMinecraft().player.connection.getSuggestionsProvider());
        if (resolved.isPresent()) {
            this.betterCommandBlock$cachedSyntaxHints = resolved;
        } else if (previous.isPresent()
                && command.equals(this.betterCommandBlock$cachedSyntaxHintCommand)) {
            int activeIndex =
                    CommandSyntaxHintResolver.resolveActiveIndexOnly(
                            command,
                            cursor,
                            screenAccessor.bettercommandblock$getMinecraft().player.connection.getCommands(),
                            screenAccessor
                                    .bettercommandblock$getMinecraft()
                                    .player
                                    .connection
                                    .getSuggestionsProvider());
            if (activeIndex < 0 || activeIndex >= previous.syntaxElements().size()) {
                activeIndex = CommandArgumentSpan.argumentIndexAt(command, cursor);
            }
            if (activeIndex >= 0 && activeIndex < previous.syntaxElements().size()) {
                this.betterCommandBlock$cachedSyntaxHints =
                        new CommandSyntaxHintResolver.State(
                                previous.usageLine(), previous.syntaxElements(), activeIndex);
            } else {
                this.betterCommandBlock$cachedSyntaxHints = resolved;
            }
        } else {
            this.betterCommandBlock$cachedSyntaxHints = resolved;
        }
        this.betterCommandBlock$cachedSyntaxHintCommand = command;
        this.betterCommandBlock$cachedSyntaxHintCursor = cursor;
    }

    @Unique
    private void betterCommandBlock$renderSyntaxUsageAboveSuggestions(GuiGraphics guiGraphics, ScreenAccessor accessor) {
        CommandSyntaxHintResolver.State hints = this.betterCommandBlock$cachedSyntaxHints;
        if (!hints.isPresent()) {
            List<FormattedCharSequence> usage =
                    ((CommandSuggestionsAccessor) (Object) this.commandSuggestions).bettercommandblock$getCommandUsage();
            if (usage.isEmpty()) {
                return;
            }
            hints = new CommandSyntaxHintResolver.State(
                    this.betterCommandBlock$toPlainString(usage.get(0)),
                    this.betterCommandBlock$extractSyntaxElements(usage),
                    this.betterCommandBlock$resolveActiveSyntaxIndex(
                            this.betterCommandBlock$extractSyntaxElements(usage)));
        }

        String usage = hints.usageLine();
        Font font = accessor.bettercommandblock$getFont();
        Layout layout = this.betterCommandBlock$layout;
        int y = this.betterCommandBlock$hintBandY;
        int left = layout.left();
        int right = layout.right();
        Matcher matcher = SYNTAX_ELEMENT_PATTERN.matcher(usage);
        int active = hints.activeArgumentIndex();
        int index = 0;
        int start = -1;
        int end = -1;
        while (active >= 0 && matcher.find()) {
            if (index++ == active) {
                start = matcher.start();
                end = matcher.end();
                break;
            }
        }
        if (start < 0) {
            guiGraphics.drawString(font, fit(font, usage, layout.inner()), left, y, MUTED, false);
            return;
        }
        String before = usage.substring(0, start);
        String token = usage.substring(start, end);
        int tokenWidth = font.width(token);
        int tokenX = Math.max(left, Math.min(left + font.width(before), right - tokenWidth - 4));
        guiGraphics.enableScissor(left, y - 1, right, y + 10);
        guiGraphics.drawString(font, before, tokenX - font.width(before), y, MUTED, false);
        guiGraphics.drawString(font, token, tokenX, y, AQUA, false);
        guiGraphics.drawString(font, usage.substring(end), tokenX + tokenWidth, y, MUTED, false);
        guiGraphics.disableScissor();
    }

    @Unique
    private void betterCommandBlock$renderExitFocusHints(
            GuiGraphics guiGraphics, ScreenAccessor accessor, int mouseX, int mouseY, boolean focusedInput) {
        Layout layout = this.betterCommandBlock$layout;
        Font font = accessor.bettercommandblock$getFont();
        int rowY = this.betterCommandBlock$commandLabelY;
        int right = layout.right();
        this.betterCommandBlock$exitButtonW = 0;
        if (focusedInput) {
            String hint = fit(font, EXIT_FOCUS_HINT.getString(), layout.inner() / 3);
            this.betterCommandBlock$exitButtonW = font.width(hint) + 22;
            this.betterCommandBlock$exitButtonH = 13;
            this.betterCommandBlock$exitButtonX = right - this.betterCommandBlock$exitButtonW;
            this.betterCommandBlock$exitButtonY = rowY - 2;
            boolean over = this.betterCommandBlock$isOverExitFocusButton(mouseX, mouseY);
            guiGraphics.fill(this.betterCommandBlock$exitButtonX, rowY - 2, right, rowY + 11, over ? HOVER : PANEL);
            guiGraphics.drawString(font, hint, this.betterCommandBlock$exitButtonX + 4, rowY, over ? TEXT : MUTED, false);
            guiGraphics.drawString(font, "×", right - 10, rowY, AQUA, false);
            right = this.betterCommandBlock$exitButtonX - 8;
        }
        String count = this.betterCommandBlock$multilineEdit.getValue().length() + " / 32500";
        int countX = right - font.width(count);
        if (countX >= layout.left() + 78) guiGraphics.drawString(font, count, countX, rowY, MUTED, false);
    }

    @Unique
    private boolean betterCommandBlock$shouldShowHints() {
        if (this.betterCommandBlock$multilineEdit == null) {
            return false;
        }
        Screen screen = (Screen) (Object) this;
        return screen.getFocused() == this.betterCommandBlock$multilineEdit && this.betterCommandBlock$multilineEdit.isFocused();
    }

    @Unique
    private void betterCommandBlock$syncLowerAreaVisibility(boolean focusedInput) {
        if (this.betterCommandBlock$multilineEdit == null) {
            return;
        }
        // Only the suggestions and previous output share a slot. Server-owned
        // controls must keep their enabled state until updateGui arrives.
        this.betterCommandBlock$suggestionPane.visible = focusedInput;
        this.betterCommandBlock$suggestionDetailPane.visible = focusedInput;
        this.previousEdit.setVisible(!focusedInput);
        this.outputButton.visible = !focusedInput;
        this.betterCommandBlock$importTabButton.active = this.doneButton.active;
        this.betterCommandBlock$exportTabButton.active = this.doneButton.active;
    }

    @Unique
    private void betterCommandBlock$clearInputFocusAndHints() {
        if (this.betterCommandBlock$multilineEdit == null) {
            return;
        }
        Screen screen = (Screen) (Object) this;
        screen.setFocused(null);
        this.betterCommandBlock$multilineEdit.setFocused(false);
        this.betterCommandBlock$syncLowerAreaVisibility(false);
        this.betterCommandBlock$resetHints();
    }

    @Unique
    private void betterCommandBlock$resetHints() {
        this.betterCommandBlock$visibleSuggestions = null;
        if (this.betterCommandBlock$suggestionPane != null) {
            this.betterCommandBlock$suggestionPane.clear();
        }
        if (this.betterCommandBlock$suggestionDetailPane != null) {
            this.betterCommandBlock$suggestionDetailPane.clear();
        }
        this.commandSuggestions.hide();
        this.betterCommandBlock$lastDetailLines = List.of();
        this.betterCommandBlock$lastDetailHighlight = -2;
        this.betterCommandBlock$wasInputFocused = false;
        this.betterCommandBlock$resetDefaultCursor();
    }

    @Unique
    private void betterCommandBlock$focusNameEdit() {
        if (this.betterCommandBlock$nameEdit == null) {
            return;
        }
        this.betterCommandBlock$clearInputFocusAndHints();
        Screen screen = (Screen) (Object) this;
        screen.setFocused(this.betterCommandBlock$nameEdit);
        this.betterCommandBlock$nameEdit.setFocused(true);
    }

    @Unique
    private void betterCommandBlock$focusInputAndKeepHints() {
        if (this.betterCommandBlock$multilineEdit == null) {
            return;
        }
        Screen screen = (Screen) (Object) this;
        screen.setFocused(this.betterCommandBlock$multilineEdit);
        this.betterCommandBlock$multilineEdit.setFocused(true);
    }

    @Unique
    private boolean betterCommandBlock$isOverHintPane(double mouseX, double mouseY) {
        return (this.betterCommandBlock$suggestionPane != null
                        && this.betterCommandBlock$suggestionPane.visible
                        && this.betterCommandBlock$suggestionPane.isMouseOver(mouseX, mouseY))
                || (this.betterCommandBlock$suggestionDetailPane != null
                        && this.betterCommandBlock$suggestionDetailPane.visible
                        && this.betterCommandBlock$suggestionDetailPane.isMouseOver(mouseX, mouseY));
    }

    @Unique
    private boolean betterCommandBlock$isOverExitFocusButton(double mouseX, double mouseY) {
        return this.betterCommandBlock$exitButtonW > 0
                && mouseX >= this.betterCommandBlock$exitButtonX
                && mouseX < this.betterCommandBlock$exitButtonX + this.betterCommandBlock$exitButtonW
                && mouseY >= this.betterCommandBlock$exitButtonY
                && mouseY < this.betterCommandBlock$exitButtonY + this.betterCommandBlock$exitButtonH;
    }

    @Unique
    private void betterCommandBlock$refreshSuggestionPane() {
        if (this.betterCommandBlock$suggestionPane == null) {
            return;
        }
        if (!this.betterCommandBlock$shouldShowHints()) {
            if (this.betterCommandBlock$wasInputFocused) this.betterCommandBlock$resetHints();
            return;
        }

        if (this.betterCommandBlock$suggestionDetailPane != null) {
            CommandSyntaxHintResolver.State hints = this.betterCommandBlock$cachedSyntaxHints;
            List<String> detailLines = new ArrayList<>(hints.syntaxElements());
            if (detailLines.isEmpty() && hints.isPresent()) {
                detailLines.add(hints.usageLine());
            }
            if (detailLines.isEmpty()) {
                List<FormattedCharSequence> usage =
                        ((CommandSuggestionsAccessor) (Object) this.commandSuggestions).bettercommandblock$getCommandUsage();
                for (FormattedCharSequence sequence : usage) {
                    detailLines.add(this.betterCommandBlock$toPlainString(sequence));
                }
            }
            if (!detailLines.equals(this.betterCommandBlock$lastDetailLines)) {
                this.betterCommandBlock$suggestionDetailPane.setLines(detailLines);
                this.betterCommandBlock$lastDetailLines = List.copyOf(detailLines);
                this.betterCommandBlock$lastDetailHighlight = -2;
            }
            int highlight = hints.activeArgumentIndex();
            if (highlight != this.betterCommandBlock$lastDetailHighlight) {
                this.betterCommandBlock$suggestionDetailPane.setHighlightedLine(highlight);
                this.betterCommandBlock$lastDetailHighlight = highlight;
            }
        }

        // Minecraft sorts the Brigadier results before applying an index.
        // Display that exact list, avoiding a second sort or a stale future.
        CommandSuggestions.SuggestionsList list =
                ((CommandSuggestionsStateAccessor) (Object) this.commandSuggestions).bettercommandblock$getSuggestionsList();
        if (list != this.betterCommandBlock$visibleSuggestions) {
            this.betterCommandBlock$visibleSuggestions = list;
            if (list == null) {
                this.betterCommandBlock$suggestionPane.clear();
            } else {
                List<Suggestion> sorted = ((CommandSuggestionsListAccessor) (Object) list).bettercommandblock$getSuggestionList();
                this.betterCommandBlock$suggestionPane.setSuggestions(sorted.stream().map(Suggestion::getText).toList());
            }
        }
        if (list != null) {
            this.betterCommandBlock$suggestionPane.setSelectedIndex(
                    ((CommandSuggestionsListAccessor) (Object) list).bettercommandblock$getCurrent());
        }
    }

    @Unique
    private void betterCommandBlock$applySuggestionByMouseClick(int selectedIndex) {
        if (selectedIndex < 0 || this.betterCommandBlock$multilineEdit == null) {
            return;
        }
        CommandSuggestions.SuggestionsList list =
                ((CommandSuggestionsStateAccessor) (Object) this.commandSuggestions).bettercommandblock$getSuggestionsList();
        if (list == null || list != this.betterCommandBlock$visibleSuggestions) {
            this.betterCommandBlock$refreshSuggestionPane();
            return;
        }
        CommandSuggestionsListAccessor listAccessor = (CommandSuggestionsListAccessor) (Object) list;
        listAccessor.bettercommandblock$setCurrent(selectedIndex);
        this.betterCommandBlock$multilineEdit.recordUndoBeforeExternalChange();
        this.betterCommandBlock$syncCommandEditFromMultiline(false);
        listAccessor.bettercommandblock$invokeUseSuggestion();
        this.betterCommandBlock$syncMultilineFromCommandEdit();
        this.betterCommandBlock$focusInputAndKeepHints();
        ((CommandSuggestionsInputAccessor) (Object) this.commandSuggestions).bettercommandblock$setKeepSuggestions(false);
        this.commandSuggestions.updateCommandInfo();
        this.commandSuggestions.showSuggestions(false);
    }

    @Unique
    private int betterCommandBlock$resolveActiveSyntaxIndex(List<String> syntaxElements) {
        if (syntaxElements.isEmpty() || this.betterCommandBlock$multilineEdit == null) {
            return -1;
        }

        ScreenAccessor screenAccessor = (ScreenAccessor) this;
        if (screenAccessor.bettercommandblock$getMinecraft().player == null
                || screenAccessor.bettercommandblock$getMinecraft().player.connection == null) {
            return -1;
        }

        String command = this.betterCommandBlock$multilineEdit.getValue();
        int cursor = this.betterCommandBlock$multilineEdit.getCursorPosition();
        int argumentIndex =
                CommandSyntaxHintResolver.resolveActiveIndexOnly(
                        command,
                        cursor,
                        screenAccessor.bettercommandblock$getMinecraft().player.connection.getCommands(),
                        screenAccessor.bettercommandblock$getMinecraft().player.connection.getSuggestionsProvider());
        if (argumentIndex < 0 || argumentIndex >= syntaxElements.size()) {
            return -1;
        }
        return argumentIndex;
    }

    @Unique
    private String betterCommandBlock$toPlainString(FormattedCharSequence sequence) {
        StringBuilder builder = new StringBuilder();
        sequence.accept((index, style, codePoint) -> {
            builder.appendCodePoint(codePoint);
            return true;
        });
        return builder.toString();
    }

    @Unique
    private List<String> betterCommandBlock$extractSyntaxElements(List<FormattedCharSequence> usage) {
        List<String> elements = new ArrayList<>();
        for (FormattedCharSequence sequence : usage) {
            String plain = this.betterCommandBlock$toPlainString(sequence);
            Matcher matcher = SYNTAX_ELEMENT_PATTERN.matcher(plain);
            while (matcher.find()) {
                elements.add(matcher.group());
            }
        }
        return elements;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void betterCommandBlock$injectKeyPressed(
            int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (this.betterCommandBlock$multilineEdit == null) {
            return;
        }

        boolean focused = this.betterCommandBlock$shouldShowHints();
        boolean naming = this.betterCommandBlock$nameEdit != null && this.betterCommandBlock$nameEdit.isFocused();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && (focused || naming)) {
            this.betterCommandBlock$clearInputFocusAndHints();
            cir.setReturnValue(true);
            return;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (naming) {
                this.betterCommandBlock$focusInputAndKeepHints();
                cir.setReturnValue(true);
            } else if (!this.doneButton.active) {
                cir.setReturnValue(true);
            } else if (focused || this.getFocused() == null) {
                this.onDone();
                cir.setReturnValue(true);
            }
            return;
        }
        if (keyCode != GLFW.GLFW_KEY_TAB && keyCode != GLFW.GLFW_KEY_DOWN && keyCode != GLFW.GLFW_KEY_UP) return;
        if (!focused || this.betterCommandBlock$multilineEdit.invalidCommand()) {
            cir.setReturnValue(super.keyPressed(keyCode, scanCode, modifiers));
            return;
        }

        this.betterCommandBlock$syncCommandEditFromMultiline(false);
        this.setFocused(this.commandEdit);
        boolean handled;
        try {
            handled = this.commandSuggestions.keyPressed(keyCode, scanCode, modifiers);
        } finally {
            this.setFocused(this.betterCommandBlock$multilineEdit);
        }
        if (!handled) {
            cir.setReturnValue(super.keyPressed(keyCode, scanCode, modifiers));
            return;
        }
        String value = this.commandEdit.getValue();
        int cursor = this.commandEdit.getCursorPosition();
        if (!value.equals(this.betterCommandBlock$multilineEdit.getValue())
                || cursor != this.betterCommandBlock$multilineEdit.getCursorPosition()) {
            this.betterCommandBlock$multilineEdit.recordUndoBeforeExternalChange();
            this.betterCommandBlock$syncMultilineFromCommandEdit();
            ((CommandSuggestionsInputAccessor) (Object) this.commandSuggestions).bettercommandblock$setKeepSuggestions(false);
            this.commandSuggestions.updateCommandInfo();
            this.commandSuggestions.showSuggestions(false);
        }
        // Cycling an existing list must not rebuild it and jump back to row 0.
        this.betterCommandBlock$refreshSuggestionPane();
        cir.setReturnValue(true);
    }

    @Override
    public void onClose() {
        this.betterCommandBlock$resetDefaultCursor();
        if (this.betterCommandBlock$suggestionPane != null) {
            this.betterCommandBlock$suggestionPane.resetInteractionState();
        }
        MouseInputCleanup.clearAllMouseState(Minecraft.getInstance());
        super.onClose();
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseReleased(mouseX, mouseY, button);
        if (button == 0 && this.betterCommandBlock$suggestionPane != null) {
            handled |= this.betterCommandBlock$suggestionPane.mouseReleased(mouseX, mouseY, button);
            handled |= this.betterCommandBlock$suggestionDetailPane.mouseReleased(mouseX, mouseY, button);
        }
        return handled;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void betterCommandBlock$injectMouseClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 0 || this.betterCommandBlock$multilineEdit == null) {
            return;
        }
        if (this.betterCommandBlock$commandTabButton.isMouseOver(mouseX, mouseY)) {
            this.betterCommandBlock$focusInputAndKeepHints();
            cir.setReturnValue(true);
            return;
        }
        if (this.betterCommandBlock$shouldShowHints() && this.betterCommandBlock$isOverExitFocusButton(mouseX, mouseY)) {
            this.betterCommandBlock$clearInputFocusAndHints();
            cir.setReturnValue(true);
            return;
        }
        if (this.betterCommandBlock$shouldShowHints() && this.betterCommandBlock$isOverHintPane(mouseX, mouseY)) {
            boolean handled = false;
            if (this.betterCommandBlock$suggestionPane != null && this.betterCommandBlock$suggestionPane.visible) {
                handled = this.betterCommandBlock$suggestionPane.mouseClicked(mouseX, mouseY, button) || handled;
            }
            if (this.betterCommandBlock$suggestionDetailPane != null && this.betterCommandBlock$suggestionDetailPane.visible) {
                handled = this.betterCommandBlock$suggestionDetailPane.mouseClicked(mouseX, mouseY, button) || handled;
            }
            this.betterCommandBlock$focusInputAndKeepHints();
            cir.setReturnValue(handled);
            return;
        }
        boolean overMultiline = this.betterCommandBlock$multilineEdit.isMouseOver(mouseX, mouseY);
        if (!overMultiline) this.betterCommandBlock$clearInputFocusAndHints();
        // Route to visible widgets. Vanilla's hidden suggestions popup has a different hit box.
        cir.setReturnValue(super.mouseClicked(mouseX, mouseY, button));
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void betterCommandBlock$injectMouseScrolled(
            double mouseX, double mouseY, double scrollDelta, CallbackInfoReturnable<Boolean> cir) {
        if (this.betterCommandBlock$multilineEdit == null || !this.betterCommandBlock$shouldShowHints()) {
            return;
        }
        boolean handled = false;
        if (this.betterCommandBlock$suggestionPane != null && this.betterCommandBlock$suggestionPane.visible) {
            handled = this.betterCommandBlock$suggestionPane.mouseScrolled(mouseX, mouseY, scrollDelta) || handled;
        }
        if (this.betterCommandBlock$suggestionDetailPane != null && this.betterCommandBlock$suggestionDetailPane.visible) {
            handled = this.betterCommandBlock$suggestionDetailPane.mouseScrolled(mouseX, mouseY, scrollDelta) || handled;
        }
        if (handled) this.betterCommandBlock$focusInputAndKeepHints();
        cir.setReturnValue(handled || super.mouseScrolled(mouseX, mouseY, scrollDelta));
    }
}

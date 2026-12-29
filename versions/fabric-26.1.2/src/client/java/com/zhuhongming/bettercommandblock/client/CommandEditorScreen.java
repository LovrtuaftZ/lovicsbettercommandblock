package com.zhuhongming.bettercommandblock.client;

import com.zhuhongming.bettercommandblock.BetterCommandBlockMod.Rename;
import com.zhuhongming.bettercommandblock.preset.CommandPreset;
import com.zhuhongming.bettercommandblock.preset.CommandFocusScreen;
import com.zhuhongming.bettercommandblock.preset.CommandPresetExportScreen;
import com.zhuhongming.bettercommandblock.preset.CommandPresetMenuScreen;
import com.zhuhongming.bettercommandblock.preset.CommandPresets;
import com.zhuhongming.bettercommandblock.preset.CommandTextArea;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCommandBlockPacket;
import net.minecraft.network.protocol.game.ServerboundSetCommandMinecartPacket;
import net.minecraft.world.entity.vehicle.minecart.MinecartCommandBlock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity.Mode;
import org.lwjgl.glfw.GLFW;

import static com.zhuhongming.bettercommandblock.client.StudioUi.*;

/** A draft stays local while switching to presets. Cancel never mutates the world or item. */
public final class CommandEditorScreen extends Screen {
    private final BlockPos pos;
    private final MinecartCommandBlock cart;
    private final ItemStack original;
    private final int slot;
    private final boolean isCart;
    private boolean ready, allowName, conditional, active, tracking;
    private String name = "", oldName = "", command = "", output = "", type = "pulse";
    private String icon = "", tag = "command";
    private int x, y, w, h;
    private EditBox nameBox, outputBox;
    private CommandTextArea commandBox;
    private Action modeButton, conditionButton, redstoneButton, trackButton;
    private Component error;

    private CommandEditorScreen(BlockPos pos, MinecartCommandBlock cart, ItemStack item, int slot) {
        super(tr(slot >= 0 ? "held" : cart == null ? "block" : "cart"));
        this.pos = pos;
        this.cart = cart;
        this.original = item;
        this.slot = slot;
        isCart = cart != null || item.is(Items.COMMAND_BLOCK_MINECART);
    }

    public static CommandEditorScreen block(CommandBlockEntity block) {
        // Do not trust local command text until the server's block-entity update has arrived.
        return new CommandEditorScreen(block.getBlockPos().immutable(), null, ItemStack.EMPTY, -1);
    }

    public static CommandEditorScreen minecart(MinecartCommandBlock cart) {
        var editor = new CommandEditorScreen(null, cart, ItemStack.EMPTY, -1);
        editor.read(cart.getCommandBlock());
        if (cart.getCustomName() != null) editor.oldName = editor.name = cart.getCustomName().getString();
        return editor;
    }

    public static CommandEditorScreen held(ItemStack item, int slot) {
        var editor = new CommandEditorScreen(null, null, item, slot);
        var data = CommandItems.data(item);
        editor.command = data.getStringOr("Command", "");
        editor.oldName = editor.name = item.getOrDefault(DataComponents.CUSTOM_NAME, Component.empty()).getString();
        editor.type = item.is(Items.CHAIN_COMMAND_BLOCK) ? "chain" : item.is(Items.REPEATING_COMMAND_BLOCK) ? "repeat" : "pulse";
        editor.active = data.getBooleanOr("auto", item.is(Items.CHAIN_COMMAND_BLOCK));
        editor.tracking = data.getBooleanOr("TrackOutput", true);
        editor.conditional = Boolean.TRUE.equals(item.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .get(CommandBlock.CONDITIONAL));
        editor.ready = true;
        return editor;
    }

    private void read(BaseCommandBlock block) {
        tracking = block.isTrackOutput();
        command = block.getCommand();
        oldName = name = block.getCustomName() == null ? "" : block.getCustomName().getString();
        output = block.getLastOutput().getString();
        ready = true;
    }

    public void onBlockData(BlockPos received) {
        if (ready || !received.equals(pos) || minecraft.level == null
                || !(minecraft.level.getBlockEntity(pos) instanceof CommandBlockEntity block)) return;
        read(block.getCommandBlock());
        type = switch (block.getMode()) {
            case AUTO -> "repeat";
            case SEQUENCE -> "chain";
            case REDSTONE -> "pulse";
        };
        conditional = block.isConditional();
        active = block.isAutomatic();
        rebuildWidgets();
    }

    @Override
    protected void init() {
        w = Math.min(width - 10, 480);
        h = Math.min(height - 10, 330);
        x = (width - w) / 2;
        y = (height - h) / 2;
        int left = x + 12, right = x + w - 12, bottom = y + h;
        addRenderableWidget(new Action(x + w - 26, y + 4, 18, 17, Component.literal("×"), this::onClose).flat());
        if (!ready) return;
        allowName = slot >= 0 || ClientPlayNetworking.canSend(Rename.ID);
        int button = Math.min(85, (w - 30) / 4);
        int nameX = left + font.width(tr("name")) + 7;
        nameBox = addRenderableWidget(field(font, nameX, y + 32, right - 2 * button - 10 - nameX, tr("name"), name, 100));
        nameBox.setResponder(s -> name = s);
        nameBox.setEditable(allowName);
        if (!allowName) nameBox.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("no_server")));
        addRenderableWidget(new Action(right - 2 * button - 5, y + 31, button, 19, tr("import"),
                () -> minecraft.setScreen(new CommandPresetMenuScreen(this, this::importPreset))));
        addRenderableWidget(new Action(right - button, y + 31, button, 19, tr("export_short"),
                () -> minecraft.setScreen(new CommandPresetExportScreen(this, draft()))));

        addRenderableWidget(new Action(left + font.width(tr("command")) + 7, y + 52, 58, 16,
                tr("focus"), () -> minecraft.setScreen(new CommandFocusScreen(this, commandBox)))
                .flat().hint(tr("focus_hint")));
        int controls = bottom - 87;
        CommandTextArea previous = commandBox;
        commandBox = addRenderableWidget(new CommandTextArea(minecraft, font, left, y + 70, w - 29,
                controls - y - 76, tr("placeholder"), tr("command")));
        commandBox.setCharacterLimit(Math.max(32500, command.length()));
        if (previous != null && previous.getValue().equals(command)) commandBox.copyStateFrom(previous);
        else commandBox.setValue(command);
        commandBox.setValueListener(s -> { command = s; error = null; });

        int cell = (right - left - 15) / 4;
        if (!isCart) {
            modeButton = addRenderableWidget(new Action(left, controls, cell, 18, tr(type), () -> {
                type = type.equals("pulse") ? "repeat" : type.equals("repeat") ? "chain" : "pulse";
                modeButton.setMessage(tr(type));
                if (type.equals("chain")) active = true;
                redstoneButton.setMessage(redstone());
            }));
            conditionButton = addRenderableWidget(new Action(left + cell + 5, controls, cell, 18, condition(), () -> {
                conditional = !conditional;
                conditionButton.setMessage(condition());
            }).selected(() -> conditional));
            redstoneButton = addRenderableWidget(new Action(left + 2 * (cell + 5), controls, cell, 18, redstone(), () -> {
                active = !active;
                redstoneButton.setMessage(redstone());
            }).selected(() -> active));
        }
        int trackX = isCart ? left : left + 3 * (cell + 5);
        trackButton = addRenderableWidget(new Action(trackX, controls, right - trackX, 18, tracking(), () -> {
            tracking = !tracking;
            trackButton.setMessage(tracking());
            outputBox.setValue(tracking ? output : "");
            outputBox.moveCursorToStart(false);
        }).selected(() -> tracking));

        int outputX = left + font.width(tr("output")) + 7;
        outputBox = addRenderableWidget(field(font, outputX, bottom - 63, right - outputX, tr("output"),
                tracking ? output : "", Math.max(1, output.length())));
        outputBox.setEditable(false);
        addRenderableWidget(new Action(right - button * 2 - 5, bottom - 29, button, 19, tr("cancel"), this::onClose));
        addRenderableWidget(new Action(right - button, bottom - 29, button, 19, tr("save"), this::save).primary()
                .hint(tr("save_hint")));
    }

    @Override
    protected void setInitialFocus() {
        if (ready) setFocused(commandBox);
        else super.setInitialFocus();
    }

    private Component control(String key) {
        Component full = tr(key);
        return font.width(full) > (w - 39) / 4 - 4 ? tr("short." + key) : full;
    }

    private Component condition() { return control(conditional ? "conditional" : "unconditional"); }
    private Component redstone() { return control(active ? "always" : "redstone"); }
    private Component tracking() { return control(tracking ? "tracking" : "silent"); }

    private void importPreset(CommandPreset p) {
        if (allowName) name = p.getName();
        command = p.getCommand();
        type = p.getBlockType();
        conditional = p.isConditional();
        active = p.isAlwaysActive();
        icon = p.getIcon();
        tag = p.getCategoryTag();
        error = null;
    }

    private CommandPreset draft() {
        String iconId = icon.isBlank() ? BuiltInRegistries.ITEM.getKey(CommandItems.variant(type)).toString() : icon;
        return new CommandPreset(name, command, type, iconId, false, "", tag, conditional, active);
    }

    private void save() {
        if (!ready || !CommandItems.canEdit(minecraft)) {
            error = tr("permission");
            return;
        }
        if (!CommandPresets.validCommand(command)) {
            error = tr("invalid_command");
            return;
        }
        if (allowName && !name.equals(oldName) && name.length() > 100) {
            error = tr("invalid_name");
            return;
        }
        var player = minecraft.player;
        if (slot >= 0) {
            var held = player.inventoryMenu.getSlot(slot);
            if (slot != 45 && slot != player.getInventory().getSelectedSlot() + 36
                    || !ItemStack.matches(held.getItem(), original)) {
                error = tr("changed_item");
                return;
            }
            ItemStack updated = CommandItems.apply(original, draft(), tracking);
            if (name.equals(oldName) && original.has(DataComponents.CUSTOM_NAME)) {
                updated.set(DataComponents.CUSTOM_NAME, original.get(DataComponents.CUSTOM_NAME));
            }
            minecraft.gameMode.handleCreativeModeItemAdd(updated, slot);
            held.set(updated.copy());
        } else {
            if (cart != null) {
                if (!cart.isAlive() || cart.level() != minecraft.level || !player.isWithinEntityInteractionRange(cart, 1.0)) {
                    error = tr("out_of_range");
                    return;
                }
                minecraft.getConnection().send(new ServerboundSetCommandMinecartPacket(cart.getId(), command, tracking));
            } else {
                if (minecraft.level == null || !player.isWithinBlockInteractionRange(pos, 1.0)
                        || !(minecraft.level.getBlockEntity(pos) instanceof CommandBlockEntity)) {
                    error = tr("out_of_range");
                    return;
                }
                Mode mode = type.equals("chain") ? Mode.SEQUENCE : type.equals("repeat") ? Mode.AUTO : Mode.REDSTONE;
                minecraft.getConnection().send(new ServerboundSetCommandBlockPacket(pos, command, mode, tracking, conditional, active));
            }
            if (allowName && !name.equals(oldName) && ClientPlayNetworking.canSend(Rename.ID)) {
                ClientPlayNetworking.send(new Rename(cart == null ? pos : cart.blockPosition(), cart == null ? -1 : cart.getId(), name));
            }
        }
        onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ready && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER
                || event.hasControlDown() && event.key() == GLFW.GLFW_KEY_S)
                && (event.hasControlDown() || commandBox.isFocused() || nameBox.isFocused())) {
            save();
            return true;
        }
        if (ready && commandBox.isFocused() && event.key() == GLFW.GLFW_KEY_TAB) return commandBox.keyPressed(event);
        return super.keyPressed(event);
    }

    @Override
    public void tick() {
        if (commandBox != null) commandBox.tick();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        String note = pos == null ? "BCB" : pos.getX() + "  " + pos.getY() + "  " + pos.getZ();
        panel(g, font, x, y, w, h, title, note);
        if (!ready) {
            g.centeredText(font, tr("loading"), x + w / 2, y + h / 2, MUTED);
        } else {
            backdrop(g, nameBox);
            backdrop(g, outputBox);
            g.text(font, tr("name"), x + 12, y + 36, MUTED, false);
            g.text(font, tr("command"), x + 12, y + 57, MUTED, false);
            g.text(font, tr("output"), x + 12, y + h - 59, MUTED, false);
            String length = command.length() + " / 32500";
            g.text(font, length, x + w - 12 - font.width(length), y + 57, command.length() > 32500 ? ERROR : DIM, false);
            Component status = error == null ? commandBox.status() : error;
            boolean idle = status.getString().isBlank();
            String hint = idle ? tr(w < 365 ? "short.editor_hint" : "editor_hint").getString() : status.getString();
            g.text(font, fit(font, hint, w - 35 - Math.min(85, (w - 30) / 4) * 2), x + 12, y + h - 23,
                    error != null ? ERROR : idle ? MUTED : AQUA, false);
        }
        super.extractRenderState(g, mx, my, delta);
    }
}

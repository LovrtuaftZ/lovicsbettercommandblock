package com.zhuhongming.bettercommandblock.preset;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.resources.Identifier;
import static com.zhuhongming.bettercommandblock.client.StudioUi.*;

public final class CommandPresetExportScreen extends Screen {
    private final Screen parent;
    private int x, y, w, h;
    private String name = "", command = "", icon = "minecraft:command_block", type = "pulse", tag = "command";
    private boolean active, conditional;
    private EditBox nameBox, iconBox;
    private CommandTextArea commandBox;
    private Component error;
    private Action modeButton, tagButton, conditionalButton, redstoneButton;

    public CommandPresetExportScreen(Screen parent, CommandPreset initial) {
        super(tr("export"));
        this.parent = parent;
        if (initial != null) {
            name = initial.getName();
            command = initial.getCommand();
            icon = initial.getIcon();
            type = initial.getBlockType();
            tag = initial.getCategoryTag();
            active = initial.isAlwaysActive();
            conditional = initial.isConditional();
        }
    }

    @Override
    protected void init() {
        w = Math.min(width - 10, 420);
        h = Math.min(height - 10, 295);
        x = (width - w) / 2;
        y = (height - h) / 2;
        int left = x + 14, half = (w - 34) / 2;
        addRenderableWidget(new Action(x + w - 26, y + 4, 18, 17, Component.literal("×"), this::onClose).flat());
        nameBox = addRenderableWidget(field(font, left, y + 47, half, tr("name"), name, 100));
        nameBox.setResponder(s -> name = s);
        iconBox = addRenderableWidget(field(font, left + half + 6, y + 47, half - 25, tr("icon"), icon, 200));
        iconBox.setResponder(s -> icon = s);
        addRenderableWidget(new Action(left + 2 * half - 15, y + 46, 21, 19, Component.literal("…"),
                () -> minecraft.setScreen(new CommandIconScreen(this, icon, id -> icon = id))).hint(tr("search_icon")));
        int row = y + h - 99;
        commandBox = addRenderableWidget(new CommandTextArea(minecraft, font, left, y + 84, w - 33,
                row - y - 90, tr("placeholder"), tr("command")));
        commandBox.setCharacterLimit(Math.max(32500, command.length()));
        commandBox.setValue(command);
        commandBox.setValueListener(s -> { command = s; error = null; });
        modeButton = addRenderableWidget(new Action(left, row, half, 18, tr(type), () -> {
            type = type.equals("pulse") ? "repeat" : type.equals("repeat") ? "chain" : "pulse";
            modeButton.setMessage(tr(type));
        }));
        tagButton = addRenderableWidget(new Action(left + half + 6, row, half, 18, tr("tag", tr(tag)), () -> {
            tag = CommandPreset.cycleExportTag(tag);
            tagButton.setMessage(tr("tag", tr(tag)));
        }));
        conditionalButton = addRenderableWidget(new Action(left, row + 23, half, 18, condition(), () -> {
            conditional = !conditional;
            conditionalButton.setMessage(condition());
        }).selected(() -> conditional));
        redstoneButton = addRenderableWidget(new Action(left + half + 6, row + 23, half, 18, redstone(), () -> {
            active = !active;
            redstoneButton.setMessage(redstone());
        }).selected(() -> active));
        int cell = (w - 38) / 3;
        addRenderableWidget(new Action(left, y + h - 30, cell, 19, tr("cancel"), this::onClose));
        addRenderableWidget(new Action(left + cell + 5, y + h - 30, cell, 19, tr("save_as"), () -> save(true)));
        addRenderableWidget(new Action(left + 2 * (cell + 5), y + h - 30, cell, 19, tr("save"), () -> save(false))
                .primary().hint(tr("save_local")));
    }

    @Override protected void setInitialFocus() { setFocused(nameBox); }
    @Override public void tick() { commandBox.tick(); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDown() && event.key() == GLFW.GLFW_KEY_S) {
            save(false);
            return true;
        }
        if (commandBox.isFocused() && event.key() == GLFW.GLFW_KEY_TAB) return commandBox.keyPressed(event);
        return super.keyPressed(event);
    }

    private Component condition() { return tr(conditional ? "conditional" : "unconditional"); }
    private Component redstone() { return tr(active ? "always" : "redstone"); }

    private void save(boolean chooseFolder) {
        try {
            if (Identifier.tryParse(icon) == null) throw new IllegalArgumentException("Invalid icon");
            CommandPreset data = new CommandPreset(name, command, type, icon, false, "", tag, conditional, active);
            if (!data.isValid() || !CommandPresets.validCommand(command)) throw new IllegalArgumentException("Invalid preset");
            Path folder = CommandPresetManager.getCustomPresetDir();
            if (chooseFolder) {
                Path previous = PresetExportHistory.loadLastDirectory();
                String path = TinyFileDialogs.tinyfd_selectFolderDialog(tr("save_as").getString(),
                        (previous == null ? folder : previous).toAbsolutePath().toString());
                if (path == null || path.isBlank()) return;
                folder = Path.of(path);
            }
            Path file = CommandPresets.writeNew(folder, data);
            if (chooseFolder) PresetExportHistory.saveLastDirectory(folder);
            if (minecraft.player != null) minecraft.player.sendSystemMessage(tr("saved", file.getFileName().toString()));
            onClose();
        } catch (FileAlreadyExistsException e) {
            error = tr("exists");
        } catch (IllegalArgumentException e) {
            error = tr("invalid");
        } catch (IOException e) {
            error = tr("folder_error");
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        panel(g, font, x, y, w, h, title, ".pvic");
        g.text(font, tr("name"), x + 14, y + 34, MUTED, false);
        g.text(font, tr("icon"), x + 20 + (w - 34) / 2, y + 34, MUTED, false);
        g.text(font, tr("command"), x + 14, y + 71, MUTED, false);
        backdrop(g, nameBox);
        backdrop(g, iconBox);
        String status = (error == null ? commandBox.status() : error).getString();
        if (status.isBlank()) status = tr("editor_hint").getString();
        g.text(font, fit(font, status, w - 28), x + 14, y + h - 48, error == null ? MUTED : ERROR, false);
        super.extractRenderState(g, mx, my, delta);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}

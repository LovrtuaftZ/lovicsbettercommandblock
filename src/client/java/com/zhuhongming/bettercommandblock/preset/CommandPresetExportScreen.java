package com.zhuhongming.bettercommandblock.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.zhuhongming.bettercommandblock.preset.CommandPresetExportContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CommandPresetExportScreen extends Screen {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int LIMIT = 32_500;
    private static final String PREFIX = "screen.lovicsbettercommandblock.preset_export.";
    private final Screen parent;
    private final List<ResourceLocation> minecraftItemIds = new ArrayList<>();
    private final Map<ResourceLocation, String> iconLocalizedNameMap = new HashMap<>();

    private EditBox fileNameField;
    private PresetCommandMultiLineEditBox commandField;
    private EditBox iconSearchField;
    private PresetIconGridWidget iconGridWidget;
    private int panelX, panelY, panelWidth, panelHeight, iconIndex;
    private String initialName = "", initialCommand = "";
    private String blockType = "pulse";
    private boolean conditional, alwaysActive;
    private String tag = CommandPreset.TAG_PATTERN;
    private Component status;
    private boolean error;

    public CommandPresetExportScreen(Screen parent) {
        this(parent, CommandPresetExportContext.empty());
    }

    public CommandPresetExportScreen(Screen parent, CommandPresetExportContext context) {
        super(label("title"));
        this.parent = parent;
        if (context == null) context = CommandPresetExportContext.empty();
        initialName = sanitizeFileName(context.name());
        initialCommand = context.command();
        blockType = context.blockType();
        conditional = context.conditional();
        alwaysActive = context.alwaysActive();
    }

    private static Component label(String key, Object... args) {
        return Component.translatable(PREFIX + key, args);
    }

    private Component tagLabel() {
        return Component.translatable("screen.lovicsbettercommandblock.preset_menu.tag." + tag);
    }

    @Override
    protected void init() {
        if (fileNameField != null) initialName = fileNameField.getValue();
        if (commandField != null) initialCommand = commandField.getValue();
        String query = iconSearchField == null ? "" : iconSearchField.getValue();
        ResourceLocation selected = iconGridWidget == null ? null : iconGridWidget.getSelectedIconId();
        panelWidth = Math.min(496, width - 20);
        panelHeight = Math.min(366, height - 16);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        int left = panelX + 14, span = panelWidth - 28, right = left + span;
        int footer = panelY + panelHeight - 31;
        int commandHeight = Math.max(40, (panelHeight - 118) * 2 / 5);
        int controls = panelY + 62 + commandHeight;
        int column = (span - 12) / 4;
        int gridTop = controls + 44;

        addRenderableWidget(new PresetUi.Action(panelX + panelWidth - 26, panelY + 4, 19, 17,
                Component.literal("×"), b -> onClose()).tab(() -> false).hint(Component.translatable("gui.back")));
        fileNameField = field(left, panelY + 32, span, label("name"), 128, initialName);
        commandField = addRenderableWidget(new PresetCommandMultiLineEditBox(minecraft, font,
                left, panelY + 57, span - 6, commandHeight, label("command"), label("command")));
        // Keep an overflow character so a pasted command cannot silently become a shorter valid one.
        commandField.setCharacterLimit(LIMIT + 1);
        commandField.setValue(initialCommand);
        commandField.setValueListener(value -> status = null);
        commandField.onRejectedPaste(() -> showError(Component.translatable("bettercommandblock.studio.invalid_command")));
        addRenderableWidget(new PresetUi.Action(left, controls, column, 18, label(blockType), b -> {
            blockType = nextBlockType(blockType);
            b.setMessage(label(blockType));
        }));
        addRenderableWidget(new PresetUi.Action(left + column + 4, controls, column, 18,
                label(conditional ? "if" : "always"), b -> {
            conditional = !conditional;
            b.setMessage(label(conditional ? "if" : "always"));
        }));
        addRenderableWidget(new PresetUi.Action(left + (column + 4) * 2, controls, column, 18,
                label(alwaysActive ? "auto" : "redstone"), b -> {
            alwaysActive = !alwaysActive;
            b.setMessage(label(alwaysActive ? "auto" : "redstone"));
        }));
        int tagX = left + (column + 4) * 3;
        addRenderableWidget(new PresetUi.Action(tagX, controls, right - tagX, 18, tagLabel(), b -> {
            tag = CommandPreset.cycleExportTag(tag);
            b.setMessage(tagLabel());
        }).hint(label("tag")));
        iconSearchField = field(left, controls + 22, span, label("icon"), 64, query);
        if (minecraftItemIds.isEmpty()) collectMinecraftItems();
        iconGridWidget = addRenderableWidget(new PresetIconGridWidget(
                left, gridTop, span - 6, footer - gridTop - 5, minecraftItemIds, iconIndex));
        filterIcons(selected == null ? iconGridWidget.getSelectedIconId() : selected);
        iconSearchField.setResponder(ignored -> filterIcons(iconGridWidget.getSelectedIconId()));

        addRenderableWidget(new PresetUi.Action(right - 149, footer + 6, 62, 19,
                Component.translatable("gui.back"), b -> onClose()));
        addRenderableWidget(new PresetUi.Action(right - 82, footer + 6, 82, 19,
                label("confirm"), b -> exportPreset()).primary().hint(label("folder")));
        setInitialFocus(fileNameField);
    }

    private EditBox field(int x, int y, int w, Component caption, int limit, String value) {
        EditBox field = new EditBox(font, x + 63, y + 5, w - 70, 12, caption);
        field.setBordered(false);
        field.setMaxLength(limit);
        field.setTextColor(PresetUi.TEXT);
        field.setValue(value);
        return addRenderableWidget(field);
    }

    private void drawField(GuiGraphics g, EditBox field) {
        int x = panelX + 14, y = field.getY() - 5, right = panelX + panelWidth - 14;
        g.fill(x, y, x + 56, y + 19, PresetUi.PANEL);
        g.fill(x + 56, y, right, y + 19, PresetUi.FIELD);
        g.fill(x + 56, y, x + 57, y + 19, field.isFocused() ? PresetUi.AQUA : PresetUi.EDGE);
        g.drawString(font, field.getMessage(), x + 6, y + 5, PresetUi.MUTED, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        PresetUi.backdrop(g, width, height);
        int length = commandField.getValue().length();
        PresetUi.panel(g, font, panelX, panelY, panelWidth, panelHeight, title, length + " / " + LIMIT);
        drawField(g, fileNameField);
        drawField(g, iconSearchField);
        int bottom = panelY + panelHeight;
        g.fill(panelX, bottom - 31, panelX + panelWidth, bottom, PresetUi.PANEL);
        g.fill(panelX, bottom - 31, panelX + panelWidth, bottom - 30, PresetUi.EDGE);
        Component hint = status == null ? label("format") : status;
        if (length > LIMIT) hint = label("too_long", LIMIT);
        g.drawString(font, PresetUi.fit(font, hint.getString(), panelWidth - 184),
                panelX + 14, bottom - 19, (error && status != null) || length > LIMIT ? 0xFFFF9EAE : PresetUi.MUTED, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        fileNameField.tick();
        commandField.tick();
        iconSearchField.tick();
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void collectMinecraftItems() {
        minecraftItemIds.clear();
        iconLocalizedNameMap.clear();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            if (!"minecraft".equals(id.getNamespace())) {
                continue;
            }
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR) {
                continue;
            }
            minecraftItemIds.add(id);
            iconLocalizedNameMap.put(id, item.getDescription().getString().toLowerCase(Locale.ROOT));
        }
        minecraftItemIds.sort(Comparator.comparing(ResourceLocation::toString));
        ResourceLocation preferredId = ResourceLocation.tryParse("minecraft:glass_pane");
        int preferred = preferredId == null ? -1 : minecraftItemIds.indexOf(preferredId);
        iconIndex = preferred >= 0 ? preferred : 0;
    }

    private void filterIcons(ResourceLocation previous) {
        String query = iconSearchField.getValue().trim().toLowerCase(Locale.ROOT);
        List<ResourceLocation> filtered = new ArrayList<>();
        for (ResourceLocation id : minecraftItemIds) {
            if (query.isEmpty() || id.toString().contains(query)
                    || iconLocalizedNameMap.getOrDefault(id, "").contains(query)) {
                filtered.add(id);
            }
        }
        iconGridWidget.setIconIds(filtered, previous);
    }

    private void exportPreset() {
        String fileName = sanitizeFileName(fileNameField.getValue());
        String command = commandField.getValue();
        if (command.length() > LIMIT) {
            showError(label("too_long", LIMIT));
            return;
        }
        if (!CommandPreset.validCommand(command)) {
            showError(Component.translatable("bettercommandblock.studio.invalid_command"));
            return;
        }
        if (fileName.isBlank() || command.isBlank()) {
            showError(label("empty"));
            return;
        }
        Path folder = PresetExportHistory.loadLastDirectory();
        if (folder == null || !Files.isDirectory(folder)) folder = CommandPresetManager.getCustomPresetDir();
        String selected = TinyFileDialogs.tinyfd_selectFolderDialog(
                label("folder").getString(), folder.toAbsolutePath().toString());
        if (selected == null || selected.isBlank()) return;
        try {
            savePreset(Path.of(selected), fileName, command.trim());
        } catch (IOException | java.nio.file.InvalidPathException exception) {
            showError(label("failed", exception.getMessage()));
        }
    }

    private void savePreset(Path folder, String name, String command) throws IOException {
        Path output = folder.resolve(name + ".pvic");
        if (Files.exists(output) && !TinyFileDialogs.tinyfd_messageBox(
                label("title").getString(), label("replace", output.getFileName().toString()).getString(),
                "yesno", "warning", false)) return;
        ExportPresetData data = new ExportPresetData();
        data.name = name;
        data.command = command;
        data.blockType = blockType;
        data.icon = iconGridWidget.getSelectedIconId().toString();
        data.tag = tag;
        data.conditional = conditional;
        data.alwaysActive = alwaysActive;

        Files.createDirectories(folder);
        Path temp = Files.createTempFile(folder, ".pvic-", ".tmp");
        try {
            Files.writeString(temp, GSON.toJson(data), StandardCharsets.UTF_8);
            try {
                Files.move(temp, output, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
        PresetExportHistory.saveLastDirectory(folder);
        status = label("saved", output.getFileName().toString());
        error = false;
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.displayClientMessage(label("saved", output.toString()).copy().withStyle(ChatFormatting.GREEN), false);
        }
    }

    private void showError(Component message) {
        status = message;
        error = true;
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), false);
        }
    }

    private static String nextBlockType(String current) {
        return switch (current) {
            case "pulse" -> "repeat";
            case "repeat" -> "chain";
            default -> "pulse";
        };
    }

    private static String sanitizeFileName(String input) {
        if (input == null) {
            return "";
        }
        String trimmed = input.trim();
        // Keep Chinese and other Unicode letters, only strip characters invalid for Windows file names.
        return trimmed.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private static final class ExportPresetData {
        String name;
        String command;
        String blockType;
        String icon;
        String tag;
        boolean conditional;
        boolean alwaysActive;
    }
}

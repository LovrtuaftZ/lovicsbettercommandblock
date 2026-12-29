package com.zhuhongming.bettercommandblock.preset;

import com.zhuhongming.bettercommandblock.BetterCommandBlockClient;
import com.zhuhongming.bettercommandblock.client.CommandItems;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import static com.zhuhongming.bettercommandblock.client.StudioUi.*;

public final class CommandPresetMenuScreen extends Screen {
    private static final String[] SOURCES = {"all", "builtin", "custom"};
    private static final String[] TAGS = {"all", "pattern", "animation", "text", "command"};
    private final Screen parent;
    private final Consumer<CommandPreset> importer;
    private final PresetThumbnailResolver thumbnails = new PresetThumbnailResolver();
    private final List<CommandPreset> all = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private int x, y, w, h, source, tag, offset, visible, total;
    private Component message;
    private Action tags;
    private String query = "";
    private EditBox search;

    public CommandPresetMenuScreen() { this(null, null); }

    public CommandPresetMenuScreen(Screen parent, Consumer<CommandPreset> importer) {
        super(tr("presets"));
        this.parent = parent;
        this.importer = importer;
    }

    @Override
    protected void init() {
        w = Math.min(width - 10, 420);
        h = Math.min(height - 10, 320);
        x = (width - w) / 2;
        y = (height - h) / 2;
        visible = Math.max(1, (h - 98) / 22);
        all.clear();
        all.addAll(CommandPresets.examples());
        CommandPresetManager manager = CommandPresetManager.getInstance();
        manager.reloadAllPresets();
        all.addAll(manager.getAllPresets());
        rows.clear();
        addRenderableWidget(new Action(x + w - 26, y + 4, 18, 17, Component.literal("×"), this::onClose).flat());
        int left = x + 14;
        Runnable studio = importer == null ? BetterCommandBlockClient.studio() : null;
        int size = (w - 28 - (studio == null ? 5 : 10)) / (studio == null ? 2 : 3);
        if (studio != null) {
            addRenderableWidget(new Action(left, y + 31, size, 18, tr("studio"), studio).primary());
            left += size + 5;
        }
        addRenderableWidget(new Action(left, y + 31, size, 18, tr("folder"), this::openFolder));
        left += size + 5;
        addRenderableWidget(new Action(left, y + 31, x + w - 14 - left, 18, tr("export"),
                () -> minecraft.setScreen(new CommandPresetExportScreen(this, null))));
        boolean compact = w < 380;
        int tabX = x + 14;
        for (int i = 0; i < SOURCES.length; i++) {
            int index = i;
            size = i == 0 ? (compact ? 28 : 40) : (compact ? 43 : 48);
            addRenderableWidget(new Action(tabX, y + 54, size, 18, tr(SOURCES[i]), () -> {
                source = index;
                refresh(0);
            }).flat().selected(() -> source == index));
            tabX += size + 3;
        }
        size = compact ? 96 : 119;
        int searchWidth = x + w - 14 - size - tabX - 6;
        search = addRenderableWidget(field(font, tabX + 1, y + 54, searchWidth, tr("search"), query, 120));
        search.setHint(tr(compact ? "search_small" : "search"));
        search.setTooltip(Tooltip.create(tr("search_hint")));
        search.setResponder(value -> {
            query = value;
            refresh(0);
        });
        tags = addRenderableWidget(new Action(x + w - size - 14, y + 54, size, 18, tagLabel(), () -> {
            tag = (tag + 1) % TAGS.length;
            tags.setMessage(tagLabel());
            refresh(0);
        }).flat().selected(() -> tag != 0).hint(tr("next_tag")));
        refresh(offset);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && search.isMouseOver(event.x(), event.y())) {
            search.setValue("");
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDown() && event.key() == GLFW.GLFW_KEY_F) {
            setFocused(search);
            search.moveCursorToEnd(false);
            search.setHighlightPos(0);
            return true;
        }
        return super.keyPressed(event);
    }

    private Component tagLabel() { return tr("tag", tr(TAGS[tag])); }

    private void refresh(int next) {
        message = null;
        rows.forEach(this::removeWidget);
        rows.clear();
        List<CommandPreset> filtered = all.stream()
                .filter(p -> source == 0 || (source == 1) == p.isBuiltin())
                .filter(p -> tag == 0 || TAGS[tag].equals(p.getCategoryTag()))
                .filter(p -> CommandPresets.matches(p, query)).toList();
        total = filtered.size();
        offset = Math.clamp(next, 0, Math.max(0, total - visible));
        for (int i = 0; i < visible && offset + i < total; i++) {
            rows.add(addRenderableWidget(new Row(x + 14, y + 78 + i * 22, w - 28, filtered.get(offset + i))));
        }
    }

    private void openFolder() {
        Path folder = CommandPresetManager.getCustomPresetDir();
        try {
            Files.createDirectories(folder);
            Util.getPlatform().openFile(folder.toFile());
        } catch (IOException | RuntimeException e) {
            message = tr("folder_error");
        }
    }

    private void select(CommandPreset preset) {
        if (importer == null) {
            message = CommandItems.give(minecraft, preset);
            if (message != null) return;
        } else {
            if (!CommandPresets.validCommand(preset.getCommand())) {
                message = tr("invalid_command");
                return;
            }
            importer.accept(preset);
        }
        onClose();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (total <= visible || dy == 0 || mx < x || mx >= x + w || my < y + 75 || my >= y + h - 20) return false;
        refresh(offset + (dy > 0 ? -1 : 1));
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        String range = total == 0 ? "0" : (offset + 1) + "–" + (offset + rows.size()) + " / " + total;
        panel(g, font, x, y, w, h, title, range);
        backdrop(g, search);
        g.fill(x + 14, y + 73, x + w - 14, y + 74, EDGE);
        if (total == 0) g.centeredText(font, tr("empty"), x + w / 2, y + (h + 54) / 2, MUTED);
        if (total > visible) {
            int track = visible * 22 - 2, bar = Math.max(5, visible * track / total);
            int top = y + 78 + (track - bar) * offset / (total - visible);
            g.fill(x + w - 9, y + 78, x + w - 7, y + 78 + track, EDGE);
            g.fill(x + w - 9, top, x + w - 7, top + bar, AQUA);
        }
        g.fill(x, y + h - 20, x + w, y + h, PANEL);
        g.fill(x, y + h - 20, x + w, y + h - 19, EDGE);
        g.fill(x + 14, y + h - 11, x + 18, y + h - 7, AQUA);
        String key = importer == null ? "give_hint" : "import_hint";
        Component hint = message != null ? message : tr(w < 376 ? "short." + key : key);
        g.text(font, fit(font, hint.getString(), w - 38), x + 24, y + h - 14, message != null ? ERROR : MUTED, false);
        super.extractRenderState(g, mx, my, delta);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        thumbnails.releaseTextures(minecraft);
        super.removed();
    }

    private final class Row extends Button {
        private final CommandPreset preset;
        private final Identifier thumbnail;
        private final ItemStack icon;

        Row(int x, int y, int w, CommandPreset p) {
            super(x, y, w, 20, Component.literal(p.getName()), button -> select(p), DEFAULT_NARRATION);
            preset = p;
            thumbnail = p.isBuiltin() ? null : thumbnails.loadThumbnail(minecraft, p);
            Identifier id = Identifier.tryParse(p.getIcon());
            icon = new ItemStack(id == null ? CommandItems.variant(p.getBlockType()) : BuiltInRegistries.ITEM.getValue(id));
            setTooltip(Tooltip.create(Component.literal(fit(font, p.getCommand(), Math.max(120, w - 8)))));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
            boolean hover = isHovered() || isFocused() && minecraft.getLastInputType().isKeyboard();
            int x = getX(), y = getY();
            g.fill(x, y, getRight(), getBottom(), hover ? HOVER : PANEL);
            if (hover) g.fill(x, y, x + 2, getBottom(), AQUA);
            if (thumbnail != null) g.blit(thumbnail, x + 5, y + 2, x + 21, y + 18, 0f, 1f, 0f, 1f);
            else if (!icon.isEmpty()) g.fakeItem(icon, x + 5, y + 2);
            Component sourceText = tr(preset.isBuiltin() ? "builtin" : "custom");
            int right = getRight() - 7 - font.width(sourceText);
            g.text(font, sourceText, right, y + 6, preset.isBuiltin() ? MUTED : AQUA, false);
            g.text(font, fit(font, preset.getName(), right - x - 35), x + 27, y + 6, TEXT, false);
        }
    }
}

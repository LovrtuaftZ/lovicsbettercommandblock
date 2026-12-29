package com.zhuhongming.bettercommandblock.preset;

import com.zhuhongming.bettercommandblock.api.AbstractCommandBlockEditScreenAccess;
import com.zhuhongming.bettercommandblock.network.CommandPresetClientNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

public final class CommandPresetMenuScreen extends Screen {

    public enum Mode {
        GIVE_ITEM,
        IMPORT_TO_EDITOR
    }

    private static final String MENU = "screen.lovicsbettercommandblock.preset_menu.";
    private static final int ROW_HEIGHT = 22;

    private final List<CommandPreset> presets = new ArrayList<>();
    private final List<CommandPreset> filteredPresets = new ArrayList<>();
    private final List<FlatPresetButton> presetButtons = new ArrayList<>();
    private final Map<CommandPreset, ResourceLocation> presetThumbnails = new HashMap<>();
    private final PresetThumbnailResolver thumbnailResolver = new PresetThumbnailResolver();
    private int scrollOffset;
    private SourceFilter sourceFilter = SourceFilter.ALL;
    private TagFilter tagFilter = TagFilter.ALL;

    private PresetUi.Search search;
    private String query = "";
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int listTop;
    private int visibleRows;

    private final Screen parent;
    private final Mode mode;

    public CommandPresetMenuScreen() {
        this(null, Mode.GIVE_ITEM);
    }

    public CommandPresetMenuScreen(Screen parent, Mode mode) {
        super(Component.translatable("screen.lovicsbettercommandblock.preset_menu.title"));
        this.parent = parent;
        this.mode = mode;
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();
        this.panelWidth = Math.min(420, this.width - 24);
        this.panelHeight = Math.min(320, this.height - 40);
        this.panelX = (this.width - panelWidth) / 2;
        this.panelY = (this.height - panelHeight) / 2;

        this.listTop = panelY + 76;
        this.visibleRows = Math.max(1, (panelHeight - 96) / ROW_HEIGHT);
        presetButtons.clear();

        CommandPresetManager.getInstance().reloadAllPresets();
        this.presets.clear();
        this.presets.addAll(CommandPresetManager.getInstance().getAllPresets());
        thumbnailResolver.releaseCustomTextures(minecraft);
        presetThumbnails.clear();
        rebuildFilteredPresets();
        this.scrollOffset = Math.min(this.scrollOffset, maxScrollOffset());

        // Import mode belongs to a command-block draft, not a studio session.
        Runnable studio = mode == Mode.GIVE_ITEM ? CommandPresetMenuKeyMappings.studio() : null;
        int columns = studio == null ? 2 : 3;
        int actionWidth = (panelWidth - 28 - 4 * (columns - 1)) / columns;
        int left = panelX + 14;
        if (studio != null) {
            addRenderableWidget(new PresetUi.Action(left, panelY + 31, actionWidth, 18,
                    Component.translatable(MENU + "studio"), button -> studio.run())
                    .primary().hint(Component.translatable(MENU + "studio_hint")));
            left += actionWidth + 4;
        }
        addRenderableWidget(new PresetUi.Action(left, panelY + 31, actionWidth, 18,
                Component.translatable(MENU + "open_folder"), button -> openCustomPresetFolder()));
        left += actionWidth + 4;
        addRenderableWidget(new PresetUi.Action(left, panelY + 31, panelX + panelWidth - 14 - left, 18,
                Component.translatable(MENU + "export_custom"), button -> openExportScreen()));
        addRenderableWidget(new PresetUi.Action(panelX + panelWidth - 26, panelY + 4, 18, 17,
                Component.literal("×"), button -> onClose()).tab(() -> false)
                .hint(Component.translatable("gui.back")));
        int tabX = panelX + 14;
        for (SourceFilter filter : SourceFilter.values()) {
            int size = filter == SourceFilter.ALL ? 36 : 46;
            addRenderableWidget(new PresetUi.Action(tabX, panelY + 54, size, 18, filter.label, button -> {
                sourceFilter = filter;
                refreshRows();
            }).tab(() -> sourceFilter == filter));
            tabX += size + 2;
        }
        int remaining = panelX + panelWidth - 14 - tabX - 6;
        int width = Math.min(106, remaining / 2);
        search = addRenderableWidget(new PresetUi.Search(font, tabX + 2, panelY + 54, remaining - width,
                Component.translatable(MENU + "search"), Component.translatable(MENU + "search_hint")));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            refreshRows();
        });
        addRenderableWidget(new PresetUi.Action(panelX + panelWidth - 14 - width, panelY + 54, width, 18,
                tagTitle(), button -> {
                    tagFilter = tagFilter.next();
                    button.setMessage(tagTitle());
                    refreshRows();
                }).tab(() -> tagFilter != TagFilter.ALL).hint(Component.translatable(MENU + "next_tag")));
        rebuildPresetButtons();
    }

    private Component tagTitle() {
        return Component.translatable(MENU + "tag_filter", tagFilter.label);
    }

    private void refreshRows() {
        scrollOffset = 0;
        rebuildFilteredPresets();
        rebuildPresetButtons();
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_F && (hasControlDown()
                || (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0)) {
            setFocused(search);
            search.moveCursorToEnd();
            search.setHighlightPos(0);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void tick() {
        search.tick();
    }

    private void rebuildPresetButtons() {
        for (FlatPresetButton button : presetButtons) {
            this.removeWidget(button);
        }
        presetButtons.clear();

        int rows = Math.min(visibleRows, Math.max(0, filteredPresets.size() - scrollOffset));
        for (int i = 0; i < rows; i++) {
            CommandPreset preset = filteredPresets.get(scrollOffset + i);
            // Resolve only visible previews; remember misses as well as loaded textures.
            if (!presetThumbnails.containsKey(preset)) {
                presetThumbnails.put(preset, thumbnailResolver.loadThumbnail(minecraft, preset));
            }
            FlatPresetButton button = new FlatPresetButton(
                    panelX + 14,
                    listTop + i * ROW_HEIGHT,
                    panelWidth - 28,
                    ROW_HEIGHT - 2,
                    preset,
                    b -> onPresetSelected(preset));
            presetButtons.add(button);
            this.addRenderableWidget(button);
        }
    }

    private void rebuildFilteredPresets() {
        filteredPresets.clear();
        String needle = query.strip().toLowerCase(Locale.ROOT);
        for (CommandPreset preset : presets) {
            if (!sourceFilter.matches(preset)) {
                continue;
            }
            if (!tagFilter.matches(preset)) {
                continue;
            }
            if (!needle.isEmpty() && !preset.displayName().getString().toLowerCase(Locale.ROOT).contains(needle)
                    && !preset.getCommand().toLowerCase(Locale.ROOT).contains(needle)) {
                continue;
            }
            filteredPresets.add(preset);
        }
        filteredPresets.sort(
                Comparator.comparing((CommandPreset p) -> !p.isBuiltin())
                        .thenComparing(p -> p.isBuiltin() ? "" : p.getName(), String.CASE_INSENSITIVE_ORDER));
        scrollOffset = Math.min(scrollOffset, maxScrollOffset());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (filteredPresets.size() <= visibleRows) {
            return super.mouseScrolled(mouseX, mouseY, scrollY);
        }
        if (scrollY > 0) {
            scrollOffset = Math.max(0, scrollOffset - 1);
        } else if (scrollY < 0) {
            scrollOffset = Math.min(maxScrollOffset(), scrollOffset + 1);
        }
        rebuildPresetButtons();
        return true;
    }

    private int maxScrollOffset() {
        return Math.max(0, filteredPresets.size() - visibleRows);
    }

    private void openCustomPresetFolder() {
        Path customDir = CommandPresetManager.getCustomPresetDir();
        try {
            java.nio.file.Files.createDirectories(customDir);
            Util.getPlatform().openFile(customDir.toFile());
        } catch (Exception exception) {
            if (minecraft != null && minecraft.player != null) {
                minecraft.player.displayClientMessage(
                        Component.translatable("lovicsbettercommandblock.preset.open_folder_failed", customDir)
                                .withStyle(ChatFormatting.RED),
                        false);
            }
        }
    }

    private void onPresetSelected(CommandPreset preset) {
        if (mode == Mode.IMPORT_TO_EDITOR && parent instanceof AbstractCommandBlockEditScreenAccess editorAccess) {
            editorAccess.bettercommandblock$schedulePresetImport(preset);
            if (minecraft != null) {
                minecraft.setScreen(parent);
            }
            return;
        }
        givePresetToPlayer(preset);
    }

    private void givePresetToPlayer(CommandPreset preset) {
        if (minecraft == null || minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        CommandPresetClientNetworking.sendGivePreset(preset.lookupKey());
        this.onClose();
    }

    private void openExportScreen() {
        if (minecraft != null) {
            minecraft.setScreen(new CommandPresetExportScreen(this));
        }
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        PresetUi.backdrop(g, width, height);
        int total = filteredPresets.size();
        String range = total == 0 ? "0" : (scrollOffset + 1) + "–" + (scrollOffset + presetButtons.size()) + " / " + total;
        PresetUi.panel(g, font, panelX, panelY, panelWidth, panelHeight, title, range);
        PresetUi.footer(g, font, panelX, panelY + panelHeight - 20, panelWidth,
                Component.translatable(MENU + (mode == Mode.IMPORT_TO_EDITOR ? "hint_import" : "hint")));
        if (total == 0) {
            String empty = PresetUi.fit(font, Component.translatable(MENU + (query.isBlank() ? "empty" : "no_match")).getString(), panelWidth - 28);
            g.drawString(font, empty, panelX + (panelWidth - font.width(empty)) / 2,
                    listTop + (panelHeight - 100) / 2, PresetUi.MUTED, false);
        } else if (total > visibleRows) {
            int x = panelX + panelWidth - 8;
            int track = visibleRows * ROW_HEIGHT - 2;
            int thumb = Math.max(9, track * visibleRows / total);
            int top = listTop + (track - thumb) * scrollOffset / maxScrollOffset();
            g.fill(x, listTop, x + 2, listTop + track, PresetUi.EDGE);
            g.fill(x, top, x + 2, top + thumb, PresetUi.AQUA);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        thumbnailResolver.releaseCustomTextures(this.minecraft);
        presetThumbnails.clear();
        super.removed();
    }

    private final class FlatPresetButton extends Button {
        private final CommandPreset preset;
        private final ItemStack icon;
        private final Component source;
        private final int color;

        private FlatPresetButton(int x, int y, int width, int height, CommandPreset preset, OnPress onPress) {
            super(x, y, width, height, preset.displayName(), onPress, DEFAULT_NARRATION);
            this.preset = preset;
            icon = PresetUi.icon(preset.getIcon());
            source = preset.isBuiltin() ? SourceFilter.BUILTIN.label : SourceFilter.CUSTOM.label;
            color = preset.isAnimationTag() ? 0xFFFFA6E7 : preset.isTextTag() ? 0xFFFFCC87
                    : preset.isPatternTag() ? 0xFF9CE9B9 : PresetUi.SKY;
            if (!preset.isBuiltin() && !preset.lookupKey().equals(preset.getName())) {
                setTooltip(Tooltip.create(getMessage().copy().append("\n" + preset.getFileStem() + ".pvic")));
            } else if (font.width(getMessage()) + font.width(source) > width - 42) {
                setTooltip(Tooltip.create(getMessage()));
            }
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            PresetUi.row(g, font, this, color, presetThumbnails.get(preset), icon, source,
                    preset.isBuiltin() ? PresetUi.PURPLE : PresetUi.MUTED);
        }
    }

    private enum SourceFilter {
        ALL("all"),
        BUILTIN("builtin"),
        CUSTOM("custom");

        private final Component label;

        SourceFilter(String label) {
            this.label = Component.translatable(MENU + "source." + label);
        }

        private boolean matches(CommandPreset preset) {
            return switch (this) {
                case ALL -> true;
                case BUILTIN -> preset.isBuiltin();
                case CUSTOM -> !preset.isBuiltin();
            };
        }
    }

    private enum TagFilter {
        ALL("all"),
        PATTERN("pattern"),
        ANIMATION("animation"),
        TEXT("text"),
        COMMAND("command");

        private final Component label;

        TagFilter(String label) {
            this.label = Component.translatable(MENU + "tag." + label);
        }

        private TagFilter next() {
            return switch (this) {
                case ALL -> PATTERN;
                case PATTERN -> ANIMATION;
                case ANIMATION -> TEXT;
                case TEXT -> COMMAND;
                case COMMAND -> ALL;
            };
        }

        private boolean matches(CommandPreset preset) {
            return switch (this) {
                case ALL -> true;
                case PATTERN -> preset.isPatternTag();
                case ANIMATION -> preset.isAnimationTag();
                case TEXT -> preset.isTextTag();
                case COMMAND -> preset.isCommandTag();
            };
        }
    }
}

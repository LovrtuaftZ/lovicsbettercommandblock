package com.zhuhongming.bettercommandblock.preset;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.zhuhongming.bettercommandblock.client.StudioUi.*;

/** Search by translated name or registry ID. Only the current page creates ItemStacks. */
final class CommandIconScreen extends Screen {
    private record Entry(Identifier id, String display) {
        boolean matches(String text) {
            return id.toString().contains(text) || display.toLowerCase(Locale.ROOT).contains(text);
        }
    }

    private final Screen parent;
    private final String selected;
    private final Consumer<String> onSelected;
    private final List<Entry> entries;
    private List<Entry> filtered;
    private int x, y, w, h, columns, rows, offset;
    private Action up, down;
    private EditBox search;
    private String query = "";
    private Tile[] tiles;

    CommandIconScreen(Screen parent, String selected, Consumer<String> onSelected) {
        super(tr("icon"));
        this.parent = parent;
        this.selected = selected;
        this.onSelected = onSelected;
        entries = BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> "minecraft".equals(id.getNamespace()) && BuiltInRegistries.ITEM.getValue(id) != Items.AIR)
                .sorted(Comparator.comparing(Identifier::toString))
                .map(id -> new Entry(id, BuiltInRegistries.ITEM.getValue(id).getName(ItemStack.EMPTY).getString())).toList();
    }

    @Override
    protected void init() {
        w = Math.min(width - 10, 386);
        h = Math.min(height - 10, 314);
        x = (width - w) / 2;
        y = (height - h) / 2;
        columns = Math.max(1, (w - 24) / 22);
        rows = Math.max(1, (h - 93) / 22);
        int left = x + (w - columns * 22) / 2;
        addRenderableWidget(new Action(x + w - 26, y + 4, 18, 17, Component.literal("×"), this::onClose).flat());
        search = addRenderableWidget(field(font, x + 12, y + 33, w - 24, tr("search_icon"), query, 100));
        search.setHint(tr("search_icon"));
        search.setResponder(text -> {
            query = text;
            filter(0);
        });
        tiles = new Tile[columns * rows];
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = addRenderableWidget(new Tile(left + i % columns * 22, y + 58 + i / columns * 22, i));
        }
        up = addRenderableWidget(new Action(x + 12, y + h - 26, 26, 18, Component.literal("‹"), () -> show(offset - tiles.length)));
        down = addRenderableWidget(new Action(x + w - 38, y + h - 26, 26, 18, Component.literal("›"), () -> show(offset + tiles.length)));
        filter(offset);
    }

    @Override protected void setInitialFocus() { setFocused(search); }

    private void filter(int start) {
        String text = query.strip().toLowerCase(Locale.ROOT);
        filtered = text.isEmpty() ? entries : entries.stream().filter(e -> e.matches(text)).toList();
        show(start);
    }

    private void show(int start) {
        offset = Math.clamp(start, 0, Math.max(0, Math.ceilDiv(filtered.size(), columns) - rows) * columns);
        up.active = offset > 0;
        down.active = offset + tiles.length < filtered.size();
        for (int i = 0; i < tiles.length; i++) {
            tiles[i].reset(offset + i < filtered.size() ? filtered.get(offset + i) : null);
        }
    }

    private void choose(int i) {
        if (i >= filtered.size()) return;
        onSelected.accept(filtered.get(i).id.toString());
        onClose();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (dy == 0 || mx < x || my < y || mx >= x + w || my >= y + h) return false;
        show(offset + (dy > 0 ? -columns : columns));
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        panel(g, font, x, y, w, h, title, filtered.size() + " / " + entries.size());
        backdrop(g, search);
        String status = filtered.isEmpty() ? tr("no_matches").getString()
                : (offset + 1) + " – " + Math.min(offset + tiles.length, filtered.size()) + " / " + filtered.size();
        g.text(font, status, x + (w - font.width(status)) / 2, y + h - 21, MUTED, false);
        super.extractRenderState(g, mx, my, delta);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    private final class Tile extends Button {
        private ItemStack item;
        private boolean current;

        Tile(int x, int y, int index) {
            super(x, y, 20, 20, Component.empty(), b -> choose(offset + index), DEFAULT_NARRATION);
        }

        void reset(Entry entry) {
            visible = active = entry != null;
            if (entry == null) return;
            item = new ItemStack(BuiltInRegistries.ITEM.getValue(entry.id));
            current = selected.equals(entry.id.toString());
            setMessage(Component.literal(entry.display));
            setTooltip(Tooltip.create(Component.literal(entry.display + "\n" + entry.id)));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
            g.fill(getX(), getY(), getRight(), getBottom(), isHoveredOrFocused() ? HOVER : PANEL);
            if (current) g.fill(getX(), getBottom() - 1, getRight(), getBottom(), AQUA);
            g.fakeItem(item, getX() + 2, getY() + 2);
        }
    }
}

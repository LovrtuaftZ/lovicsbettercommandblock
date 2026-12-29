package com.zhuhongming.bettercommandblock.preset;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Flat client controls. No dependency on a resource pack or a second mod. */
final class PresetUi {
    static final int BASE = 0xFF0B121F, PANEL = 0xFF111C2B, FIELD = 0xFF080F1A;
    static final int EDGE = 0xFF29394E, HOVER = 0xFF263D52, BUTTON = 0xFF1B2A3E;
    static final int TEXT = 0xFFEBF2FC, MUTED = 0xFF9AAEC6, DIM = 0xFF70859F;
    static final int AQUA = 0xFF65EBD3, SKY = 0xFF8FB7FF, PURPLE = 0xFFAE9FFF;

    private PresetUi() {}

    static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }

    static void backdrop(GuiGraphics g, int w, int h) {
        g.fillGradient(0, 0, w, h, 0x58070E1D, 0xA0040A12);
    }

    static void panel(GuiGraphics g, Font font, int x, int y, int w, int h, Component title, String count) {
        g.fill(x - 3, y + 2, x + w + 3, y + h + 4, 0x4203070E);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, EDGE);
        g.fill(x, y, x + w, y + h, BASE);
        g.fill(x, y, x + w, y + 25, PANEL);
        g.fill(x, y + 25, x + w, y + 26, EDGE);
        g.fill(x + 13, y + 7, x + 15, y + 18, AQUA);
        g.fill(x + 17, y + 10, x + 19, y + 18, SKY);
        g.fill(x + 21, y + 5, x + 23, y + 18, PURPLE);
        g.drawString(font, fit(font, title.getString(), w - font.width(count) - 72), x + 30, y + 8, TEXT, false);
        g.drawString(font, count, x + w - 32 - font.width(count), y + 8, MUTED, false);
    }

    static void footer(GuiGraphics g, Font font, int x, int y, int w, Component hint) {
        g.fill(x, y, x + w, y + 20, PANEL);
        g.fill(x, y, x + w, y + 1, EDGE);
        g.fill(x + 14, y + 9, x + 18, y + 13, AQUA);
        g.drawString(font, fit(font, hint.getString(), w - 38), x + 24, y + 6, MUTED, false);
    }

    static ItemStack icon(String name) {
        var id = ResourceLocation.tryParse(name);
        return id == null ? ItemStack.EMPTY
                : BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    static void row(GuiGraphics g, Font font, Button button, int color, ResourceLocation thumbnail,
            ItemStack item, Component source, int sourceColor) {
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        boolean hover = hot(button);
        if (hover) {
            g.fill(x, y, x + w, y + h, 0xFF18364C);
            g.fill(x, y, x + 2, y + h, AQUA);
        }
        int tx = x + 5, ty = y + (h - 16) / 2;
        if (thumbnail != null) {
            g.blit(thumbnail, tx, ty, 0, 0, 16, 16, 16, 16);
        } else if (!item.isEmpty()) {
            g.renderFakeItem(item, tx, ty);
        } else {
            g.fill(tx + 2, ty + 2, tx + 14, ty + 14, BUTTON);
            g.fill(tx + 6, ty + 6, tx + 10, ty + 10, color);
        }
        int labelX = x + w - font.width(source) - 7;
        g.drawString(font, fit(font, button.getMessage().getString(), labelX - x - 34),
                x + 27, y + 6, hover ? TEXT : color, false);
        g.drawString(font, source, labelX, y + 6, sourceColor, false);
    }

    private static boolean hot(Button widget) {
        return widget.active && (widget.isHovered()
                || (widget.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()));
    }

    static final class Search extends EditBox {
        Search(Font font, int x, int y, int w, Component caption, Component hint) {
            super(font, x + 5, y + 5, w - 10, 12, caption);
            setBordered(false);
            setMaxLength(96);
            setTextColor(TEXT);
            setHint(Component.literal(fit(font, caption.getString(), w - 12)));
            setTooltip(Tooltip.create(hint));
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX() - 5, y = getY() - 5;
            g.fill(x, y, x + width + 10, y + 18, FIELD);
            g.fill(x, y + 17, x + width + 10, y + 18, isFocused() ? AQUA : EDGE);
            super.renderWidget(g, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean isMouseOver(double x, double y) {
            return visible && active && x >= getX() - 5 && x < getX() + width + 5
                    && y >= getY() - 5 && y < getY() + 13;
        }

        @Override
        public boolean mouseClicked(double x, double y, int button) {
            if (button == 1 && isMouseOver(x, y)) {
                setValue("");
                return true;
            }
            return super.mouseClicked(x, y, button);
        }
    }

    static final class Action extends Button {
        private boolean primary;
        private BooleanSupplier selected;

        Action(int x, int y, int w, int h, Component message, OnPress onPress) {
            super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
        }

        Action primary() { primary = true; return this; }
        Action tab(BooleanSupplier active) { selected = active; return this; }
        Action hint(Component hint) { setTooltip(Tooltip.create(hint)); return this; }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            boolean hover = hot(this);
            boolean on = selected != null && selected.getAsBoolean();
            int bg = primary && active ? (hover ? 0xFFA5FFF0 : AQUA)
                    : hover ? HOVER : on ? 0xFF153E41 : selected == null ? BUTTON : 0;
            int fg = !active ? DIM : primary ? 0xFF0D252A : on ? AQUA : selected == null || hover ? TEXT : MUTED;
            if (bg != 0) g.fill(getX(), getY(), getX() + width, getY() + height, bg);
            if (on) g.fill(getX(), getY() + height - 1, getX() + width, getY() + height, AQUA);
            String label = fit(font, getMessage().getString(), width - 5);
            g.drawString(font, label, getX() + (width - font.width(label)) / 2, getY() + (height - 8) / 2, fg, false);
        }
    }
}

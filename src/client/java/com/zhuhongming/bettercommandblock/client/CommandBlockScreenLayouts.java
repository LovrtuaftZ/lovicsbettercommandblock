package com.zhuhongming.bettercommandblock.client;

import com.zhuhongming.bettercommandblock.mixin.ScreenAccessor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.CommandBlockEntity;

/** Layout and paint shared by placed blocks, hand-held blocks and command minecarts. */
public final class CommandBlockScreenLayouts {
    private CommandBlockScreenLayouts() {}

    public static final int BASE = 0xff0b121f;
    public static final int PANEL = 0xff111c2b;
    public static final int FIELD = 0xff080f1a;
    public static final int EDGE = 0xff29394e;
    public static final int TEXT = 0xffebf2fc;
    public static final int MUTED = 0xff9aaec6;
    public static final int AQUA = 0xff65ebd3;
    public static final int HOVER = 0xff263d52;
    public static final int ACTIVE = 0xff153e41;
    public static final int BUTTON = 0xff1b2a3e;
    public static final int DISABLED = 0xff70859f;
    public static final int GAP = 4;

    /** The screen's pending choices may differ from those on the block entity. */
    public interface ModeSource {
        CommandBlockEntity.Mode bettercommandblock$getEditedMode();
        boolean bettercommandblock$isEditedConditional();
        boolean bettercommandblock$isEditedAutomatic();
    }

    public record Layout(int x, int y, int width, int height, boolean modes) {
        public int left() { return x + (width < 400 ? 7 : 10); }
        public int right() { return x + width - (left() - x); }
        public int inner() { return right() - left(); }
        public int actionWidth() { return Math.min(72, Math.max(44, inner() / 7)); }
        public int nameX() { return left() + (inner() >= 406 ? 136 : 46); }
        public int tabY() { return y + 29; }
        public int columnX(int column) { return left() + (inner() + GAP) * column / 3; }
        public int columnWidth(int column) { return columnX(column + 1) - columnX(column) - GAP; }
        public int editorY() { return tabY() + 38; }
        public int editorHeight() { return Math.max(27, (paneBottom() - editorY() - 32) * 54 / 100); }
        public int paneY() { return editorY() + editorHeight() + 32; }
        public int paneBottom() { return modes ? modeY() - 6 : y + height - 7; }
        public int paneHeight() { return Math.max(18, paneBottom() - paneY()); }
        public int modeY() { return y + height - 26; }
    }

    public static Layout measure(int screenWidth, int screenHeight, boolean modes) {
        int w = Math.min(610, screenWidth - (screenWidth < 420 ? 8 : 24));
        int h = Math.min(368, screenHeight - (screenHeight < 300 ? 8 : 20));
        return new Layout((screenWidth - w) / 2, (screenHeight - h) / 2, w, h, modes);
    }

    public static void relayoutModeButtons(
            ScreenAccessor accessor,
            CycleButton<CommandBlockEntity.Mode> modeButton,
            CycleButton<Boolean> conditionalButton,
            CycleButton<Boolean> autoexecButton) {
        Layout layout = measure(accessor.bettercommandblock$getWidth(), accessor.bettercommandblock$getHeight(), true);
        place(modeButton, layout.columnX(0), layout.modeY(), layout.columnWidth(0));
        place(conditionalButton, layout.columnX(1), layout.modeY(), layout.columnWidth(1));
        place(autoexecButton, layout.columnX(2), layout.modeY(), layout.columnWidth(2));
    }

    public static void place(AbstractWidget widget, int x, int y, int width) {
        widget.setX(x);
        widget.setY(y);
        widget.setWidth(width);
    }

    public static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        int available = width - font.width("…");
        return available > 0 ? font.plainSubstrByWidth(text, available) + "…" : "";
    }

    public static void frame(GuiGraphics g, Font font, Layout l, boolean withName) {
        int x = l.x(), y = l.y(), right = x + l.width(), bottom = y + l.height();
        g.fill(x - 3, y + 2, right + 3, bottom + 4, 0x4203070e);
        g.fill(x - 1, y - 1, right + 1, bottom + 1, EDGE);
        g.fill(x, y, right, bottom, BASE);
        g.fill(x, y, right, y + 27, PANEL);
        g.fill(x, y + 26, right, y + 27, EDGE);
        if (l.modes()) {
            g.fill(x, l.modeY() - 4, right, bottom, PANEL);
            g.fill(x, l.modeY() - 4, right, l.modeY() - 3, EDGE);
        }
        int left = l.left();
        g.fill(left + 2, y + 7, left + 4, y + 18, AQUA);
        g.fill(left + 6, y + 10, left + 8, y + 18, 0xff8fb7ff);
        g.fill(left + 10, y + 5, left + 12, y + 18, 0xffae9fff);
        g.drawString(font, "BCB", left + 19, y + 9, TEXT, false);
        int titleEnd = withName ? l.nameX() - 5 : l.right() - 2 * l.actionWidth() - 14;
        if (titleEnd > left + 85) {
            String title = Component.translatable(l.modes() ? "block.minecraft.command_block"
                    : "item.minecraft.command_block_minecart").getString();
            g.drawString(font, fit(font, title, titleEnd - left - 47), left + 47, y + 9, AQUA, false);
        }
    }

    public enum Kind { NORMAL, MODE, PRIMARY, TAB, SELECTED }

    public static void button(GuiGraphics g, Font font, AbstractWidget button, int mouseX, int mouseY, Kind kind) {
        if (!button.visible) return;
        boolean hovered = button.active && (button.isMouseOver(mouseX, mouseY)
                || (button.isFocused() && net.minecraft.client.Minecraft.getInstance().getLastInputType().isKeyboard()));
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        int background = hovered ? HOVER : kind == Kind.TAB ? BASE : BUTTON;
        int color = kind == Kind.MODE ? AQUA : kind == Kind.TAB && !hovered ? MUTED : TEXT;
        if (!button.active) {
            background = PANEL;
            color = DISABLED;
        } else if (kind == Kind.PRIMARY) {
            background = hovered ? 0xffa5fff0 : AQUA;
            color = 0xff0d252a;
        } else if (kind == Kind.SELECTED) {
            background = ACTIVE;
            color = AQUA;
        }
        g.fill(x, y, x + w, y + h, background);
        if (kind == Kind.SELECTED) g.fill(x, y + h - 1, x + w, y + h, AQUA);
        String caption = fit(font, button.getMessage().getString(), w - 6);
        g.drawString(font, caption, x + (w - font.width(caption)) / 2, y + (h - font.lineHeight + 1) / 2, color, false);
    }
}

package com.zhuhongming.bettercommandblock.client;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public final class StudioUi {
    public static final int BASE = 0xff0b121f, PANEL = 0xff111c2b, FIELD = 0xff080f1a, EDGE = 0xff29394e;
    public static final int TEXT = 0xffebf2fc, MUTED = 0xff9aaec6, DIM = 0xff70859f, AQUA = 0xff65ebd3;
    public static final int ORANGE = 0xffffb873, ERROR = 0xffff8f92, HOVER = 0xff263d52;

    private StudioUi() {}

    public static Component tr(String key, Object... args) {
        return Component.translatable("screen.lovicsbettercommandblock." + key, args);
    }

    public static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }

    public static void panel(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, Component title, String note) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, EDGE);
        g.fill(x, y, x + w, y + h, BASE);
        g.fill(x, y, x + w, y + 25, PANEL);
        g.fill(x, y + 25, x + w, y + 26, EDGE);
        g.fill(x + 9, y + 7, x + 11, y + 19, AQUA);
        g.fill(x + 13, y + 10, x + 15, y + 19, 0xff73b8ff);
        g.fill(x + 17, y + 5, x + 19, y + 19, 0xffad9aff);
        int right = x + w - 32;
        g.text(font, fit(font, title.getString(), w - 62 - font.width(note)), x + 25, y + 9, TEXT, false);
        g.text(font, note, right - font.width(note), y + 9, MUTED, false);
    }

    public static EditBox field(Font font, int x, int y, int width, Component title, String value, int limit) {
        EditBox box = new EditBox(font, x + 4, y + 4, width - 8, 12, title);
        box.setBordered(false);
        box.setTextShadow(false);
        box.setMaxLength(limit);
        box.setTextColor(TEXT);
        box.setTextColorUneditable(DIM);
        box.setValue(value);
        box.moveCursorToStart(false);
        return box;
    }

    public static void backdrop(GuiGraphicsExtractor g, EditBox box) {
        int x = box.getX() - 4, y = box.getY() - 4;
        g.fill(x, y, box.getRight() + 4, y + 17, FIELD);
        g.fill(x, y + 16, box.getRight() + 4, y + 17, box.isFocused() ? AQUA : EDGE);
    }

    public static final class Action extends Button {
        private BooleanSupplier selected = () -> false;
        private boolean primary, flat;

        public Action(int x, int y, int w, int h, Component text, Runnable run) {
            super(x, y, w, h, text, btn -> run.run(), DEFAULT_NARRATION);
        }

        public Action hint(Component hint) { setTooltip(Tooltip.create(hint)); return this; }
        public Action flat() { flat = true; return this; }
        public Action primary() { primary = true; return this; }
        public Action selected(BooleanSupplier test) { selected = test; return this; }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
            Minecraft mc = Minecraft.getInstance();
            Font font = mc.font;
            boolean hover = active && (isHovered() || (isFocused() && mc.getLastInputType().isKeyboard()));
            boolean on = selected.getAsBoolean();
            int bg = primary && active ? (hover ? 0xffa5fff0 : AQUA)
                    : hover ? HOVER : on ? 0xff153e41 : flat ? 0 : 0xff1b2a3e;
            int fg = !active ? DIM : primary ? 0xff0d252a : on ? AQUA : hover ? TEXT : flat ? MUTED : TEXT;
            if (bg != 0) g.fill(getX(), getY(), getRight(), getBottom(), bg);
            if (on && flat) g.fill(getX(), getBottom() - 1, getRight(), getBottom(), AQUA);
            String text = fit(font, getMessage().getString(), getWidth() - 4);
            g.text(font, text, getX() + (getWidth() - font.width(text)) / 2, getY() + (getHeight() - 8) / 2, fg, false);
        }
    }
}

package com.zhuhongming.bettercommandblock.preset;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import static com.zhuhongming.bettercommandblock.client.StudioUi.*;

/** Expanded draft editor. Returns the draft, cursor and undo stack without saving to the server. */
public final class CommandFocusScreen extends Screen {
    private final Screen parent;
    private final CommandTextArea source;
    private CommandTextArea input;
    private int x, y, w, h, panelX, panelY, panelW, offset;
    private Action[] rows;
    private String query;
    private int cursor, delay;
    private boolean refocus;
    private List<Suggestion> results = List.of();
    private CompletableFuture<Suggestions> pending;

    public CommandFocusScreen(Screen parent, CommandTextArea source) {
        super(tr("focus_title"));
        this.parent = parent;
        this.source = source;
    }

    @Override
    protected void init() {
        w = Math.min(width - 10, 740);
        h = Math.min(height - 10, 435);
        x = (width - w) / 2;
        y = (height - h) / 2;
        boolean narrow = w < 420;
        panelW = narrow ? w - 24 : Math.min(182, w / 3);
        panelX = x + w - 12 - panelW;
        panelY = narrow ? y + h - Math.min(115, h / 3 + 24) : y + 33;
        rows = new Action[Math.max(1, (y + h - 48 - panelY) / 19)];
        addRenderableWidget(new Action(x + w - 26, y + 4, 18, 17, Component.literal("×"), this::onClose).flat());
        addRenderableWidget(new Action(x + w - 81, y + h - 26, 69, 18, tr("back"), this::onClose).primary());
        var previous = input == null ? source : input;
        input = addRenderableWidget(new CommandTextArea(minecraft, font, x + 12, y + 33,
                narrow ? w - 29 : w - panelW - 40, narrow ? panelY - y - 40 : h - 67, tr("placeholder"), tr("command")));
        input.setCharacterLimit(Math.max(32500, previous.getValue().length()));
        input.copyStateFrom(previous);
        for (int i = 0; i < rows.length; i++) {
            int index = i;
            rows[i] = addRenderableWidget(new Action(panelX, panelY + 14 + 19 * i, panelW, 17,
                    Component.empty(), () -> choose(index)));
        }
        invalidate();
    }

    @Override protected void setInitialFocus() { setFocused(input); }

    private void invalidate() {
        query = input.getValue();
        cursor = input.cursor();
        delay = 2;
        pending = null;
        results = List.of();
        refresh(0);
    }

    private boolean changed() { return cursor != input.cursor() || !query.equals(input.getValue()); }

    @Override
    public void tick() {
        input.tick();
        if (refocus) {
            setFocused(input);
            refocus = false;
        }
        if (changed()) invalidate();
        if (delay > 0 && --delay == 0) pending = input.suggestionsAtCursor();
        if (pending != null && pending.isDone()) {
            results = pending.isCompletedExceptionally() ? List.of() : pending.join().getList();
            pending = null;
            refresh(0);
        }
    }

    private void refresh(int start) {
        offset = Math.clamp(start, 0, Math.max(0, results.size() - rows.length));
        for (int i = 0; i < rows.length; i++) {
            Action row = rows[i];
            row.active = row.visible = offset + i < results.size();
            if (row.visible) {
                Suggestion choice = results.get(offset + i);
                String text = choice.getText();
                row.setMessage(Component.literal(text));
                row.setTooltip(Tooltip.create(Component.literal(choice.getTooltip() == null
                        ? text : text + "\n" + choice.getTooltip().getString())));
            }
        }
    }

    private void choose(int row) {
        if (!changed() && offset + row < results.size()) {
            input.choose(results.get(offset + row));
            refocus = true;
            invalidate();
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (dy != 0 && mx >= panelX && mx < panelX + panelW && my >= panelY && my < y + h - 32) {
            refresh(offset + (dy > 0 ? -1 : 1));
            return true;
        }
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_TAB && input.isFocused()) return input.keyPressed(event);
        if (event.hasControlDown() && event.key() == GLFW.GLFW_KEY_ENTER) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        panel(g, font, x, y, w, h, title, input.getValue().length() + " / 32500");
        g.text(font, tr("suggestions"), panelX, panelY + 1, MUTED, false);
        String count = pending != null || delay > 0 ? "…" : String.valueOf(results.size());
        g.text(font, count, panelX + panelW - font.width(count), panelY + 1, AQUA, false);
        if (results.isEmpty() && pending == null && delay == 0) {
            g.text(font, tr("no_matches"), panelX, panelY + 20, DIM, false);
        }
        String status = input.status().getString();
        g.text(font, fit(font, status.isBlank() ? tr("focus_help").getString() : status, w - 103),
                x + 12, y + h - 21, status.isBlank() ? MUTED : AQUA, false);
        super.extractRenderState(g, mx, my, delta);
    }

    @Override public void onClose() {
        source.copyStateFrom(input);
        minecraft.setScreen(parent);
    }

    @Override public boolean isPauseScreen() { return false; }
}

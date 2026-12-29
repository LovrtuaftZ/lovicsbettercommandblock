package com.zhuhongming.bettercommandblock.preset;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.ParsedArgument;
import com.zhuhongming.bettercommandblock.mixin.MultilineTextFieldAccessor;
import com.zhuhongming.bettercommandblock.mixin.MultilineTextFieldStringViewAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringUtil;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.zhuhongming.bettercommandblock.client.StudioUi;
import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.components.Whence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Better Command Block style multiline command editor.
 */
public final class CommandTextArea extends AbstractTextAreaWidget {
    private static final int CURSOR_INSERT_COLOR = StudioUi.AQUA;
    private static final int TEXT_COLOR = -2039584;
    private static final int PLACEHOLDER_TEXT_COLOR = StudioUi.DIM;
    private static final Style UNPARSED_STYLE = Style.EMPTY.withColor(ChatFormatting.RED);
    private static final Style LITERAL_STYLE = Style.EMPTY.withColor(ChatFormatting.GRAY);
    private static final List<Style> ARGUMENT_STYLES = List.of(
            Style.EMPTY.withColor(ChatFormatting.AQUA),
            Style.EMPTY.withColor(ChatFormatting.YELLOW),
            Style.EMPTY.withColor(ChatFormatting.GREEN),
            Style.EMPTY.withColor(ChatFormatting.LIGHT_PURPLE),
            Style.EMPTY.withColor(ChatFormatting.GOLD));

    private final Minecraft minecraft;
    private final Font font;
    private final Component placeholder;
    private final MultilineTextField textField;
    private final List<StyledRange> styledRanges = new ArrayList<>();

    private Consumer<String> valueListener = value -> {};
    private int frame;
    private int errorStart = Integer.MAX_VALUE;
    private ParseResults<ClientSuggestionProvider> parsed;
    private final ArrayDeque<Snapshot> undo = new ArrayDeque<>();
    private final ArrayDeque<Snapshot> redo = new ArrayDeque<>();
    private CompletableFuture<Suggestions> pending;
    private List<Suggestion> suggestions = List.of();
    private String query;
    private int suggestionIndex;
    private int requestCursor;
    private boolean backward;
    private Component status = Component.empty();
    private record Snapshot(String text, int cursor) {}

    public CommandTextArea(
            Minecraft minecraft,
            Font font,
            int x,
            int y,
            int width,
            int height,
            Component placeholder,
            Component narration) {
        super(x, y, width, height, narration, AbstractScrollArea.defaultSettings(5));
        this.minecraft = minecraft;
        this.font = font;
        this.placeholder = placeholder;
        this.textField = new MultilineTextField(font, width - this.totalInnerPadding());
        this.textField.setCursorListener(this::scrollToCursor);
        this.textField.setValueListener(value -> {
            this.refreshSyntaxState(value);
            this.valueListener.accept(value);
        });
    }

    public void tick() {
        ++this.frame;
        if (pending != null && pending.isDone()) {
            CompletableFuture<Suggestions> result = pending;
            pending = null;
            if (requestCursor != textField.cursor() || !query.equals(getValue()) || !isFocused()) {
                clearSuggestions();
                return;
            }
            if (!result.isCompletedExceptionally()) suggestions = result.join().getList();
            if (suggestions.isEmpty()) status = StudioUi.tr("no_matches");
            else {
                suggestionIndex = backward ? suggestions.size() - 1 : 0;
                applySuggestion();
            }
        }
    }

    public void setCharacterLimit(int limit) {
        this.textField.setCharacterLimit(limit);
    }

    public void setValueListener(Consumer<String> listener) {
        this.valueListener = listener;
    }

    public void setValue(String value) {
        clearSuggestions();
        this.textField.setValue(value);
        this.textField.seekCursorToPoint(0, 0);
    }

    public String getValue() {
        return this.textField.value();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.withinContentAreaPoint(event.x(), event.y()) && event.button() == 0) {
            clearSuggestions();
            this.setFocused(true);
            this.textField.setSelecting(false);
            this.seekCursorScreen(event.x(), event.y());
            if (doubleClick) this.textField.selectWordAtCursor();
            this.textField.setSelecting(false);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.withinContentAreaPoint(event.x(), event.y()) && event.button() == 0) {
            this.textField.setSelecting(true);
            this.seekCursorScreen(event.x(), event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            this.textField.setSelecting(false);
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!active || !isFocused()) return false;
        if (event.key() == GLFW.GLFW_KEY_TAB || event.hasControlDown() && event.key() == GLFW.GLFW_KEY_SPACE) {
            complete(event.hasShiftDown());
            return true;
        }
        clearSuggestions();
        if (event.hasControlDown() && (event.key() == GLFW.GLFW_KEY_Z || event.key() == GLFW.GLFW_KEY_Y)) {
            boolean reverse = event.key() == GLFW.GLFW_KEY_Y || event.hasShiftDown();
            var from = reverse ? redo : undo;
            if (!from.isEmpty()) {
                (reverse ? undo : redo).push(snapshot());
                restore(from.pop());
            }
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) return false;
        Snapshot before = snapshot();
        if (event.isPaste()) {
            String paste = minecraft.keyboardHandler.getClipboard().replace('\n', ' ').replace('\r', ' ');
            if (paste.length() + getValue().length() - textField.getSelectedText().length() > textField.characterLimit()) {
                status = StudioUi.tr("invalid_command");
                return true;
            }
            textField.insertText(paste);
            remember(before);
            return true;
        }
        boolean changed = this.textField.keyPressed(event);
        remember(before);
        return changed;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.active && this.visible && this.isFocused() && StringUtil.isAllowedChatCharacter(event.codepoint())) {
            clearSuggestions();
            Snapshot before = snapshot();
            if (Character.charCount(event.codepoint()) + before.text().length() - textField.getSelectedText().length()
                    > textField.characterLimit()) {
                status = StudioUi.tr("invalid_command");
                return true;
            }
            this.textField.insertText(Character.toString(event.codepoint()));
            remember(before);
            return true;
        }
        return false;
    }

    private Snapshot snapshot() { return new Snapshot(getValue(), textField.cursor()); }

    private void remember(Snapshot before) {
        if (before.text().equals(getValue())) return;
        redo.clear();
        if (undo.size() >= 64) undo.removeLast();
        undo.push(before);
    }

    private void restore(Snapshot snapshot) {
        textField.setSelecting(false);
        textField.setValue(snapshot.text());
        textField.seekCursor(Whence.ABSOLUTE, snapshot.cursor());
    }

    public Component status() { return status; }
    public int cursor() { return textField.cursor(); }

    public void copyStateFrom(CommandTextArea previous) {
        if (previous == null || previous == this) return;
        undo.clear();
        undo.addAll(previous.undo);
        redo.clear();
        redo.addAll(previous.redo);
        clearSuggestions();
        restore(previous.snapshot());
    }

    public CompletableFuture<Suggestions> suggestionsAtCursor() {
        if (minecraft.player == null || parsed == null || cursor() == 0 && getValue().startsWith("/")) {
            return Suggestions.empty();
        }
        return minecraft.player.connection.getCommands().getCompletionSuggestions(parsed, cursor());
    }

    public void choose(Suggestion selected) {
        clearSuggestions();
        Snapshot before = snapshot();
        String next = selected.apply(getValue());
        if (next.length() > textField.characterLimit()) {
            status = StudioUi.tr("invalid_command");
            return;
        }
        restore(new Snapshot(next, selected.getRange().getStart() + selected.getText().length()));
        remember(before);
    }

    private void clearSuggestions() {
        pending = null;
        suggestions = List.of();
        status = Component.empty();
    }

    private void complete(boolean reverse) {
        if (!suggestions.isEmpty()) {
            suggestionIndex = Math.floorMod(suggestionIndex + (reverse ? -1 : 1), suggestions.size());
            applySuggestion();
            return;
        }
        if (pending != null || minecraft.player == null || parsed == null) return;
        query = getValue();
        requestCursor = textField.cursor();
        if (requestCursor == 0 && query.startsWith("/")) return;
        backward = reverse;
        status = Component.literal("…");
        pending = suggestionsAtCursor();
        tick();
    }

    private void applySuggestion() {
        Suggestion selected = suggestions.get(suggestionIndex);
        String next = selected.apply(query);
        if (next.length() > textField.characterLimit()) {
            clearSuggestions();
            status = StudioUi.tr("invalid_command");
            return;
        }
        Snapshot before = snapshot();
        restore(new Snapshot(next, selected.getRange().getStart() + selected.getText().length()));
        remember(before);
        status = Component.literal((suggestionIndex + 1) + " / " + suggestions.size() + "   " + selected.getText());
    }

    @Override
    protected void extractBackground(GuiGraphicsExtractor g) {
        g.fill(getX(), getY(), getRight(), getBottom(), StudioUi.FIELD);
        g.fill(getX(), getBottom() - 1, getRight(), getBottom(), isFocused() ? StudioUi.AQUA : StudioUi.EDGE);
    }

    @Override
    protected void extractScrollbar(GuiGraphicsExtractor g, int mx, int my) {
        if (!scrollable()) return;
        int x = scrollBarX(), y = scrollBarY();
        g.fill(x, getY(), x + 3, getBottom(), StudioUi.EDGE);
        g.fill(x, y, x + 3, y + scrollerHeight(), StudioUi.AQUA);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        MultilineTextFieldAccessor accessor = this.fieldAccessor();
        String text = this.textField.value();
        if (text.isEmpty() && !this.isFocused()) {
            graphics.textWithWordWrap(
                    this.font,
                    this.placeholder,
                    this.getX() + this.innerPadding(),
                    this.getY() + this.innerPadding(),
                    this.getWidth() - this.totalInnerPadding(),
                    PLACEHOLDER_TEXT_COLOR);
            return;
        }

        int cursor = this.textField.cursor();
        boolean drawCursor = this.isFocused() && this.frame / 6 % 2 == 0;
        boolean cursorInText = cursor < text.length();
        int cursorX = 0;
        int cursorY = 0;
        int lineY = this.getY() + this.innerPadding();

        for (Object line : accessor.lovicbcb$getDisplayLines()) {
            boolean lineVisible = this.withinContentAreaTopBottom(lineY, lineY + 9);
            if (lineVisible) {
                int drawX = this.getX() + this.innerPadding();
                int lineStart = this.getLineBeginIndex(line);
                int lineEnd = this.getLineEndIndex(line);
                if (drawCursor && cursorInText && cursor >= lineStart && cursor <= lineEnd) {
                    drawX = this.drawStyledRange(graphics, text, lineStart, cursor, drawX, lineY);
                    cursorX = drawX - 1;
                    graphics.fill(cursorX, lineY - 1, cursorX + 1, lineY + 10, CURSOR_INSERT_COLOR);
                    drawX = this.drawStyledRange(graphics, text, cursor, lineEnd, drawX, lineY);
                    cursorY = lineY;
                } else {
                    drawX = this.drawStyledRange(graphics, text, lineStart, lineEnd, drawX, lineY);
                    cursorX = drawX - 1;
                    cursorY = lineY;
                }
            }
            lineY += 9;
        }

        if (drawCursor && !cursorInText && this.withinContentAreaTopBottom(cursorY, cursorY + 9)) {
            graphics.text(this.font, "_", cursorX, cursorY, CURSOR_INSERT_COLOR);
        }

        if (this.textField.hasSelection()) {
            int selectedBegin = Math.min(accessor.lovicbcb$getCursor(), accessor.lovicbcb$getSelectCursor());
            int selectedEnd = Math.max(accessor.lovicbcb$getCursor(), accessor.lovicbcb$getSelectCursor());
            int baseX = this.getX() + this.innerPadding();
            int y = this.getY() + this.innerPadding();
            for (Object line : accessor.lovicbcb$getDisplayLines()) {
                int lineBegin = this.getLineBeginIndex(line);
                int lineEnd = this.getLineEndIndex(line);
                if (selectedBegin > lineEnd) {
                    y += 9;
                    continue;
                }
                if (lineBegin > selectedEnd) {
                    break;
                }
                if (this.withinContentAreaTopBottom(y, y + 9)) {
                    int left = this.font.width(text.substring(lineBegin, Math.max(selectedBegin, lineBegin)));
                    int right = selectedEnd > lineEnd
                            ? this.getWidth() - this.innerPadding()
                            : this.font.width(text.substring(lineBegin, selectedEnd));
                    graphics.textHighlight(baseX + left, y, baseX + right, y + 9, false);
                }
                y += 9;
            }
        }
    }

    @Override
    protected int getInnerHeight() {
        return 9 * this.textField.getLineCount();
    }

    @Override
    protected boolean scrollable() {
        return (double) this.textField.getLineCount() > this.getDisplayableLineCount();
    }

    @Override
    protected double scrollRate() {
        return 4.5D;
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(
                NarratedElementType.TITLE,
                Component.translatable("gui.narrate.editBox", this.getMessage(), this.getValue()));
    }

    private void refreshSyntaxState(String command) {
        this.styledRanges.clear();
        this.errorStart = Integer.MAX_VALUE;
        this.parsed = null;
        if (this.minecraft.player == null || this.minecraft.player.connection == null) {
            return;
        }

        StringReader reader = new StringReader(command);
        if (reader.canRead() && reader.peek() == '/') {
            reader.skip();
        }

        CommandDispatcher<ClientSuggestionProvider> dispatcher = this.minecraft.player.connection.getCommands();
        this.parsed =
                dispatcher.parse(reader, this.minecraft.player.connection.getSuggestionsProvider());
        if (parsed.getReader().canRead()) errorStart = parsed.getReader().getCursor();

        int colorIndex = 0;
        for (ParsedArgument<ClientSuggestionProvider, ?> argument :
                parsed.getContext().getLastChild().getArguments().values()) {
            int start = Math.max(0, argument.getRange().getStart());
            int end = Math.min(command.length(), argument.getRange().getEnd());
            if (end > start) {
                Style style = ARGUMENT_STYLES.get(colorIndex++ % ARGUMENT_STYLES.size());
                this.styledRanges.add(new StyledRange(start, end, style));
            }
        }
    }

    private int drawStyledRange(GuiGraphicsExtractor graphics, String fullText, int rangeStart, int rangeEnd, int x, int y) {
        if (rangeEnd <= rangeStart) {
            return x;
        }
        int cursor = rangeStart;
        while (cursor < rangeEnd) {
            Style style = this.styleAt(cursor);
            int segmentEnd = cursor + 1;
            while (segmentEnd < rangeEnd && this.styleAt(segmentEnd).equals(style)) {
                segmentEnd++;
            }
            String segment = fullText.substring(cursor, segmentEnd);
            // TextColor contains RGB. GuiGraphicsExtractor requires explicit ARGB in 26.1.2.
            int color = style.getColor() != null ? 0xFF000000 | style.getColor().getValue() : TEXT_COLOR;
            graphics.text(this.font, segment, x, y, color, false);
            x += this.font.width(segment);
            cursor = segmentEnd;
        }
        return x;
    }

    private Style styleAt(int index) {
        if (index >= errorStart) {
            return UNPARSED_STYLE;
        }
        for (StyledRange range : this.styledRanges) {
            if (index >= range.start && index < range.end) {
                return range.style;
            }
        }
        return LITERAL_STYLE;
    }

    private void scrollToCursor() {
        MultilineTextFieldAccessor accessor = this.fieldAccessor();
        double scroll = this.scrollAmount();
        Object topLine = this.getLineViewObject((int) (scroll / 9.0D), accessor);
        if (this.textField.cursor() <= this.getLineBeginIndex(topLine)) {
            scroll = this.textField.getLineAtCursor() * 9.0D;
        } else {
            Object bottomLine = this.getLineViewObject((int) ((scroll + this.getHeight()) / 9.0D) - 1, accessor);
            if (this.textField.cursor() > this.getLineEndIndex(bottomLine)) {
                scroll = this.textField.getLineAtCursor() * 9.0D - this.getHeight() + 9 + this.totalInnerPadding();
            }
        }
        this.setScrollAmount(scroll);
    }

    private double getDisplayableLineCount() {
        return (double) (this.getHeight() - this.totalInnerPadding()) / 9.0D;
    }

    private void seekCursorScreen(double mouseX, double mouseY) {
        double x = mouseX - this.getX() - this.innerPadding();
        double y = mouseY - this.getY() - this.innerPadding() + this.scrollAmount();
        this.textField.seekCursorToPoint(x, y);
    }

    private boolean withinContentAreaPoint(double mouseX, double mouseY) {
        return mouseX >= this.getInnerLeft()
                && mouseX < this.getInnerLeft() + this.getWidth() - this.totalInnerPadding()
                && mouseY >= this.getInnerTop()
                && mouseY < this.getInnerTop() + this.getHeight() - this.totalInnerPadding();
    }

    private Object getLineViewObject(int lineIndex, MultilineTextFieldAccessor accessor) {
        List<?> lines = accessor.lovicbcb$getDisplayLines();
        if (lines.isEmpty()) {
            throw new IllegalStateException("displayLines is empty");
        }
        int clamped = Math.max(0, Math.min(lineIndex, lines.size() - 1));
        return lines.get(clamped);
    }

    private int getLineBeginIndex(Object lineView) {
        return ((MultilineTextFieldStringViewAccessor) lineView).lovicbcb$beginIndex();
    }

    private int getLineEndIndex(Object lineView) {
        return ((MultilineTextFieldStringViewAccessor) lineView).lovicbcb$endIndex();
    }

    private MultilineTextFieldAccessor fieldAccessor() {
        return (MultilineTextFieldAccessor) (Object) this.textField;
    }

    private record StyledRange(int start, int end, Style style) {}
}

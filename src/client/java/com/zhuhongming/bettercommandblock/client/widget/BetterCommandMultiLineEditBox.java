package com.zhuhongming.bettercommandblock.client.widget;

import com.zhuhongming.bettercommandblock.mixin.MultilineTextFieldAccessor;
import com.zhuhongming.bettercommandblock.preset.CommandPreset;
import com.zhuhongming.bettercommandblock.mixin.MultilineTextFieldStringViewAccessor;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.ParsedArgument;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import static com.zhuhongming.bettercommandblock.client.CommandBlockScreenLayouts.*;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractScrollWidget;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

public class BetterCommandMultiLineEditBox extends AbstractScrollWidget {
    private static final Style UNPARSED_STYLE = Style.EMPTY.withColor(0xff8794);
    private static final Style LITERAL_STYLE = Style.EMPTY.withColor(TEXT & 0xffffff);
    private static final List<Style> ARGUMENT_STYLES = List.of(
            Style.EMPTY.withColor(AQUA & 0xffffff),
            Style.EMPTY.withColor(0xffca86),
            Style.EMPTY.withColor(0x8ebcff),
            Style.EMPTY.withColor(0xc7a3ff),
            Style.EMPTY.withColor(0x90e39e));

    private final Minecraft minecraft;
    private final Font font;
    private final Component placeholder;
    private final MultilineTextField textField;
    private final List<StyledRange> styledRanges = new ArrayList<>();

    private Consumer<String> valueListener = value -> {};
    private final CommandTextUndoHistory undoHistory = new CommandTextUndoHistory();
    private final boolean singleLine;
    private int horizontalScroll;
    private int frame;
    private boolean hasError;
    private boolean invalidCommand;
    private boolean restoringSnapshot;
    private boolean suppressUndoRecording;

    public BetterCommandMultiLineEditBox(
            Minecraft minecraft,
            Font font,
            int x,
            int y,
            int width,
            int height,
            Component placeholder,
            Component narration) {
        this(minecraft, font, x, y, width, height, placeholder, narration, false);
    }

    protected BetterCommandMultiLineEditBox(
            Minecraft minecraft, Font font, int x, int y, int width, int height,
            Component placeholder, Component narration, boolean singleLine) {
        super(x, y, width, height, narration);
        this.singleLine = singleLine;
        this.minecraft = minecraft;
        this.font = font;
        this.placeholder = placeholder;
        // Name fields are limited to 128 characters and scroll horizontally.
        this.textField = new MultilineTextField(font, singleLine ? 8192 : width - this.totalInnerPadding());
        this.textField.setCursorListener(this::scrollToCursor);
        this.textField.setValueListener(value -> {
            this.refreshSyntaxState(value);
            this.valueListener.accept(value);
        });
    }

    public void setCharacterLimit(int limit) {
        this.textField.setCharacterLimit(limit);
    }

    public void setValueListener(Consumer<String> listener) {
        this.valueListener = listener;
    }

    public void setValue(String value) {
        this.textField.setValue(this.singleLine ? this.oneLine(value) : value);
    }

    /** 由同步逻辑写入时调用，不记入撤销栈。 */
    public void setValueFromSync(String value) {
        this.suppressUndoRecording = true;
        try {
            this.setValue(value);
        } finally {
            this.suppressUndoRecording = false;
        }
    }

    /** 打开界面或外部整体替换文本后，将当前内容设为撤销基线。 */
    public void resetUndoBaseline() {
        this.undoHistory.resetBaseline();
    }

    /** 补全 / 同步写入前保存当前内容，便于 Ctrl+Z 撤回。 */
    public void recordUndoBeforeExternalChange() {
        this.recordUndoSnapshot();
    }

    public String getValue() {
        return this.textField.value();
    }

    public int getCursorPosition() {
        return this.fieldAccessor().bettercommandblock$getCursor();
    }

    public void setCursorPosition(int cursor) {
        MultilineTextFieldAccessor accessor = this.fieldAccessor();
        int length = this.textField.value().length();
        int clamped = Math.max(0, Math.min(cursor, length));
        accessor.bettercommandblock$setCursor(clamped);
        accessor.bettercommandblock$setSelectCursor(clamped);
        this.scrollToCursor();
    }

    public int getSuggestionAnchorY() {
        int cursorLine = Math.max(0, this.textField.getLineAtCursor());
        int lineTop = this.getY() + this.innerPadding() + cursorLine * 9 - (int) this.scrollAmount();
        int minY = this.getY() + this.innerPadding() + 10;
        int maxY = this.getY() + this.height - 12;
        return Math.max(minY, Math.min(lineTop + 12, maxY));
    }

    public void tick() {
        ++this.frame;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.withinContentAreaPoint(mouseX, mouseY) && button == 0) {
            this.setFocused(true);
            // Single click should only move caret, not create selection.
            this.textField.setSelecting(false);
            this.seekCursorScreen(mouseX, mouseY);
            this.textField.setSelecting(false);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.withinContentAreaPoint(mouseX, mouseY) && button == 0) {
            // Selection range is created only while dragging with mouse held.
            this.textField.setSelecting(true);
            this.seekCursorScreen(mouseX, mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.textField.setSelecting(false);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.handleUndoRedo(keyCode)) {
            return true;
        }
        if (this.shouldRecordUndoBeforeKey(keyCode)) {
            this.recordUndoSnapshot();
        }
        if (Screen.isPaste(keyCode)) {
            this.pasteText(this.minecraft.keyboardHandler.getClipboard());
            return true;
        }
        return this.textField.keyPressed(keyCode);
    }

    private void pasteText(String clipboard) {
        // Vanilla truncates the insertion before subtracting the selected text.
        // Replace the selection first, so Ctrl+A followed by paste keeps the full draft.
        String text = this.singleLine ? this.oneLine(clipboard)
                : clipboard.replace("\r\n", "\n").replace('\r', '\n');
        String inserted = SharedConstants.filterText(text, !this.singleLine);
        int cursor = this.getCursorPosition();
        int anchor = this.fieldAccessor().bettercommandblock$getSelectCursor();
        int start = Math.min(cursor, anchor);
        int end = Math.max(cursor, anchor);
        String previous = this.getValue();
        int room = this.textField.characterLimit() - previous.length() + end - start;
        if (inserted.length() > room) inserted = inserted.substring(0, room);
        this.setValue(previous.substring(0, start) + inserted + previous.substring(end));
        this.setCursorPosition(start + inserted.length());
    }

    public boolean invalidCommand() {
        return this.invalidCommand;
    }

    private String oneLine(String value) {
        return value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ');
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.visible && this.isFocused() && SharedConstants.isAllowedChatCharacter(codePoint)) {
            this.recordUndoSnapshot();
            this.textField.insertText(Character.toString(codePoint));
            return true;
        }
        return false;
    }

    @Override
    protected void renderContents(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        MultilineTextFieldAccessor accessor = this.fieldAccessor();
        String text = this.textField.value();
        if (text.isEmpty() && !this.isFocused()) {
            String hint = fit(this.font, this.placeholder.getString(), this.width - this.totalInnerPadding());
            guiGraphics.drawString(this.font, hint,
                    this.getX() + this.innerPadding(), this.getY() + this.innerPadding(), MUTED, false);
            return;
        }

        int cursor = this.textField.cursor();
        boolean drawCursor = this.isFocused() && this.frame / 6 % 2 == 0;
        boolean cursorInText = cursor < text.length();
        int cursorX = 0;
        int cursorY = 0;
        int lineY = this.getY() + this.innerPadding();

        for (Object line : accessor.bettercommandblock$getDisplayLines()) {
            boolean lineVisible = this.withinContentAreaTopBottom(lineY, lineY + 9);
            if (lineVisible) {
                int drawX = this.getX() + this.innerPadding() - this.horizontalScroll;
                int lineStart = this.getLineBeginIndex(line);
                int lineEnd = this.getLineEndIndex(line);
                if (drawCursor && cursorInText && cursor >= lineStart && cursor <= lineEnd) {
                    drawX = this.drawStyledRange(guiGraphics, text, lineStart, cursor, drawX, lineY);
                    cursorX = drawX - 1;
                    guiGraphics.fill(cursorX, lineY - 1, cursorX + 1, lineY + 10, AQUA);
                    drawX = this.drawStyledRange(guiGraphics, text, cursor, lineEnd, drawX, lineY);
                    cursorY = lineY;
                } else {
                    drawX = this.drawStyledRange(guiGraphics, text, lineStart, lineEnd, drawX, lineY);
                    cursorX = drawX - 1;
                    cursorY = lineY;
                }
            }
            lineY += 9;
        }

        if (drawCursor && !cursorInText && this.withinContentAreaTopBottom(cursorY, cursorY + 9)) {
            guiGraphics.drawString(this.font, "_", cursorX, cursorY, AQUA, false);
        }

        if (this.textField.hasSelection()) {
            int selectedBegin = Math.min(accessor.bettercommandblock$getCursor(), accessor.bettercommandblock$getSelectCursor());
            int selectedEnd = Math.max(accessor.bettercommandblock$getCursor(), accessor.bettercommandblock$getSelectCursor());
            int baseX = this.getX() + this.innerPadding() - this.horizontalScroll;
            int y = this.getY() + this.innerPadding();
            for (Object line : accessor.bettercommandblock$getDisplayLines()) {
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
                    int right;
                    if (selectedEnd > lineEnd) {
                        right = this.width - this.innerPadding();
                    } else {
                        right = this.font.width(text.substring(lineBegin, selectedEnd));
                    }
                    guiGraphics.fill(baseX + left, y, baseX + right, y + 9, 0x604aafd5);
                }
                y += 9;
            }
        }
    }

    @Override
    protected void renderBackground(GuiGraphics g) {
        int x = this.getX(), y = this.getY();
        g.fill(x, y, x + this.width, y + this.height, FIELD);
        g.fill(x, y + this.height - 1, x + this.width, y + this.height, this.isFocused() ? AQUA : EDGE);
    }

    @Override
    protected void renderDecorations(GuiGraphics g) {
        // AbstractScrollWidget handles dragging in the gutter to the right.
        if (!this.scrollbarVisible()) return;
        int x = this.getX() + this.width + 1;
        int y = this.getY();
        int max = this.getMaxScrollAmount();
        int thumb = Math.min(this.height, Math.max(32, this.height * this.height / (this.height + max)));
        int top = y + (int) (this.scrollAmount() * (this.height - thumb) / Math.max(1, max));
        g.fill(x, y, x + 4, y + this.height, EDGE);
        g.fill(x, top, x + 4, top + thumb, MUTED);
    }

    @Override
    public int getInnerHeight() {
        return 9 * this.textField.getLineCount();
    }

    @Override
    protected boolean scrollbarVisible() {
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

    protected void refreshSyntaxState(String command) {
        this.styledRanges.clear();
        this.invalidCommand = !CommandPreset.validCommand(command);
        this.hasError = this.invalidCommand;
        if (this.invalidCommand || this.minecraft.player == null || this.minecraft.player.connection == null) {
            return;
        }

        StringReader reader = new StringReader(command);
        if (reader.canRead() && reader.peek() == '/') {
            reader.skip();
        }

        CommandDispatcher<SharedSuggestionProvider> dispatcher = this.minecraft.player.connection.getCommands();
        ParseResults<SharedSuggestionProvider> parsed =
                dispatcher.parse(reader, this.minecraft.player.connection.getSuggestionsProvider());
        if (parsed.getReader().canRead() || !parsed.getExceptions().isEmpty()) {
            this.hasError = true;
            return;
        }

        int colorIndex = 0;
        for (ParsedArgument<SharedSuggestionProvider, ?> argument :
                parsed.getContext().getLastChild().getArguments().values()) {
            int start = Math.max(0, argument.getRange().getStart());
            int end = Math.min(command.length(), argument.getRange().getEnd());
            if (end > start) {
                Style style = ARGUMENT_STYLES.get(colorIndex++ % ARGUMENT_STYLES.size());
                this.styledRanges.add(new StyledRange(start, end, style));
            }
        }
    }

    private int drawStyledRange(
            GuiGraphics guiGraphics, String fullText, int rangeStart, int rangeEnd, int x, int y) {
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
            int color = style.getColor() != null ? style.getColor().getValue() : TEXT;
            guiGraphics.drawString(this.font, segment, x, y, color, false);
            x += this.font.width(segment);
            cursor = segmentEnd;
        }
        return x;
    }

    private Style styleAt(int index) {
        if (this.hasError) {
            return UNPARSED_STYLE;
        }
        for (StyledRange range : this.styledRanges) {
            if (index >= range.start && index < range.end) {
                return range.style;
            }
        }
        return this.plainLiteralStyle();
    }

    protected Style plainLiteralStyle() {
        return LITERAL_STYLE;
    }

    private void scrollToCursor() {
        if (this.singleLine) {
            String value = this.textField.value();
            int cursor = Math.min(value.length(), this.textField.cursor());
            int edge = this.font.width(value.substring(0, cursor));
            int view = Math.max(1, this.width - this.totalInnerPadding() - 3);
            int max = Math.max(0, this.font.width(value) - view);
            this.horizontalScroll = Math.min(max, Math.max(edge - view, Math.min(edge, this.horizontalScroll)));
            return;
        }
        MultilineTextFieldAccessor accessor = this.fieldAccessor();
        double scroll = this.scrollAmount();
        Object topLine = this.getLineViewObject((int) (scroll / 9.0D), accessor);
        if (this.textField.cursor() <= this.getLineBeginIndex(topLine)) {
            scroll = this.textField.getLineAtCursor() * 9.0D;
        } else {
            Object bottomLine = this.getLineViewObject((int) ((scroll + this.height) / 9.0D) - 1, accessor);
            if (this.textField.cursor() > this.getLineEndIndex(bottomLine)) {
                scroll = this.textField.getLineAtCursor() * 9.0D - this.height + 9 + this.totalInnerPadding();
            }
        }
        this.setScrollAmount(scroll);
    }

    private double getDisplayableLineCount() {
        return (double) (this.height - this.totalInnerPadding()) / 9.0D;
    }

    private void seekCursorScreen(double mouseX, double mouseY) {
        double x = mouseX - this.getX() - this.innerPadding() + this.horizontalScroll;
        double y = mouseY - this.getY() - this.innerPadding() + this.scrollAmount();
        this.textField.seekCursorToPoint(x, y);
    }

    private Object getLineViewObject(int lineIndex, MultilineTextFieldAccessor accessor) {
        List<?> lines = accessor.bettercommandblock$getDisplayLines();
        if (lines.isEmpty()) {
            throw new IllegalStateException("displayLines is empty");
        }
        int clamped = Math.max(0, Math.min(lineIndex, lines.size() - 1));
        return lines.get(clamped);
    }

    private int getLineBeginIndex(Object lineView) {
        return ((MultilineTextFieldStringViewAccessor) lineView).bettercommandblock$beginIndex();
    }

    private int getLineEndIndex(Object lineView) {
        return ((MultilineTextFieldStringViewAccessor) lineView).bettercommandblock$endIndex();
    }

    private MultilineTextFieldAccessor fieldAccessor() {
        return (MultilineTextFieldAccessor) (Object) this.textField;
    }

    private CommandTextUndoHistory.Snapshot captureSnapshot() {
        MultilineTextFieldAccessor accessor = this.fieldAccessor();
        String text = this.textField.value();
        int length = text.length();
        int cursor = Math.max(0, Math.min(accessor.bettercommandblock$getCursor(), length));
        int selectCursor = Math.max(0, Math.min(accessor.bettercommandblock$getSelectCursor(), length));
        return new CommandTextUndoHistory.Snapshot(text, cursor, selectCursor);
    }

    private void recordUndoSnapshot() {
        if (this.restoringSnapshot || this.suppressUndoRecording) {
            return;
        }
        this.undoHistory.recordBeforeEdit(this.captureSnapshot());
    }

    private boolean handleUndoRedo(int keyCode) {
        if (!Screen.hasControlDown() || !this.isFocused()) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_Z && !Screen.hasShiftDown()) {
            return this.applyUndo();
        }
        if (keyCode == GLFW.GLFW_KEY_Y || (keyCode == GLFW.GLFW_KEY_Z && Screen.hasShiftDown())) {
            return this.applyRedo();
        }
        return false;
    }

    private boolean applyUndo() {
        CommandTextUndoHistory.Snapshot present = this.captureSnapshot();
        CommandTextUndoHistory.Snapshot target = this.undoHistory.undo(present);
        if (target == null) {
            return true;
        }
        this.applySnapshot(target);
        return true;
    }

    private boolean applyRedo() {
        CommandTextUndoHistory.Snapshot present = this.captureSnapshot();
        CommandTextUndoHistory.Snapshot target = this.undoHistory.redo(present);
        if (target == null) {
            return true;
        }
        this.applySnapshot(target);
        return true;
    }

    private void applySnapshot(CommandTextUndoHistory.Snapshot snapshot) {
        this.restoringSnapshot = true;
        this.undoHistory.setRecording(false);
        try {
            MultilineTextFieldAccessor accessor = this.fieldAccessor();
            this.textField.setValue(snapshot.text());
            int length = snapshot.text().length();
            accessor.bettercommandblock$setCursor(Math.max(0, Math.min(snapshot.cursor(), length)));
            accessor.bettercommandblock$setSelectCursor(
                    Math.max(0, Math.min(snapshot.selectCursor(), length)));
            this.refreshSyntaxState(snapshot.text());
            this.valueListener.accept(snapshot.text());
            this.scrollToCursor();
        } finally {
            this.undoHistory.setRecording(true);
            this.restoringSnapshot = false;
        }
    }

    private boolean shouldRecordUndoBeforeKey(int keyCode) {
        if (this.restoringSnapshot || this.suppressUndoRecording) {
            return false;
        }
        if (Screen.hasControlDown()) {
            return keyCode == GLFW.GLFW_KEY_V || keyCode == GLFW.GLFW_KEY_X;
        }
        return switch (keyCode) {
            case GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_ENTER -> true;
            default -> false;
        };
    }

    private record StyledRange(int start, int end, Style style) {}
}

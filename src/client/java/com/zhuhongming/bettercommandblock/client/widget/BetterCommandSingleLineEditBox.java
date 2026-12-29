package com.zhuhongming.bettercommandblock.client.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Single-line variant of {@link BetterCommandMultiLineEditBox} with the same visual style.
 */
public class BetterCommandSingleLineEditBox extends BetterCommandMultiLineEditBox {

    public BetterCommandSingleLineEditBox(
            Minecraft minecraft,
            Font font,
            int x,
            int y,
            int width,
            Component placeholder,
            Component narration) {
        super(minecraft, font, x, y, width, 18, placeholder, narration, true);
        this.setCharacterLimit(128);
    }

    @Override
    public int getInnerHeight() {
        return 9;
    }

    @Override
    protected boolean scrollbarVisible() {
        return false;
    }

    @Override
    protected void refreshSyntaxState(String command) {
        // Name field uses plain white text, not command syntax highlighting.
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (codePoint == '\n' || codePoint == '\r') {
            return false;
        }
        return super.charTyped(codePoint, modifiers);
    }
}

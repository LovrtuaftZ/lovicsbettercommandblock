package com.zhuhongming.bettercommandblock.mixin;

import java.util.List;
import net.minecraft.client.gui.components.MultilineTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultilineTextField.class)
public interface MultilineTextFieldAccessor {

    @Accessor("displayLines")
    List<?> lovicbcb$getDisplayLines();

    @Accessor("cursor")
    int lovicbcb$getCursor();

    @Accessor("selectCursor")
    int lovicbcb$getSelectCursor();
}

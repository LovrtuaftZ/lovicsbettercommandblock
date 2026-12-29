package com.zhuhongming.bettercommandblock.util;

import com.zhuhongming.bettercommandblock.api.CommandBlockEntityNameAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import org.jetbrains.annotations.Nullable;

/** Public updates never contain commands, output, execution settings or serialized text events. */
public final class CommandBlockNameSync {

    private CommandBlockNameSync() {}

    /** An unnamed block needs no NBT in an initial chunk. */
    public static CompoundTag chunkTag(@Nullable Component name) {
        return name == null ? new CompoundTag() : updateTag(name);
    }

    /** Empty tags become null in vanilla packets. Keep the key on explicit clears. */
    public static CompoundTag updateTag(@Nullable Component name) {
        CompoundTag tag = new CompoundTag();
        tag.putString(CommandBlockItemData.DISPLAY_NAME_KEY, name == null ? "" : name.getString());
        return tag;
    }

    /** The single string key identifies a delta. Full editor data also has Command and other fields. */
    public static boolean isNameOnly(@Nullable CompoundTag tag) {
        return tag != null && tag.size() == 1 && tag.contains(CommandBlockItemData.DISPLAY_NAME_KEY, Tag.TAG_STRING);
    }

    public static void apply(CommandBlockEntity entity, CompoundTag tag) {
        ((CommandBlockEntityNameAccessor) entity)
                .bettercommandblock$setStoredCustomName(CommandBlockItemData.parseBlockEntityDisplayName(tag));
    }
}

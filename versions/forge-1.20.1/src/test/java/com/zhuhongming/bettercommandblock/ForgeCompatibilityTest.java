package com.zhuhongming.bettercommandblock;

import com.zhuhongming.bettercommandblock.client.command.CommandArgumentSpan;
import com.zhuhongming.bettercommandblock.network.CommandPresetNetworking.GiveCommandPresetPacket;
import com.zhuhongming.bettercommandblock.network.SetCommandBlockCustomNamePacket;
import com.zhuhongming.bettercommandblock.preset.CommandPreset;
import com.zhuhongming.bettercommandblock.preset.CommandPresetManager;
import com.zhuhongming.bettercommandblock.preset.PresetExportHistory;
import com.zhuhongming.bettercommandblock.util.CommandBlockItemData;
import com.zhuhongming.bettercommandblock.util.CommandBlockNameSync;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

/** Exercises the actual Forge codecs, config paths and shared editor logic without opening a window. */
public final class ForgeCompatibilityTest {

    private ForgeCompatibilityTest() {}

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory(Path.of("").toAbsolutePath(), "bcb-forge-");
        FMLPaths.loadAbsolutePaths(root);
        checkPresets(root);
        checkPackets();
        checkNames();
        checkStorageAndSync();
        checkCompletion();
        System.out.println("BCB Forge compatibility passed: PVIC, packets, legacy names, token replacement");
    }

    private static void checkPresets(Path root) throws Exception {
        Path custom = CommandPresetManager.getCustomPresetDir();
        require(custom.equals(root.resolve("config/viccolor/custom")), "shared PVIC path");
        Path group = Files.createDirectories(custom.resolve("烟花"));
        Files.writeString(group.resolve("ring.pvic"), """
                {
                  "name":"星环", "command":"say 你好", "blockType":"chain",
                  "icon":"minecraft:firework_star", "tag":"command",
                  "conditional":true, "alwaysActive":true
                }
                """);
        Files.writeString(custom.resolve("ignored.json"), "{}");
        CommandPresetManager manager = CommandPresetManager.getInstance();
        manager.reloadAllPresets();
        manager.reloadAllPresets();
        require(manager.getCustomCount() == 1, "preset reload should be idempotent");
        CommandPreset preset = manager.findByName("星环").orElseThrow();
        require("烟花/ring".equals(preset.getFileStem()) && "say 你好".equals(preset.getCommand()), "nested UTF-8 preset");
        require(preset.isCommandTag() && preset.isConditional() && preset.isAlwaysActive(), "command block settings");
        require("星环".equals(preset.lookupKey()), "unique legacy name");
        Files.writeString(custom.resolve("ring.pvic"),
                Files.readString(group.resolve("ring.pvic")).replace("say 你好", "say 世界"));
        manager.reloadAllPresets();
        require(manager.findByName("星环").isEmpty(), "ambiguous names should never point to the first command");
        var matches = manager.getAllPresets().stream().filter(p -> "星环".equals(p.getName())).toList();
        require(matches.size() == 2, "both names remain visible");
        require(!matches.get(0).lookupKey().equals(matches.get(1).lookupKey()), "path-specific keys");
        for (CommandPreset item : matches) {
            require(item.lookupKey().length() <= 128, "wire key limit");
            require(item.equals(manager.findByName(item.lookupKey()).orElseThrow()), "same selected preset");
        }
        PresetExportHistory.saveLastDirectory(group);
        require(group.equals(PresetExportHistory.loadLastDirectory()), "export directory history");
    }

    private static void checkStorageAndSync() {
        require(CommandPreset.validCommand(""), "empty command clears the block");
        require(CommandPreset.validCommand("s".repeat(32_500)), "ASCII limit");
        require(!CommandPreset.validCommand("s".repeat(32_501)), "ASCII overflow");
        require(CommandPreset.validCommand("星".repeat(21_845)), "NBT byte limit");
        require(!CommandPreset.validCommand("星".repeat(21_846)), "NBT overflow");
        require(!CommandPreset.validCommand("say a\nsay b"), "single command only");
        require(CommandBlockNameSync.chunkTag(null).isEmpty(), "anonymous block needs no update fields");
        CompoundTag clear = CommandBlockNameSync.updateTag(null);
        require(CommandBlockNameSync.isNameOnly(clear) && CommandBlockItemData.parseBlockEntityDisplayName(clear) == null,
                "clear name without touching the command");
        CompoundTag name = CommandBlockNameSync.chunkTag(Component.literal("{星芒"));
        require(name.size() == 1 && "{星芒".equals(CommandBlockItemData.parseBlockEntityDisplayName(name).getString()),
                "public name is plain text");
        name.putString("Command", "time query gametime");
        name.putString("LastOutput", "private");
        require(!CommandBlockNameSync.isNameOnly(name), "full data must reach the editor");
        var bad = new CompoundTag();
        bad.putInt(CommandBlockItemData.DISPLAY_NAME_KEY, 1);
        require(!CommandBlockNameSync.isNameOnly(bad) && !CommandBlockNameSync.isNameOnly(null), "invalid delta");
    }

    private static void checkPackets() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var rename = new SetCommandBlockCustomNamePacket(new BlockPos(-12, 72, 25), "星芒");
            SetCommandBlockCustomNamePacket.encode(rename, buffer);
            require(rename.equals(SetCommandBlockCustomNamePacket.decode(buffer)), "rename round trip");
            var request = new GiveCommandPresetPacket("环".repeat(128));
            GiveCommandPresetPacket.encode(request, buffer);
            require(request.equals(GiveCommandPresetPacket.decode(buffer)), "preset round trip");
            require(!buffer.isReadable(), "packet boundaries");
        } finally {
            buffer.release();
        }
    }

    private static void checkNames() {
        CompoundTag tag = new CompoundTag();
        tag.putString("CustomName", Component.Serializer.toJson(Component.literal("旧名称")));
        require("旧名称".equals(CommandBlockItemData.parseCustomDisplayName(tag).getString()), "legacy Forge name");
        tag.putString("CustomName", "\"旧文本\"");
        require("旧文本".equals(CommandBlockItemData.parseCustomDisplayName(tag).getString()), "legacy JSON string");
        tag.putString("CustomName", "[{\"text\":\"旧\"},{\"text\":\"预设\"}]");
        require("旧预设".equals(CommandBlockItemData.parseCustomDisplayName(tag).getString()), "legacy JSON array");
        tag.putString("CustomName", "{未闭合");
        require("{未闭合".equals(CommandBlockItemData.parseCustomDisplayName(tag).getString()), "legacy literal");
        tag.putString("BCBDisplayName", "旧预设");
        require("旧预设".equals(CommandBlockItemData.parseCustomDisplayName(tag).getString()), "legacy BCB name");
        CommandBlockItemData.writeDisplayNameToTag(tag, Component.literal("新名称"));
        require("新名称".equals(CommandBlockItemData.parseCustomDisplayName(tag).getString()), "current name");
        require(!tag.contains("BCBDisplayName"), "obsolete key migrated");
        CommandBlockItemData.writeDisplayNameToTag(tag, Component.literal("{新名称"));
        require("{新名称".equals(CommandBlockItemData.parseCustomDisplayName(tag).getString()), "literal with brace");
    }

    private static void checkCompletion() {
        String input = "tp @e[name=\"My pet\",limit=1] ~ ~1 ~";
        CommandArgumentSpan.Range selector = CommandArgumentSpan.atCursor(input, input.indexOf("pet"));
        require(input.substring(selector.start(), selector.end()).equals("@e[name=\"My pet\",limit=1]"), "selector");
        CommandArgumentSpan.Range coords = CommandArgumentSpan.atCursor(input, input.indexOf("~1"));
        require(input.substring(coords.start(), coords.end()).equals("~ ~1 ~"), "coordinate triplet");
    }

    private static void require(boolean passed, String message) {
        if (!passed) {
            throw new AssertionError(message);
        }
    }
}

package com.zhuhongming.bettercommandblock.preset;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class CommandPresetTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    private static CommandPreset sample(String name) {
        return new CommandPreset(name, "tellraw @a {\"text\":\"星光 <✓>\"}", "chain",
                "minecraft:clock", false, "", "command", true, true);
    }

    @Test public void nestedRoundTripKeepsAllFields() throws Exception {
        Path root = temporary.getRoot().toPath();
        CommandPreset old = sample("星光");
        Path path = CommandPresets.writeNew(root.resolve("A/目录"), old);
        CommandPreset loaded = CommandPresetManager.readCustomPreset(root, path).orElseThrow();
        assertEquals("A/目录/星光", loaded.getFileStem());
        assertEquals(old.getCommand(), loaded.getCommand());
        assertEquals(old.getBlockType(), loaded.getBlockType());
        assertEquals(old.getIcon(), loaded.getIcon());
        assertTrue(loaded.isConditional());
        assertTrue(loaded.isAlwaysActive());
        assertTrue(loaded.isCommandTag());
        assertFalse(loaded.isBuiltin());
    }

    @Test public void neverOverwritesAndStaysInsideDirectory() throws Exception {
        Path root = temporary.getRoot().toPath();
        Path path = CommandPresets.writeNew(root, sample("../子目录\\name"));
        assertEquals(root, path.getParent());
        Files.writeString(path, "original");
        assertThrows(FileAlreadyExistsException.class, () -> CommandPresets.writeNew(root, sample("../子目录\\name")));
        assertEquals("original", Files.readString(path));
        for (String name : new String[]{"NUL", "prn.txt", ".", " ", "LPT3"}) {
            assertThrows(IllegalArgumentException.class, () -> CommandPresets.writeNew(root, sample(name)));
        }
    }

    @Test public void handlesMalformedAndOversizedInput() throws Exception {
        Path root = temporary.getRoot().toPath();
        Path path = root.resolve("invalid.pvic");
        for (String raw : new String[]{"{}", "null", "nope", " ".repeat(1_048_577)}) {
            Files.writeString(path, raw);
            assertTrue(CommandPresetManager.readCustomPreset(root, path).isEmpty());
        }
    }

    @Test public void checksCharacterAndModifiedUtfLimits() {
        assertTrue(CommandPresets.validCommand(""));
        assertTrue(CommandPresets.validCommand("a".repeat(32500)));
        assertFalse(CommandPresets.validCommand("a".repeat(32501)));
        assertTrue(CommandPresets.validCommand("星".repeat(21845)));
        assertFalse(CommandPresets.validCommand("星".repeat(21846)));
        assertFalse(CommandPresets.validCommand("say a\nsay b"));
    }

    @Test public void searchMatchesDisplayNameAndCommandIgnoringCaseAndPadding() {
        CommandPreset preset = sample("晨光 Glow");
        assertTrue(CommandPresets.matches(preset, "  "));
        assertTrue(CommandPresets.matches(preset, "晨光"));
        assertTrue(CommandPresets.matches(preset, "glow "));
        assertTrue(CommandPresets.matches(preset, " TELLRAW @a"));
        assertTrue(CommandPresets.matches(preset, "星光"));
        assertFalse(CommandPresets.matches(preset, "minecraft:clock"));
    }

    @Test public void handlesVicColorAliasesAndCyclesAllTags() {
        assertEquals("animation", new CommandPreset("a","b","repeat","c",false,"","animated",false,false).getCategoryTag());
        String tag = "command";
        for (String expected : new String[]{"pattern", "animation", "text", "command"}) {
            tag = CommandPreset.cycleExportTag(tag);
            assertEquals(expected, tag);
        }
    }
}

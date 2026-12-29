package com.zhuhongming.bettercommandblock.preset;

import static com.zhuhongming.bettercommandblock.client.StudioUi.tr;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;

/** Shared PVIC schema. An export is always a new file, never an implicit overwrite. */
public final class CommandPresets {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();

    private CommandPresets() {}

    public static List<CommandPreset> examples() {
        return List.of(
                new CommandPreset(tr("example.spark").getString(), "particle minecraft:end_rod ~ ~1 ~ 0.35 0.4 0.35 0.025 36",
                        "pulse", "minecraft:end_rod", true, "spark", "pattern", false, false),
                new CommandPreset(tr("example.title").getString(), "title @a actionbar \"Hello, Minecraft!\"",
                        "pulse", "minecraft:name_tag", true, "title", "text", false, false),
                new CommandPreset(tr("example.time").getString(), "time query gametime",
                        "pulse", "minecraft:clock", true, "time", "command", false, false));
    }

    public static boolean matches(CommandPreset preset, String query) {
        String key = query.strip().toLowerCase(Locale.ROOT);
        return key.isEmpty() || preset.getName().toLowerCase(Locale.ROOT).contains(key)
                || preset.getCommand().toLowerCase(Locale.ROOT).contains(key);
    }

    public static Path writeNew(Path directory, CommandPreset preset) throws IOException {
        if (!preset.isValid() || !validCommand(preset.getCommand())) {
            throw new IllegalArgumentException("Invalid command preset");
        }
        String stem = preset.getName().replaceAll("[\\x00-\\x1f<>:\"/\\\\|?*]", "_")
                .replaceAll("[. ]+$", "").strip();
        if (stem.isBlank() || stem.length() > 100 || stem.matches("(?i)(con|prn|aux|nul|com\\d|lpt\\d)(\\..*)?")) {
            throw new IllegalArgumentException("Invalid preset name");
        }
        CommandPresetManager.PresetFileData data = new CommandPresetManager.PresetFileData();
        data.name = preset.getName();
        data.command = preset.getCommand();
        data.blockType = preset.getBlockType();
        data.icon = preset.getIcon();
        data.tag = preset.getCategoryTag();
        data.conditional = preset.isConditional();
        data.alwaysActive = preset.isAlwaysActive();
        Files.createDirectories(directory);
        Path file = directory.resolve(stem + ".pvic");
        Files.writeString(file, GSON.toJson(data) + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        return file;
    }

    // Minecraft's NBT strings use modified UTF-8, including two bytes for NUL.
    public static boolean validCommand(String command) {
        if (command.length() > 32500 || command.contains("\n") || command.contains("\r")) return false;
        int bytes = 0;
        for (int i = 0; i < command.length(); i++) {
            char c = command.charAt(i);
            bytes += c >= 1 && c <= 0x7f ? 1 : c <= 0x7ff ? 2 : 3;
        }
        return bytes <= 65535;
    }
}

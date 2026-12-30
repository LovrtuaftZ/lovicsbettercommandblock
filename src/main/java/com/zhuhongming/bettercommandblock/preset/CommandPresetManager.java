package com.zhuhongming.bettercommandblock.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import com.zhuhongming.bettercommandblock.platform.PvicPaths;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import org.slf4j.Logger;

public final class CommandPresetManager {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final CommandPresetManager INSTANCE = new CommandPresetManager();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final List<CommandPreset> EXAMPLES = List.of(
            new CommandPreset("Spark shower", "particle minecraft:end_rod ~ ~1 ~ 0.35 0.4 0.35 0.025 36",
                    "pulse", "minecraft:end_rod", true, "spark", "pattern", false, false),
            new CommandPreset("Welcome message", "title @a actionbar \"Hello, Minecraft!\"",
                    "pulse", "minecraft:name_tag", true, "title", "text", false, false),
            new CommandPreset("Game time query", "time query gametime",
                    "pulse", "minecraft:clock", true, "time", "command", false, false));

    private final List<CommandPreset> customPresets = new ArrayList<>();

    private final Map<String, CommandPreset> customByKey = new HashMap<>();
    private final Set<String> ambiguous = new HashSet<>();

    private CommandPresetManager() {}

    public static CommandPresetManager getInstance() {
        return INSTANCE;
    }

    public synchronized void reloadAllPresets() {
        loadCustomPresets();
    }

    public synchronized void loadCustomPresets() {
        customPresets.clear();
        customByKey.clear();
        ambiguous.clear();
        Path customDir = getCustomPresetDir();
        try {
            Files.createDirectories(customDir);
        } catch (IOException exception) {
            LOGGER.error("Cannot create the preset folder ({})", exception.getClass().getSimpleName());
            return;
        }

        try (var pathStream = Files.walk(customDir)) {
            pathStream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".pvic"))
                    .sorted(Comparator.naturalOrder())
                    .forEach(path -> readCustomPreset(path).ifPresent(customPresets::add));
        } catch (IOException exception) {
            LOGGER.error("Cannot read presets ({})", exception.getClass().getSimpleName());
        }
        for (CommandPreset preset : customPresets) {
            customByKey.put(preset.fileKey(), preset);
            String name = preset.getName();
            if (name.startsWith("bettercommandblock:") || name.length() > 128) continue;
            if (customByKey.putIfAbsent(name, preset) != null) ambiguous.add(name);
        }
        // An ambiguous old stack should fail closed instead of placing an unrelated command.
        ambiguous.forEach(customByKey::remove);
    }

    public synchronized List<CommandPreset> getAllPresets() {
        List<CommandPreset> all = new ArrayList<>(EXAMPLES);
        all.addAll(customPresets);
        return List.copyOf(all);
    }

    public synchronized Optional<CommandPreset> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        for (CommandPreset example : EXAMPLES) {
            if (example.lookupKey().equals(name)) return Optional.of(example);
        }
        return Optional.ofNullable(customByKey.get(name));
    }

    synchronized String customKey(CommandPreset preset) {
        // Keep legacy keys for unique names, including stacks already stored in a world.
        String name = preset.getName();
        return name.length() > 128 || name.startsWith("bettercommandblock:") || ambiguous.contains(name)
                ? preset.fileKey() : name;
    }

    public synchronized int getCustomCount() {
        return customPresets.size();
    }

    private Optional<CommandPreset> readCustomPreset(Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            PresetFileData data = GSON.fromJson(reader, PresetFileData.class);
            if (data == null) {
                LOGGER.warn("Skipped an empty PVIC preset");
                return Optional.empty();
            }
            CommandPreset preset = new CommandPreset(
                    data.name,
                    data.command,
                    data.blockType,
                    data.icon,
                    false,
                    getCustomFileStem(path),
                    data.tag,
                    data.conditional,
                    data.alwaysActive);
            if (!preset.isValid()) {
                LOGGER.warn("Skipped an incomplete PVIC preset");
                return Optional.empty();
            }
            return Optional.of(preset);
        } catch (IOException | JsonParseException exception) {
            LOGGER.error("Cannot load preset ({})", exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    /** Same directory as VicColor: {@code config/viccolor/custom/}. */
    public static Path getCustomPresetDir() {
        return PvicPaths.configDir().resolve("custom");
    }

    private static String getCustomFileStem(Path presetPath) {
        Path customRoot = getCustomPresetDir().toAbsolutePath().normalize();
        Path absolutePreset = presetPath.toAbsolutePath().normalize();
        if (!absolutePreset.startsWith(customRoot)) {
            return getFileStem(presetPath.getFileName().toString());
        }
        Path relative = customRoot.relativize(absolutePreset);
        String relativeText = relative.toString().replace('\\', '/');
        int dot = relativeText.lastIndexOf('.');
        if (dot <= 0) {
            return relativeText;
        }
        return relativeText.substring(0, dot);
    }

    private static String getFileStem(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0) {
            return fileName.trim();
        }
        return fileName.substring(0, dot).trim();
    }

    static final class PresetFileData {
        String name;
        String command;
        String blockType;
        String icon;
        String tag;
        boolean conditional;
        boolean alwaysActive;
    }
}

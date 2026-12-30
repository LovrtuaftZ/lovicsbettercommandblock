package com.zhuhongming.bettercommandblock.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import com.zhuhongming.bettercommandblock.platform.PvicPaths;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;

public final class CommandPresetManager {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final CommandPresetManager INSTANCE = new CommandPresetManager();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final List<CommandPreset> customPresets = new ArrayList<>();

    private CommandPresetManager() {}

    public static CommandPresetManager getInstance() {
        return INSTANCE;
    }

    public synchronized void reloadAllPresets() {
        loadCustomPresets();
    }

    public synchronized void loadCustomPresets() {
        customPresets.clear();
        Path customDir = getCustomPresetDir();
        try {
            Files.createDirectories(customDir);
        } catch (IOException exception) {
            LOGGER.error("Cannot create the preset folder ({})", exception.getClass().getSimpleName());
            return;
        }

        try (var pathStream = Files.walk(customDir)) {
            pathStream
                    .filter(path -> !Files.isSymbolicLink(path) && Files.isRegularFile(path))
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pvic"))
                    .sorted(Comparator.naturalOrder())
                    .forEach(path -> readCustomPreset(customDir, path).ifPresent(customPresets::add));
        } catch (IOException | UncheckedIOException exception) {
            LOGGER.error("Cannot read presets ({})", exception.getClass().getSimpleName());
        }
    }

    public synchronized List<CommandPreset> getAllPresets() {
        return Collections.unmodifiableList(new ArrayList<>(customPresets));
    }

    public synchronized Optional<CommandPreset> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return customPresets.stream().filter(preset -> preset.getName().equals(name)).findFirst();
    }

    public synchronized int getCustomCount() {
        return customPresets.size();
    }

    static Optional<CommandPreset> readCustomPreset(Path root, Path path) {
        try {
            if (Files.size(path) > 1_048_576 || Files.isSymbolicLink(path)) return Optional.empty();
        } catch (IOException ignored) {
            return Optional.empty();
        }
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
                    getCustomFileStem(root, path),
                    data.tag,
                    data.conditional,
                    data.alwaysActive);
            if (!preset.isValid() || !CommandPresets.validCommand(preset.getCommand())) {
                LOGGER.warn("Skipped an incomplete PVIC preset");
                return Optional.empty();
            }
            return Optional.of(preset);
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Cannot load preset ({})", exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    /** Same directory as VicColor: {@code config/viccolor/custom/}. */
    public static Path getCustomPresetDir() {
        return PvicPaths.configDir().resolve("custom");
    }

    private static String getCustomFileStem(Path root, Path presetPath) {
        Path customRoot = root.toAbsolutePath().normalize();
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

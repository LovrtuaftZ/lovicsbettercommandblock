package com.zhuhongming.bettercommandblock.preset;

import com.zhuhongming.bettercommandblock.BetterCommandBlockMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Resolves preview thumbnails for built-in and custom presets.
 *
 * <p>Rules:
 * <ul>
 *     <li>Built-in: loaded from mod resources under textures/gui/pvic_thumb/.</li>
 *     <li>Custom: loaded from config/viccolor/custom, next to .pvic files.</li>
 *     <li>Invalid/missing/broken images return {@code null}, caller draws placeholder.</li>
 * </ul>
 */
public final class PresetThumbnailResolver {

    private static final String BUILTIN_THUMB_ROOT = "textures/gui/pvic_thumb/";

    private final Set<Identifier> dynamicTextures = new HashSet<>();
    private final java.util.Map<String, java.util.Optional<Identifier>> cached = new java.util.HashMap<>();

    public Identifier loadThumbnail(Minecraft minecraft, CommandPreset preset) {
        if (minecraft == null || preset == null) {
            return null;
        }
        if (preset.isBuiltin()) {
            return loadBuiltinThumbnail(minecraft, preset.getFileStem());
        }
        return cached.computeIfAbsent(preset.getFileStem(),
                key -> java.util.Optional.ofNullable(loadCustomThumbnail(minecraft, key))).orElse(null);
    }

    public void releaseTextures(Minecraft minecraft) {
        cached.clear();
        if (minecraft == null || dynamicTextures.isEmpty()) {
            return;
        }
        for (Identifier id : dynamicTextures) {
            minecraft.getTextureManager().release(id);
        }
        dynamicTextures.clear();
    }

    private Identifier loadBuiltinThumbnail(Minecraft minecraft, String fileStem) {
        if (!isLegalFileStem(fileStem)) {
            return null;
        }
        Identifier resource = buildId(BUILTIN_THUMB_ROOT + fileStem + ".png");
        if (resource == null) {
            return null;
        }
        var entry = minecraft.getResourceManager().getResource(resource);
        if (entry.isEmpty()) return null;
        try (InputStream input = entry.get().open()) {
            return registerThumbnail(minecraft, "builtin/" + fileStem, input);
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private Identifier loadCustomThumbnail(Minecraft minecraft, String fileStem) {
        Path customBasePath = resolveCustomBasePath(fileStem);
        if (customBasePath == null) {
            return null;
        }
        Path imagePath = resolveCustomPreviewPath(customBasePath);
        if (!Files.isRegularFile(imagePath) || Files.isSymbolicLink(imagePath)) {
            return null;
        }
        try (InputStream input = Files.newInputStream(imagePath)) {
            return registerThumbnail(minecraft, "custom/" + fileStem, input);
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static Path resolveCustomPreviewPath(Path customBasePath) {
        Path sameName = Path.of(customBasePath.toString() + ".png");
        if (Files.isRegularFile(sameName)) {
            return sameName;
        }

        Path folder = customBasePath.getParent();
        // The shared custom directory holds unrelated works. Only a preset's own subfolder
        // may use a folder-level fallback when the same-name image is absent.
        if (folder == null || !Files.isDirectory(folder)
                || folder.equals(CommandPresetManager.getCustomPresetDir().toAbsolutePath().normalize())) {
            return sameName;
        }

        try (var files = Files.list(folder)) {
            if (files.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pvic"))
                    .limit(2).count() != 1) return sameName;
        } catch (IOException ignored) {
            return sameName;
        }

        Path folderNamed = folder.resolve(folder.getFileName().toString() + ".png");
        if (Files.isRegularFile(folderNamed)) {
            return folderNamed;
        }

        try (var stream = Files.list(folder)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted(Comparator.naturalOrder())
                    .findFirst()
                    .orElse(sameName);
        } catch (IOException ignored) {
            return sameName;
        }
    }

    // Older .png previews include JPEG data. Identify the codec by its header and decode once.
    private Identifier registerThumbnail(Minecraft minecraft, String key, InputStream input) throws IOException {
        try (var stream = new javax.imageio.stream.MemoryCacheImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                int edge = Math.max(reader.getWidth(0), reader.getHeight(0));
                if (edge <= 0 || edge > 8192) return null;
                var parameters = reader.getDefaultReadParam();
                int stride = Math.ceilDiv(edge, 128);
                parameters.setSourceSubsampling(stride, stride, 0, 0);
                var source = reader.read(0, parameters);
                NativeImage image = new NativeImage(source.getWidth(), source.getHeight(), false);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        image.setPixel(x, y, source.getRGB(x, y));
                    }
                }
                Identifier id = dynamicTextureId(key);
                minecraft.getTextureManager().register(id, new DynamicTexture(() -> key, image));
                dynamicTextures.add(id);
                return id;
            } finally {
                reader.dispose();
            }
        }
    }

    private static boolean isLegalFileStem(String fileStem) {
        if (fileStem == null) {
            return false;
        }
        String normalized = fileStem.replace('\\', '/').trim();
        return !normalized.isBlank() && !normalized.contains("..");
    }

    private static Identifier dynamicTextureId(String fileStem) {
        String normalized = fileStem.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]", "_");
        String suffix = Integer.toHexString(fileStem.hashCode());
        return buildId("dynamic/pvic_thumb/" + normalized + "_" + suffix);
    }

    private static Identifier buildId(String path) {
        return Identifier.tryParse(BetterCommandBlockMod.MOD_ID + ":" + path);
    }

    private static Path resolveCustomBasePath(String fileStem) {
        if (!isLegalFileStem(fileStem)) {
            return null;
        }
        Path customRoot = CommandPresetManager.getCustomPresetDir().toAbsolutePath().normalize();
        String normalizedStem = fileStem.replace('\\', '/');
        if (normalizedStem.startsWith("/")) {
            return null;
        }
        try {
            Path basePath = customRoot.resolve(normalizedStem).normalize();
            return basePath.startsWith(customRoot) ? basePath : null;
        } catch (InvalidPathException ignored) {
            return null;
        }
    }
}

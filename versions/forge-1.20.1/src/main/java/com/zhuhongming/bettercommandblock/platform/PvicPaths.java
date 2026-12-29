package com.zhuhongming.bettercommandblock.platform;

import java.nio.file.Path;
import net.minecraftforge.fml.loading.FMLPaths;

/** Shared with VicColor: {@code config/viccolor/}. */
public final class PvicPaths {

    private PvicPaths() {}

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("viccolor");
    }
}

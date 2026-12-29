package com.zhuhongming.bettercommandblock;

import com.mojang.logging.LogUtils;
import com.zhuhongming.bettercommandblock.network.BetterCommandBlockNetwork;
import com.zhuhongming.bettercommandblock.preset.CommandPresetManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(BetterCommandBlockMod.MOD_ID)
public final class BetterCommandBlockMod {

    public static final String MOD_ID = "bettercommandblock";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BetterCommandBlockMod() {
        BetterCommandBlockNetwork.register();
        MinecraftForge.EVENT_BUS.addListener(this::serverStarting);
        LOGGER.info("{} loaded", MOD_ID);
    }

    private void serverStarting(ServerAboutToStartEvent event) {
        CommandPresetManager.getInstance().reloadAllPresets();
    }
}

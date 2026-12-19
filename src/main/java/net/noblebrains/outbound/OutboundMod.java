package net.noblebrains.outbound;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.noblebrains.outbound.sleep.SmoothSleepAccess;
import net.noblebrains.outbound.sleep.SmoothSleepHelper;
import net.noblebrains.outbound.command.OutboundCommand;
import net.noblebrains.outbound.config.OutboundConfig;
import net.noblebrains.outbound.light.LightMarkerHelper;
import net.noblebrains.outbound.netherite.NetheriteNoBreakHelper;
import net.noblebrains.outbound.xp.XpBottlingHandler;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OutboundMod implements ModInitializer {
    public static final String MOD_ID = "outbound";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Outbound: Vanilla-faithful server-side enhancements...");

        // Load or initialize config
        OutboundConfig.load();

        // Register world tick handler for light block particle markers
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (OutboundConfig.get().enableLightBlockSurvivalBreak) {
                for (ServerPlayer player : level.players()) {
                    LightMarkerHelper.tickPlayer(player);
                }
            }
        });

        // Smooth Sleep changes the clock rate, which is saved with the world: hand it back on shutdown
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (var level : server.getAllLevels()) {
                SmoothSleepHelper.restore(level, ((SmoothSleepAccess) level).outbound$getSmoothSleepState());
            }
        });

        // Register server commands
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            OutboundCommand.register(dispatcher);
        });

        // Register XP bottling handler (Shift + Right-Click with empty Glass Bottle)
        XpBottlingHandler.register();

        // Register Netherite no-break protection & right-click restrictions
        NetheriteNoBreakHelper.register();

        LOGGER.info("Outbound fully initialized with high-efficiency ticking architecture!");
    }
}

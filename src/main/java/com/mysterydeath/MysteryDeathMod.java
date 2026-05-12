package com.mysterydeath;

import net.fabricmc.api.ModInitializer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

public class MysteryDeathMod implements ModInitializer {

    public static final String MOD_ID = "mystery_death";
    public static final Logger LOGGER  = LoggerFactory.getLogger(MOD_ID);

    /** Guards against triggering deletion more than once per session. */
    private static volatile boolean condemned = false;

    @Override
    public void onInitialize() {
        LOGGER.info("[MysteryDeath] Loaded. Your fate has been sealed...");
    }

    /**
     * Called when the secret damage limit is reached.
     *
     * Steps:
     *   1. Register a JVM shutdown hook that deletes the world folder
     *      after the server has fully stopped (and released file handles).
     *   2. Kick every online player with a dramatic message.
     *   3. Schedule a graceful server stop on the server thread.
     */
    public static void triggerWorldDeletion(MinecraftServer server) {
        if (condemned) return; // only once
        condemned = true;

        // Resolve the world save directory
        Path worldRoot = server.getSavePath(WorldSavePath.ROOT)
                               .toAbsolutePath()
                               .normalize();

        LOGGER.warn("[MysteryDeath] Limit reached! World condemned: {}", worldRoot);

        // --- 1. Register deletion hook (runs after JVM exits / server stops) ---
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOGGER.info("[MysteryDeath] Deleting world folder: {}", worldRoot);
            try {
                Files.walk(worldRoot)
                     .sorted(Comparator.reverseOrder())
                     .forEach(path -> {
                         try {
                             Files.delete(path);
                         } catch (IOException ex) {
                             LOGGER.error("[MysteryDeath] Could not delete: {}", path);
                         }
                     });
                LOGGER.info("[MysteryDeath] World successfully erased from existence.");
            } catch (IOException ex) {
                LOGGER.error("[MysteryDeath] Failed to walk world directory.", ex);
            }
        }, "MysteryDeath-Reaper"));

        // --- 2 & 3. Kick players and stop server on the server thread ---
        server.execute(() -> {
            String kickMsg = "§4☠  The mystery has consumed your world.  ☠\n§7It is gone — forever.";
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                player.networkHandler.disconnect(Text.of(kickMsg));
            }
            server.stop(false);
        });
    }
}

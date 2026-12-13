package com.nightmarenight;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NightmareNightMod implements ModInitializer {
    public static final String MOD_ID = "nightmarenight";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                NightmareCommands.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(NightmareManager::tick);

        // Nightmare night is unskippable: nobody can sleep while it is running.
        EntitySleepEvents.ALLOW_SLEEPING.register((player, sleepingPos) -> {
            if (NightmareManager.blocksSleep()) {
                player.displayClientMessage(
                        Component.literal("Nightmare night is unskippable - you cannot sleep.")
                                .withStyle(ChatFormatting.DARK_RED), true);
                return Player.BedSleepingProblem.NOT_POSSIBLE_NOW;
            }
            return null;
        });

        LOGGER.info("Nightmare Night loaded. Sleep tight. (You can't.)");
    }
}

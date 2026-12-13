package com.nightmarenight;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

public final class NightmareCommands {
    private NightmareCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Everyone can vote (also what the chat buttons run).
        dispatcher.register(Commands.literal("nightmareAccept").executes(ctx -> {
            NightmareManager.castVote(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(), true);
            return 1;
        }));
        dispatcher.register(Commands.literal("nightmareIgnore").executes(ctx -> {
            NightmareManager.castVote(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(), false);
            return 1;
        }));

        // Admin / test commands.
        dispatcher.register(Commands.literal("nightmare")
                .requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .then(Commands.literal("vote").executes(ctx -> {
                    boolean ok = NightmareManager.startVote(ctx.getSource().getServer());
                    return reply(ctx.getSource(), ok, "Vote started.", "A nightmare event is already running.");
                }))
                .then(Commands.literal("start").executes(ctx -> {
                    boolean ok = NightmareManager.forceNight(ctx.getSource().getServer(), false);
                    return reply(ctx.getSource(), ok, "Nightmare night started (normal wave).", "An event is already running.");
                }))
                .then(Commands.literal("special").executes(ctx -> {
                    boolean ok = NightmareManager.forceNight(ctx.getSource().getServer(), true);
                    return reply(ctx.getSource(), ok, "Nightmare night started (SPECIAL wave).", "An event is already running.");
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    boolean ok = NightmareManager.abort(ctx.getSource().getServer());
                    return reply(ctx.getSource(), ok, "Nightmare night stopped.", "Nothing is running.");
                })));
    }

    private static int reply(CommandSourceStack src, boolean ok, String yes, String no) {
        if (ok) {
            src.sendSuccess(() -> Component.literal(yes), true);
            return 1;
        }
        src.sendFailure(Component.literal(no));
        return 0;
    }
}

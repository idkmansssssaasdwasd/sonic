package com.nightmarenight;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** All Nightmare Night state and logic. Everything runs on the server thread. */
public final class NightmareManager {
    private NightmareManager() {}

    // ------------------------------------------------------------------ tunables
    /** Chance that a given in-game dusk starts a vote. */
    public static final double NIGHT_CHANCE = 0.25;
    /** Chance that the nightmare wheel lands on ALL NIGHTMARES. */
    public static final double SPECIAL_CHANCE = 0.20;
    public static final int VOTE_TICKS = 20 * 30;
    public static final int MAX_FIGHT_TICKS = 20 * 60 * 5;

    private enum Phase { IDLE, VOTING, WHEEL_SAVIOUR, WHEEL_NIGHTMARE, ACTIVE }
    private enum Outcome { VICTORY, RETREAT, ABORT }

    private static Phase phase = Phase.IDLE;
    private static long lastRolledDay = -1;

    private static final Map<UUID, Boolean> votes = new HashMap<>();
    private static long voteEnd;

    private static boolean special;
    private static long lockedTime;
    private static Wheel wheel;
    private static Saviour saviour;
    private static Nightmare lead;
    private static UUID saviourId;
    private static boolean saviourReported;
    private static final List<UUID> nightmareIds = new ArrayList<>();
    private static long fightEnd;

    // ------------------------------------------------------------------ public api
    public static boolean blocksSleep() {
        return phase == Phase.WHEEL_SAVIOUR || phase == Phase.WHEEL_NIGHTMARE || phase == Phase.ACTIVE;
    }

    public static boolean isIdle() {
        return phase == Phase.IDLE;
    }

    public static void tick(MinecraftServer server) {
        if (phase != Phase.IDLE && server.getPlayerCount() == 0) {
            finish(server, Outcome.ABORT);
            return;
        }
        switch (phase) {
            case IDLE -> rollForNight(server);
            case VOTING -> tickVoting(server);
            case WHEEL_SAVIOUR -> {
                if (wheel.tick(server)) startNightmareWheel(server);
            }
            case WHEEL_NIGHTMARE -> {
                if (wheel.tick(server)) beginFight(server);
            }
            case ACTIVE -> tickFight(server);
        }
    }

    /** Opens the chat vote. */
    public static boolean startVote(MinecraftServer server) {
        if (phase != Phase.IDLE) return false;
        votes.clear();
        phase = Phase.VOTING;
        voteEnd = server.getTickCount() + VOTE_TICKS;

        broadcast(server, Component.literal(
                "A nightmare is coming to invade you, do you accept the nightmare night or do you ignore it?")
                .withStyle(ChatFormatting.DARK_RED).withStyle(ChatFormatting.BOLD));
        broadcast(server, Component.literal("  ")
                .append(button("[ ACCEPT ]", ChatFormatting.GREEN, "/nightmareAccept", "Accept the nightmare night"))
                .append(Component.literal("   "))
                .append(button("[ IGNORE ]", ChatFormatting.RED, "/nightmareIgnore", "Ignore it and sleep soundly"))
                .append(Component.literal("   or type /nightmareAccept  /nightmareIgnore").withStyle(ChatFormatting.GRAY)));
        broadcast(server, voteStatus(server));
        playAll(server, SoundEvents.ENDER_DRAGON_GROWL, 0.6f, 0.7f);
        return true;
    }

    /** Skips the vote (admin / testing). Pass null to let the special wave roll randomly. */
    public static boolean forceNight(MinecraftServer server, Boolean forceSpecial) {
        if (phase != Phase.IDLE && phase != Phase.VOTING) return false;
        beginNightmareNight(server, forceSpecial);
        return true;
    }

    public static boolean abort(MinecraftServer server) {
        if (phase == Phase.IDLE) return false;
        finish(server, Outcome.ABORT);
        return true;
    }

    public static void castVote(MinecraftServer server, ServerPlayer player, boolean accept) {
        if (phase != Phase.VOTING) {
            player.sendSystemMessage(Component.literal("There is no nightmare vote right now.")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        votes.put(player.getUUID(), accept);
        broadcast(server, Component.literal(player.getName().getString() + " voted ")
                .withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(accept ? "ACCEPT" : "IGNORE")
                        .withStyle(accept ? ChatFormatting.GREEN : ChatFormatting.RED))
                .append(Component.literal("  -  ").withStyle(ChatFormatting.DARK_GRAY))
                .append(voteStatus(server)));
        evaluateVote(server, false);
    }

    // ------------------------------------------------------------------ dusk roll
    private static void rollForNight(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        long dayTime = overworld.getDayTime();
        long day = dayTime / 24000L;
        long tod = dayTime % 24000L;
        if (tod >= 13000L && tod < 14000L && day != lastRolledDay) {
            lastRolledDay = day;
            if (server.getPlayerCount() > 0 && ThreadLocalRandom.current().nextDouble() < NIGHT_CHANCE) {
                startVote(server);
            }
        }
    }

    // ------------------------------------------------------------------ voting
    private static int count(MinecraftServer server, boolean accept) {
        int c = 0;
        for (Map.Entry<UUID, Boolean> e : votes.entrySet()) {
            if (server.getPlayerList().getPlayer(e.getKey()) != null && e.getValue() == accept) c++;
        }
        return c;
    }

    private static Component voteStatus(MinecraftServer server) {
        int n = server.getPlayerCount();
        return Component.literal("Accept " + count(server, true) + "/" + n)
                .withStyle(ChatFormatting.GREEN)
                .append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("Ignore " + count(server, false) + "/" + n)
                        .withStyle(ChatFormatting.RED));
    }

    private static void tickVoting(MinecraftServer server) {
        long now = server.getTickCount();
        if (now % 20 == 0) {
            long secs = Math.max(0, (voteEnd - now) / 20);
            MutableComponent bar = Component.literal("Nightmare vote (" + secs + "s)  ")
                    .withStyle(ChatFormatting.GOLD).append(voteStatus(server));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.connection.send(new ClientboundSetActionBarTextPacket(bar));
            }
        }
        evaluateVote(server, now >= voteEnd);
    }

    private static void evaluateVote(MinecraftServer server, boolean timeUp) {
        if (phase != Phase.VOTING) return;
        int n = Math.max(1, server.getPlayerCount());
        int a = count(server, true);
        int i = count(server, false);

        boolean accept;
        if (a * 2 > n) accept = true;
        else if (i * 2 > n) accept = false;
        else if (a + i >= n || timeUp) accept = a > i;   // ties go to ignore
        else return;

        if (accept) {
            broadcast(server, Component.literal("The vote passed. Nightmare night is ACCEPTED.")
                    .withStyle(ChatFormatting.DARK_RED));
            beginNightmareNight(server, null);
        } else {
            broadcast(server, Component.literal("The nightmare was ignored... this time.")
                    .withStyle(ChatFormatting.GRAY));
            phase = Phase.IDLE;
            votes.clear();
        }
    }

    // ------------------------------------------------------------------ night setup + wheels
    private static void beginNightmareNight(MinecraftServer server, Boolean forceSpecial) {
        ServerLevel level = server.overworld();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        votes.clear();

        special = forceSpecial != null ? forceSpecial : rnd.nextDouble() < SPECIAL_CHANCE;

        // Full moon: moon phase = (dayTime / 24000) % 8, phase 0 = full moon. Jump to midnight of the next such day.
        long t = level.getDayTime();
        long day = t / 24000L;
        long targetDay = (day % 8 == 0 && (t % 24000L) <= 18000L) ? day : ((day / 8) + 1) * 8;
        lockedTime = targetDay * 24000L + 18000L;
        runCommand(server, "time set " + lockedTime);
        runCommand(server, "weather clear");

        saviour = Saviour.values()[rnd.nextInt(Saviour.values().length)];
        lead = special ? null : Nightmare.values()[rnd.nextInt(Nightmare.values().length)];

        broadcast(server, Component.literal("NIGHTMARE NIGHT HAS BEGUN. The moon is full and nobody can sleep until dawn.")
                .withStyle(ChatFormatting.DARK_RED).withStyle(ChatFormatting.BOLD));

        List<String> names = new ArrayList<>();
        for (Saviour s : Saviour.values()) names.add(s.display());
        wheel = new Wheel("SAVIOUR", names, saviour.ordinal(), ChatFormatting.AQUA);
        phase = Phase.WHEEL_SAVIOUR;
    }

    private static void startNightmareWheel(MinecraftServer server) {
        broadcast(server, Component.literal("Your saviour: ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(saviour.display()).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" - " + saviour.lore()).withStyle(ChatFormatting.GRAY)));

        List<String> names = new ArrayList<>();
        for (Nightmare n : Nightmare.values()) names.add(n.display());
        names.add("ALL NIGHTMARES");
        int result = special ? names.size() - 1 : lead.ordinal();
        wheel = new Wheel("NIGHTMARE", names, result, ChatFormatting.RED);
        phase = Phase.WHEEL_NIGHTMARE;
    }

    // ------------------------------------------------------------------ the fight
    private static void beginFight(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<ServerPlayer> players = new ArrayList<>(level.players());
        if (players.isEmpty()) {
            finish(server, Outcome.ABORT);
            return;
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        nightmareIds.clear();

        Mob sv = Spawner.spawnSaviour(level, saviour, players.get(rnd.nextInt(players.size())), special);
        saviourId = sv != null ? sv.getUUID() : null;
        saviourReported = false;

        if (special) {
            for (Nightmare n : Nightmare.values()) {
                spawnOne(level, n, players, false);
            }
            broadcast(server, Component.literal("SPECIAL WAVE: " + Nightmare.values().length
                    + " nightmares vs 1 saviour! " + saviour.display() + " and all players are empowered.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE).withStyle(ChatFormatting.BOLD));
            title(server, Component.literal("ALL NIGHTMARES").withStyle(ChatFormatting.DARK_RED).withStyle(ChatFormatting.BOLD),
                    Component.literal("10 nightmares vs 1 saviour - you are empowered!").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            spawnOne(level, lead, players, true);
            int minions = Math.min(2 + players.size(), 8);
            for (int k = 0; k < minions; k++) {
                spawnOne(level, Nightmare.values()[rnd.nextInt(Nightmare.values().length)], players, false);
            }
            broadcast(server, Component.literal(lead.display() + ": ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(lead.lore()).withStyle(ChatFormatting.GRAY)));
            title(server, Component.literal(lead.display()).withStyle(ChatFormatting.DARK_RED).withStyle(ChatFormatting.BOLD),
                    Component.literal("leads the nightmares. " + saviour.display() + " stands with you.")
                            .withStyle(ChatFormatting.GRAY));
        }

        phase = Phase.ACTIVE;
        fightEnd = server.getTickCount() + MAX_FIGHT_TICKS;
        buffPlayers(level);
        playAll(server, SoundEvents.WITHER_SPAWN, 0.7f, 0.8f);
    }

    private static void spawnOne(ServerLevel level, Nightmare n, List<ServerPlayer> players, boolean boss) {
        ServerPlayer target = players.get(ThreadLocalRandom.current().nextInt(players.size()));
        Mob m = Spawner.spawnNightmare(level, n, target, boss);
        if (m != null) nightmareIds.add(m.getUUID());
    }

    private static void tickFight(MinecraftServer server) {
        long now = server.getTickCount();
        ServerLevel level = server.overworld();

        if (now % 100 == 0) {
            runCommand(server, "time set " + lockedTime);   // keep it a full-moon midnight
            buffPlayers(level);
        }

        if (now % 20 == 0) {
            nightmareIds.removeIf(id -> {
                Entity e = level.getEntity(id);
                return e == null || !e.isAlive();
            });

            if (!saviourReported && saviourId != null) {
                Entity sv = level.getEntity(saviourId);
                if (sv == null || !sv.isAlive()) {
                    saviourReported = true;
                    broadcast(server, Component.literal("The saviour has fallen! Fight on without them!")
                            .withStyle(ChatFormatting.RED));
                }
            }

            Component bar = Component.literal("☠ Nightmares left: " + nightmareIds.size())
                    .withStyle(ChatFormatting.DARK_RED);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.connection.send(new ClientboundSetActionBarTextPacket(bar));
            }

            if (nightmareIds.isEmpty()) {
                finish(server, Outcome.VICTORY);
            } else if (now >= fightEnd) {
                finish(server, Outcome.RETREAT);
            }
        }
    }

    private static void buffPlayers(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false));
            if (special) {
                p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 240, 1));
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 240, 0));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 240, 0));
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 240, 0));
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 240, 1));
            }
        }
    }

    private static void finish(MinecraftServer server, Outcome outcome) {
        ServerLevel level = server.overworld();
        boolean wasNight = blocksSleep();

        for (UUID id : nightmareIds) {
            Entity e = level.getEntity(id);
            if (e != null) e.discard();
        }
        if (saviourId != null) {
            Entity e = level.getEntity(saviourId);
            if (e != null) e.discard();
        }
        nightmareIds.clear();
        saviourId = null;

        if (wasNight && outcome != Outcome.ABORT) {
            long dawn = (lockedTime / 24000L + 1) * 24000L;
            runCommand(server, "time set " + dawn);
        }

        if (outcome == Outcome.VICTORY) {
            title(server, Component.literal("DAWN BREAKS").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD),
                    Component.literal("The nightmares are gone.").withStyle(ChatFormatting.YELLOW));
            for (ServerPlayer p : level.players()) {
                p.giveExperienceLevels(special ? 10 : 5);
                ItemStack reward = new ItemStack(special ? Items.TOTEM_OF_UNDYING : Items.DIAMOND, special ? 1 : 2);
                if (!p.getInventory().add(reward)) p.drop(reward, false);
            }
        } else if (outcome == Outcome.RETREAT) {
            title(server, Component.literal("The nightmares fade...").withStyle(ChatFormatting.GRAY),
                    Component.literal("...but they will be back.").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            broadcast(server, Component.literal("Nightmare night was cancelled.").withStyle(ChatFormatting.GRAY));
        }

        phase = Phase.IDLE;
        wheel = null;
        votes.clear();
    }

    // ------------------------------------------------------------------ helpers
    private static MutableComponent button(String label, ChatFormatting color, String command, String hover) {
        return Component.literal(label).withStyle(style -> style
                .withColor(color)
                .withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
    }

    static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    private static void title(MinecraftServer server, Component title, Component sub) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
        }
    }

    private static void playAll(MinecraftServer server, net.minecraft.sounds.SoundEvent sound, float vol, float pitch) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.level().playSound(null, p.blockPosition(), sound, SoundSource.MASTER, vol, pitch);
        }
    }

    private static void runCommand(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}

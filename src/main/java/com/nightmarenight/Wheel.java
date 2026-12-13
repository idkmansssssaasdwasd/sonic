package com.nightmarenight;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * A server-side "spinning wheel" shown on every player's screen using titles.
 * It only needs vanilla clients, so it will also work when ported to Paper.
 */
public final class Wheel {
    private static final int HOLD_TICKS = 50;

    private final String heading;
    private final List<String> labels;
    private final ChatFormatting color;
    private final int resultIndex;
    private final int totalSteps;
    private int step = 0;
    private int pos;
    private int cooldown = 0;
    private int hold = HOLD_TICKS;

    public Wheel(String heading, List<String> labels, int resultIndex, ChatFormatting color) {
        this.heading = heading;
        this.labels = labels;
        this.color = color;
        this.resultIndex = resultIndex;
        this.totalSteps = labels.size() * 3 + 10;
        this.pos = Math.floorMod(resultIndex - totalSteps, labels.size());
    }

    public String result() {
        return labels.get(resultIndex);
    }

    /** Call once per server tick. Returns true when the wheel has landed and finished its hold. */
    public boolean tick(MinecraftServer server) {
        if (step >= totalSteps) {
            return hold-- <= 0;
        }
        if (cooldown-- > 0) return false;

        step++;
        pos = (pos + 1) % labels.size();
        // starts fast (every 1-2 ticks) and slows down to ~10 ticks per tick of the wheel
        cooldown = 1 + (int) (9.0 * step * step / ((double) totalSteps * totalSteps));
        show(server, step >= totalSteps);
        return false;
    }

    private String at(int offset) {
        return labels.get(Math.floorMod(pos + offset, labels.size()));
    }

    private void show(MinecraftServer server, boolean landed) {
        Component title = Component.literal("▶ " + at(0) + " ◀")
                .withStyle(landed ? ChatFormatting.GOLD : color)
                .withStyle(ChatFormatting.BOLD);
        Component sub = Component.literal(at(-2) + "  ·  " + at(-1) + "   |   " + at(1) + "  ·  " + at(2))
                .withStyle(ChatFormatting.DARK_GRAY);
        Component bar = Component.literal("⟲ " + heading + " WHEEL ⟳")
                .withStyle(ChatFormatting.GRAY);

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(0, landed ? HOLD_TICKS : 8, landed ? 10 : 0));
            p.connection.send(new ClientboundSetActionBarTextPacket(bar));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            if (landed) {
                p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 1.0f, 0.8f);
            } else {
                p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 0.5f,
                        0.6f + 0.9f * step / totalSteps);
            }
        }
    }
}

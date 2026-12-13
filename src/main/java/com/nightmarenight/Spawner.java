package com.nightmarenight;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class Spawner {
    static final String TAG = "nightmare_night";

    private Spawner() {}

    static void mult(Mob mob, Holder<Attribute> attr, double factor) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(inst.getBaseValue() * factor);
    }

    static void set(Mob mob, Holder<Attribute> attr, double value) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    private static Vec3 ringPos(ServerLevel level, ServerPlayer around, int minR, int maxR) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double angle = r.nextDouble() * Math.PI * 2;
        double radius = minR + r.nextDouble() * (maxR - minR);
        double x = around.getX() + Math.cos(angle) * radius;
        double z = around.getZ() + Math.sin(angle) * radius;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (int) Math.floor(x), (int) Math.floor(z));
        return new Vec3(x, y, z);
    }

    /** Spawns one nightmare near the target and sends it hunting that player. */
    static Mob spawnNightmare(ServerLevel level, Nightmare n, ServerPlayer target, boolean boss) {
        Mob mob = n.type().create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;

        Vec3 pos = ringPos(level, target, 18, 28);
        mob.setPos(pos.x, pos.y, pos.z);

        mob.setCustomName(Component.literal((boss ? "☠ " : "") + n.display())
                .withStyle(boss ? ChatFormatting.GOLD : ChatFormatting.DARK_RED));
        mob.setCustomNameVisible(true);
        mob.setGlowingTag(true);
        mob.setPersistenceRequired();
        mob.addTag(TAG);

        n.dress(mob);
        mult(mob, Attributes.MAX_HEALTH, boss ? 3.0 : 1.5);
        if (boss) mult(mob, Attributes.SCALE, 1.3);
        mob.setHealth(mob.getMaxHealth());

        level.addFreshEntity(mob);
        mob.setTarget(target);
        return mob;
    }

    /** The saviour is a buffed iron golem: vanilla AI already makes golems hunt hostile mobs. */
    static Mob spawnSaviour(ServerLevel level, Saviour s, ServerPlayer near, boolean special) {
        Mob golem = EntityType.IRON_GOLEM.create(level, EntitySpawnReason.EVENT);
        if (golem == null) return null;

        Vec3 pos = ringPos(level, near, 3, 6);
        golem.setPos(pos.x, pos.y, pos.z);

        golem.setCustomName(Component.literal("✦ " + s.display() + " ✦").withStyle(ChatFormatting.AQUA));
        golem.setCustomNameVisible(true);
        golem.setGlowingTag(true);
        golem.setPersistenceRequired();
        golem.addTag(TAG);

        mult(golem, Attributes.MAX_HEALTH, special ? 15.0 : 4.0);
        set(golem, Attributes.ATTACK_DAMAGE, special ? 45.0 : 22.0);
        mult(golem, Attributes.MOVEMENT_SPEED, special ? 1.5 : 1.2);
        mult(golem, Attributes.SCALE, special ? 1.5 : 1.15);
        golem.setHealth(golem.getMaxHealth());

        int fightTicks = 20 * 60 * 10;
        golem.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, fightTicks, special ? 3 : 1));
        golem.addEffect(new MobEffectInstance(MobEffects.REGENERATION, fightTicks, special ? 2 : 0));
        if (special) golem.addEffect(new MobEffectInstance(MobEffects.STRENGTH, fightTicks, 2));

        level.addFreshEntity(golem);
        return golem;
    }
}

package com.nightmarenight;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The ten nightmares. Each one is a vanilla mob "dressed up" for now
 * (custom models come later via a resource pack / client renderer).
 */
public enum Nightmare {
    TEKE_TEKE("Teke Teke", EntityType.ZOMBIE,
            "Japanese urban legend: a girl cut in half by a train, now dragging herself after you."),
    KUCHISAKE_ONNA("Kuchisake-onna", EntityType.VINDICATOR,
            "Japanese 'slit-mouthed woman' who asks 'Am I pretty?' and carries scissors."),
    SKINWALKER("Skinwalker", EntityType.HUSK,
            "Navajo legend of a malevolent shapeshifting witch."),
    JERSEY_DEVIL("Jersey Devil", EntityType.PHANTOM,
            "New Jersey Pine Barrens legend: a winged, hooved creature said to haunt the woods."),
    DOPPELGANGER("Doppelgänger", EntityType.ZOMBIE,
            "German folklore: the ghostly double of a living person."),
    BLACK_SHUCK("Black Shuck", EntityType.SPIDER,
            "East Anglian folklore: a huge spectral black dog with burning eyes."),
    WENDIGO("Wendigo", EntityType.WITHER_SKELETON,
            "Algonquian folklore: a spirit of winter, hunger and greed."),
    SLENDER_MAN("Slender Man", EntityType.ENDERMAN,
            "Internet creepypasta born on the Something Awful forums in 2009."),
    LA_LLORONA("La Llorona", EntityType.WITCH,
            "Latin American legend of the weeping woman searching for her drowned children."),
    BABA_YAGA("Baba Yaga", EntityType.EVOKER,
            "Slavic folklore: a witch whose hut walks on chicken legs.");

    private final String display;
    private final EntityType<? extends Mob> type;
    private final String lore;

    Nightmare(String display, EntityType<? extends Mob> type, String lore) {
        this.display = display;
        this.type = type;
        this.lore = lore;
    }

    public String display() { return display; }
    public EntityType<? extends Mob> type() { return type; }
    public String lore() { return lore; }

    /** Gives the vanilla mob its nightmare look and stats. */
    public void dress(Mob mob) {
        switch (this) {
            case TEKE_TEKE -> {
                hold(mob, Items.SHEARS);
                Spawner.mult(mob, Attributes.MOVEMENT_SPEED, 1.5);
                Spawner.mult(mob, Attributes.SCALE, 0.75);
            }
            case KUCHISAKE_ONNA -> {
                hold(mob, Items.SHEARS);
                Spawner.mult(mob, Attributes.MOVEMENT_SPEED, 1.2);
            }
            case SKINWALKER -> {
                wear(mob, EquipmentSlot.HEAD, Items.LEATHER_HELMET);
                wear(mob, EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE);
                Spawner.mult(mob, Attributes.MOVEMENT_SPEED, 1.4);
            }
            case JERSEY_DEVIL -> Spawner.mult(mob, Attributes.SCALE, 2.5);
            case DOPPELGANGER -> {
                wear(mob, EquipmentSlot.HEAD, Items.IRON_HELMET);
                wear(mob, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
                hold(mob, Items.IRON_SWORD);
            }
            case BLACK_SHUCK -> {
                Spawner.mult(mob, Attributes.SCALE, 1.6);
                Spawner.mult(mob, Attributes.MOVEMENT_SPEED, 1.3);
            }
            case WENDIGO -> {
                Spawner.mult(mob, Attributes.SCALE, 1.5);
                Spawner.mult(mob, Attributes.ATTACK_DAMAGE, 1.5);
            }
            case SLENDER_MAN -> Spawner.mult(mob, Attributes.SCALE, 1.25);
            case LA_LLORONA, BABA_YAGA -> { /* vanilla casters are scary enough */ }
        }
    }

    private static void hold(Mob mob, Item item) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
    }

    private static void wear(Mob mob, EquipmentSlot slot, Item item) {
        mob.setItemSlot(slot, new ItemStack(item));
    }
}

package com.cobbleworks.bloodmoon.encounter;

import java.util.Locale;
import java.util.Optional;
import org.bukkit.Sound;

/** The seven regular enemies of a Blood Moon. */
public enum EnemyKind {
    VAMPIRE("Vampire", 90.0D, 0.2D, 30, 0.65F, 1.6F),
    CLOWN("Clown", 80.0D, 0.0D, 26, 1.2F, 0.6F),
    ZOMBIE("Zombie", 110.0D, 0.15D, 24, 0.8F, 0.7F),
    WITCH("Witch", 80.0D, 0.04D, 30, 1.05F, 0.9F),
    SCARECROW("Scarecrow", 120.0D, 0.1D, 32, 0.85F, 0.5F),
    GHOST("Ghost", 50.0D, 0.0D, 32, 0.6F, 0.5F),
    WEREWOLF("Werewolf", 120.0D, 0.12D, 40, 0.75F, 0.6F);

    private final String title;
    private final double health;
    private final double armor;
    private final int range;
    private final float hurtPitch;
    private final float deathPitch;

    EnemyKind(String title, double health, double armor, int range, float hurtPitch, float deathPitch) {
        this.title = title;
        this.health = health;
        this.armor = armor;
        this.range = range;
        this.hurtPitch = hurtPitch;
        this.deathPitch = deathPitch;
    }

    /** Config section and command argument. */
    public String key() { return name().toLowerCase(Locale.ROOT); }
    public String title() { return title; }
    public double defaultHealth() { return health; }
    /** Share of every hit that is ignored. */
    public double armor() { return armor; }
    /** Distance at which the enemy notices players. */
    public int range() { return range; }

    public Sound hurtSound() {
        return switch (this) {
            case VAMPIRE -> Sound.ENTITY_ZOMBIE_VILLAGER_HURT;
            case CLOWN -> Sound.ENTITY_WITCH_HURT;
            case ZOMBIE -> Sound.ENTITY_ZOMBIE_HURT;
            case WITCH -> Sound.ENTITY_WITCH_HURT;
            case SCARECROW -> Sound.ENTITY_SKELETON_HURT;
            case GHOST -> Sound.ENTITY_ALLAY_HURT;
            case WEREWOLF -> Sound.ENTITY_WOLF_HURT;
        };
    }

    public float hurtPitch() { return hurtPitch; }

    public Sound deathSound() {
        return switch (this) {
            case VAMPIRE -> Sound.ENTITY_WITHER_DEATH;
            case CLOWN -> Sound.ENTITY_WITCH_CELEBRATE;
            case ZOMBIE -> Sound.ENTITY_ZOMBIE_DEATH;
            case WITCH -> Sound.ENTITY_WITCH_DEATH;
            case SCARECROW -> Sound.BLOCK_GRASS_BREAK;
            case GHOST -> Sound.ENTITY_ALLAY_DEATH;
            case WEREWOLF -> Sound.ENTITY_WOLF_DEATH;
        };
    }

    public float deathPitch() { return deathPitch; }

    public static Optional<EnemyKind> byKey(String key) {
        for (EnemyKind kind : values()) {
            if (kind.key().equalsIgnoreCase(key)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}

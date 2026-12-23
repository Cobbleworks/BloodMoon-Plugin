package com.cobbleworks.bloodmoon.mobs;

import org.bukkit.Material;

/** The three spells an Alpha Witch keeps only as long as the acolyte guarding each one lives. */
public enum GuardedSpell {
    SHARED_VESSEL("Shared Vessel", Material.REDSTONE_BLOCK),
    RUNE_TRAPS("Rune Traps", Material.SHROOMLIGHT),
    DEADLY_SPELL("Deadly Spell", Material.PEARLESCENT_FROGLIGHT);

    private final String title;
    private final Material sign;

    GuardedSpell(String title, Material sign) {
        this.title = title;
        this.sign = sign;
    }

    public String title() { return title; }
    /** The stone an acolyte wears, in the colour of the spell. */
    public Material sign() { return sign; }
}

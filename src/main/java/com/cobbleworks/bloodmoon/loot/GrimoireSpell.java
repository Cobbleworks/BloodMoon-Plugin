package com.cobbleworks.bloodmoon.loot;

import java.util.Locale;

/** What a player can cast from the Alpha's Grimoire: the acolytes' spells, turned against monsters. */
enum GrimoireSpell {
    SHARED_VESSEL("Shared Vessel"),
    RUNE_TRAPS("Rune Traps"),
    DEADLY_SPELL("Deadly Spell");

    private final String title;

    GrimoireSpell(String title) { this.title = title; }

    String key() { return name().toLowerCase(Locale.ROOT); }
    String title() { return title; }

    static GrimoireSpell byKey(String key) {
        for (GrimoireSpell spell : values()) {
            if (spell.key().equals(key)) {
                return spell;
            }
        }
        return RUNE_TRAPS;
    }
}

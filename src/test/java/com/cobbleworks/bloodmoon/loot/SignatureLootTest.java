package com.cobbleworks.bloodmoon.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import org.junit.jupiter.api.Test;

class SignatureLootTest {

    @Test
    void tenthKillWithoutAKeepsakeAlwaysPays() {
        assertFalse(SignatureLoot.pays(0.99D, 0, false));
        assertFalse(SignatureLoot.pays(0.99D, 8, false));
        assertTrue(SignatureLoot.pays(0.99D, 9, false));
    }

    @Test
    void luckAndRareFormsPayAtOnce() {
        assertTrue(SignatureLoot.pays(0.05D, 0, false));
        assertTrue(SignatureLoot.pays(0.99D, 0, true));
    }

    @Test
    void everyEnemyHasItsOwnKeepsakeAndHint() {
        for (EnemyKind kind : EnemyKind.values()) {
            assertEquals(kind, Signature.of(kind).source());
            assertNotNull(Ledger.hint(kind));
        }
    }
}

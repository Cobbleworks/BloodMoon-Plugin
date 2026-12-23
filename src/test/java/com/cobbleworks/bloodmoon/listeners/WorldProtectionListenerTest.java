package com.cobbleworks.bloodmoon.listeners;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.event.block.BlockIgniteEvent.IgniteCause;
import org.junit.jupiter.api.Test;

class WorldProtectionListenerTest {

    @Test
    void stormsAndSpreadingFireCannotIgniteBlocks() {
        assertTrue(WorldProtectionListener.stopsIgnition(IgniteCause.LIGHTNING));
        assertTrue(WorldProtectionListener.stopsIgnition(IgniteCause.SPREAD));
    }

    @Test
    void playersCanStillLightFires() {
        assertFalse(WorldProtectionListener.stopsIgnition(IgniteCause.FLINT_AND_STEEL));
    }
}

package com.cobbleworks.bloodmoon.mobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Guards the promise that a Blood Moon never costs players items or changes the world. */
class HarmlessEncounterTest {

    private static final Path MOBS = Path.of("src/main/java/com/cobbleworks/bloodmoon/mobs");
    private static final Pattern FORBIDDEN = Pattern.compile(
        "\\.setType\\(|\\.setBlockData\\(|breakNaturally|spawnFallingBlock|createExplosion|strikeLightning\\("
            + "|\\.setHealth\\(0|damage\\(1000"
            + "|getInventory\\(\\)\\.(set|clear|remove|add)|\\binv\\.(set|clear|remove|add)|setArmorContents"
            + "|\\.sendMessage\\(");

    @Test
    void enemiesNeverTouchRealBlocksOrInventories() throws IOException {
        List<Path> sources;
        try (var files = Files.list(MOBS)) {
            sources = files.filter(file -> file.toString().endsWith(".java")).toList();
        }
        assertFalse(sources.isEmpty());
        for (Path source : sources) {
            List<String> hits = Files.readAllLines(source).stream()
                .filter(line -> FORBIDDEN.matcher(line).find()).map(String::trim).toList();
            assertEquals(List.of(), hits, source.getFileName().toString());
        }
    }

    @Test
    void drainHealsHalfOfTheDamageThatLanded() {
        assertEquals(1.0D, ScarecrowNPC.drainHeal(2.0D, 0.0D, 42.0D), 1.0E-9);
        assertEquals(0.0D, ScarecrowNPC.drainHeal(0.0D, 0.0D, 42.0D), 1.0E-9);
    }

    @Test
    void oneDrainNeverHealsMoreThanATenthOfMaximumHealth() {
        double healed = 0.0D;
        for (int tick = 0; tick < 100; tick++) {
            healed += ScarecrowNPC.drainHeal(20.0D, healed, 42.0D);
        }
        assertTrue(healed <= 4.2D + 1.0E-9);
        assertEquals(0.0D, ScarecrowNPC.drainHeal(20.0D, 99.0D, 42.0D), 1.0E-9);
    }
}

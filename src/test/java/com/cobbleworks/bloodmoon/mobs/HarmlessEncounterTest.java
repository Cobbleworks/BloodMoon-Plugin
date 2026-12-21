package com.cobbleworks.bloodmoon.mobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Guards the promise that a Blood Moon never costs players items or changes the world. */
class HarmlessEncounterTest {

    private static final Path SOURCES = Path.of("src/main/java/com/cobbleworks/bloodmoon");
    private static final Pattern FORBIDDEN = Pattern.compile(
        "\\.setType\\(|\\.setBlockData\\(|breakNaturally|spawnFallingBlock|createExplosion|strikeLightning\\("
            + "|\\.setHealth\\(0|damage\\(1000"
            + "|getInventory\\(\\)\\.(set|clear|remove|add)|\\binv\\.(set|clear|remove|add)|setArmorContents"
            + "|\\.sendMessage\\(");

    @ParameterizedTest
    @ValueSource(strings = {"encounter", "event", "effects", "look", "mobs"})
    void eventsNeverTouchRealBlocksInventoriesOrChat(String folder) throws IOException {
        List<Path> sources;
        try (var files = Files.list(SOURCES.resolve(folder))) {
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
        assertEquals(1.0D, Scarecrow.drainHeal(2.0D, 0.0D, 120.0D), 1.0E-9);
        assertEquals(0.0D, Scarecrow.drainHeal(0.0D, 0.0D, 120.0D), 1.0E-9);
    }

    @Test
    void oneDrainNeverHealsMoreThanATenthOfMaximumHealth() {
        double healed = 0.0D;
        for (int tick = 0; tick < 100; tick++) {
            healed += Scarecrow.drainHeal(20.0D, healed, 120.0D);
        }
        assertEquals(12.0D, healed, 1.0E-9);
        assertEquals(0.0D, Scarecrow.drainHeal(20.0D, 99.0D, 120.0D), 1.0E-9);
    }

    @Test
    void scarecrowIsWatchedInViewButNotFromBehind() {
        Vector gaze = new Vector(0, 0, 1);
        assertTrue(Scarecrow.looksAt(gaze, new Vector(0, 0, 10)));
        assertTrue(Scarecrow.looksAt(gaze, new Vector(8, 0, 10)));
        assertFalse(Scarecrow.looksAt(gaze, new Vector(0, 0, -10)));
        assertFalse(Scarecrow.looksAt(gaze, new Vector(10, 0, 1)));
    }
}

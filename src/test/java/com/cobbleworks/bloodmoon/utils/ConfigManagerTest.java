package com.cobbleworks.bloodmoon.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.event.RareEvent;
import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ConfigManagerTest {

    private static final YamlConfiguration BUNDLED = YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));

    @Test
    void migrationRaisesOldDefaultsAndKeepsChosenValues() {
        YamlConfiguration file = new YamlConfiguration();
        file.set("vampire.health", 40.0D);
        file.set("clown.health", 75.0D);
        file.set("clown.balloon-cap", 6);
        file.set("bloodmoon.chance", 5);
        // Bukkit puts the bundled file behind the loaded one, so a missing version must not look like the new one.
        file.setDefaults(BUNDLED);
        ConfigManager.migrate(file);
        assertEquals(90.0D, file.getDouble("vampire.health"));
        assertEquals(75.0D, file.getDouble("clown.health"));
        assertEquals(5, file.getInt("bloodmoon.chance"));
        assertFalse(file.contains("clown.balloon-cap"));
        assertEquals(ConfigManager.VERSION, file.getInt("config-version"));
    }

    @Test
    void migrationRunsOnlyOnce() {
        YamlConfiguration file = new YamlConfiguration();
        file.set("config-version", ConfigManager.VERSION);
        file.set("vampire.health", 40.0D);
        ConfigManager.migrate(file);
        assertEquals(40.0D, file.getDouble("vampire.health"));
    }

    @Test
    void bundledFileCoversEveryEnemyAndEvent() {
        assertEquals(ConfigManager.VERSION, BUNDLED.getInt("config-version"));
        for (EnemyKind kind : EnemyKind.values()) {
            assertEquals(kind.defaultHealth(), BUNDLED.getDouble(kind.key() + ".health"), kind.key());
            assertFalse(BUNDLED.getString(kind.key() + ".skin-texture", "").isBlank(), kind.key());
            assertFalse(BUNDLED.getString(kind.key() + ".skin-signature", "").isBlank(), kind.key());
        }
        for (RareEvent event : RareEvent.values()) {
            assertTrue(BUNDLED.isBoolean("special-events." + event.key()), event.key());
        }
    }
}

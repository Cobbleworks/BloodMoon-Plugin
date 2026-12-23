package com.cobbleworks.bloodmoon.utils;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Skin;
import com.cobbleworks.bloodmoon.event.RareEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

/** Typed access to the configuration. Defaults come from the bundled config.yml. */
public final class ConfigManager {

    static final int VERSION = 3;

    /** Health values that earlier releases wrote into the file. Anything else was chosen by the server owner. */
    private static final Map<EnemyKind, List<Double>> OLD_HEALTH = Map.of(
        EnemyKind.VAMPIRE, List.of(40.0D), EnemyKind.CLOWN, List.of(32.0D), EnemyKind.ZOMBIE, List.of(50.0D),
        EnemyKind.WITCH, List.of(40.0D, 46.0D), EnemyKind.SCARECROW, List.of(42.0D), EnemyKind.GHOST, List.of(14.0D, 22.0D),
        EnemyKind.WEREWOLF, List.of(58.0D));

    private static final List<String> RETIRED = List.of("vampire.skin-url", "clown.balloon-cap", "clown.twisted-teleport-hops",
        "clown.twisted-teleport-interval-ticks", "zombie.horde-call-radius", "zombie.plague-burst-radius");

    private final BloodMoonPlugin plugin;

    public ConfigManager(BloodMoonPlugin plugin) { this.plugin = plugin; }

    public void load() {
        plugin.saveDefaultConfig();
        reload();
    }

    public void reload() {
        plugin.reloadConfig();
        FileConfiguration config = plugin.getConfig();
        migrate(config);
        config.options().copyDefaults(true);
        plugin.saveConfig();
    }

    /** Brings a file from an earlier release up to date without touching values someone has changed. */
    static void migrate(ConfigurationSection config) {
        if (config.contains("config-version", true) && config.getInt("config-version") >= VERSION) {
            return;
        }
        OLD_HEALTH.forEach((kind, old) -> {
            String path = kind.key() + ".health";
            if (config.contains(path, true) && old.contains(config.getDouble(path))) {
                config.set(path, kind.defaultHealth());
            }
        });
        RETIRED.forEach(path -> config.set(path, null));
        config.set("config-version", VERSION);
    }

    private FileConfiguration config() { return plugin.getConfig(); }

    private static double clamp(double value, double least, double most) { return Math.max(least, Math.min(most, value)); }

    // ─── Event ───────────────────────────────────────────────────────────────

    public int getBloodMoonChance() { return Math.max(1, config().getInt("bloodmoon.chance", 24)); }

    public double getSpecialMobReplaceChance() {
        return clamp(config().getDouble("bloodmoon.special-mob-replace-chance", 0.08D), 0.0D, 1.0D);
    }

    /** Chance per player every ten seconds, before nearby enemies lower it. */
    public double getSpawnChance() { return clamp(config().getDouble("bloodmoon.spawn-chance", 0.5D), 0.0D, 1.0D); }

    public int getEnemiesPerNight() {
        return (int) clamp(config().getInt("bloodmoon.enemies-per-night", 4), 1, EnemyKind.values().length);
    }

    /** Upper limit for all special enemies together around one player. */
    public int getMaxEnemiesPerPlayer() { return Math.max(0, config().getInt("bloodmoon.max-enemies-per-player", 3)); }

    public List<String> getEnabledWorlds() { return config().getStringList("bloodmoon.worlds"); }

    public double getEventChance() { return clamp(config().getDouble("special-events.chance", 0.33D), 0.0D, 1.0D); }

    public boolean isEventEnabled(RareEvent event) { return config().getBoolean("special-events." + event.key(), true); }

    /**
     * Enables natural Blood Moon rolls in a world and persists the change.
     *
     * @return true when the world was newly enabled
     */
    public boolean enableWorld(String worldName) {
        List<String> worlds = new ArrayList<>(getEnabledWorlds());
        if (worlds.stream().anyMatch(name -> name.equalsIgnoreCase(worldName))) {
            return false;
        }
        worlds.add(worldName);
        config().set("bloodmoon.worlds", worlds);
        plugin.saveConfig();
        return true;
    }

    /**
     * Disables natural Blood Moon rolls in a world and persists the change.
     *
     * @return true when an enabled entry was removed
     */
    public boolean disableWorld(String worldName) {
        List<String> worlds = new ArrayList<>(getEnabledWorlds());
        boolean removed = worlds.removeIf(name -> name.equalsIgnoreCase(worldName));
        if (removed) {
            config().set("bloodmoon.worlds", worlds);
            plugin.saveConfig();
        }
        return removed;
    }

    public String getEventStartMessage() { return config().getString("messages.event-start", "§4- THE BLOOD MOON RISES -"); }
    public String getEventEndMessage() { return config().getString("messages.event-end", "§6The Blood Moon fades... for now."); }

    // ─── Every enemy ─────────────────────────────────────────────────────────

    /** Health for one fighter. The difficulty changes it for all enemies except the Vampire. */
    public double getHealth(EnemyKind kind) {
        double health = config().getDouble(kind.key() + ".health", kind.defaultHealth());
        if (kind != EnemyKind.VAMPIRE && plugin.getBloodMoonManager() != null) {
            health *= plugin.getBloodMoonManager().getNonVampireHealthMultiplier();
        }
        return Math.max(1.0D, health);
    }

    public int getMaxPerPlayer(EnemyKind kind) { return Math.max(0, config().getInt(kind.key() + ".max-per-player", 1)); }
    public int getSpawnRadius(EnemyKind kind) { return Math.max(8, config().getInt(kind.key() + ".spawn-radius", 48)); }

    public Skin getSkin(EnemyKind kind) { return skin(kind.key() + "."); }

    /** The Alpha Witch wears the Witch's skin until she is given one of her own. */
    public Skin getAlphaWitchSkin() {
        Skin own = skin("special-events.coven-");
        return own.texture().isBlank() || own.signature().isBlank() ? getSkin(EnemyKind.WITCH) : own;
    }

    private Skin skin(String prefix) {
        return new Skin(config().getString(prefix + "skin-name", ""), config().getString(prefix + "skin-texture", ""),
            config().getString(prefix + "skin-signature", ""));
    }

    // ─── Single enemies ──────────────────────────────────────────────────────

    public int getStalkTicksMin() { return Math.max(1, config().getInt("vampire.stalk-ticks-min", 80)); }
    public int getStalkTicksMax() { return Math.max(getStalkTicksMin(), config().getInt("vampire.stalk-ticks-max", 140)); }

    public double getClownSnapRadius() { return Math.max(1.0D, config().getDouble("clown.snap-radius", 6.0D)); }
    public double getClownManicHpThreshold() { return clamp(config().getDouble("clown.manic-hp-threshold", 0.4D), 0.05D, 0.95D); }
    public double getClownManicCooldownMultiplier() {
        return clamp(config().getDouble("clown.manic-cooldown-multiplier", 0.5D), 0.1D, 1.0D);
    }

    public int getZombieInfectionTickInterval() { return Math.max(1, config().getInt("zombie.infection-tick-interval", 60)); }
    public double getZombieInfectionDamage() { return Math.max(0.0D, config().getDouble("zombie.infection-damage", 0.5D)); }
    public int getZombieInfectionDurationTicks() { return Math.max(20, config().getInt("zombie.infection-duration-ticks", 400)); }
    public double getZombieInfectionJumpRadius() { return Math.max(1.0D, config().getDouble("zombie.infection-jump-radius", 4.0D)); }
    public double getZombieRisenHpFraction() { return clamp(config().getDouble("zombie.risen-hp-fraction", 0.4D), 0.05D, 0.95D); }

    public double getBleedChance() { return clamp(config().getDouble("bleed.chance", 0.4D), 0.0D, 1.0D); }
    public double getBleedDamagePerTick() { return Math.max(0.0D, config().getDouble("bleed.damage-per-tick", 1.0D)); }
    public int getBleedIntervalTicks() { return Math.max(1, config().getInt("bleed.interval-ticks", 40)); }
    public int getBleedMaxStacks() { return Math.max(1, config().getInt("bleed.max-stacks", 2)); }
}

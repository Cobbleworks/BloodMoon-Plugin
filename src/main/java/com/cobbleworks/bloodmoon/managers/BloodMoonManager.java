package com.cobbleworks.bloodmoon.managers;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.event.Omen;
import com.cobbleworks.bloodmoon.utils.MessageUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Owns Blood Moon event lifecycle, scheduling, and active state.
 */
public final class BloodMoonManager {

    public enum DifficultyProfile {
        EASY("easy", 0.85D, 0.90D, 0.90D, 1.12D),
        MEDIUM("medium", 1.00D, 1.00D, 1.00D, 1.00D),
        HARD("hard", 1.20D, 1.25D, 1.25D, 0.85D),
        NIGHTMARE("nightmare", 1.38D, 1.55D, 1.60D, 0.72D);

        private final String token;
        private final double nonVampireHealthMultiplier;
        private final double rewardMultiplier;
        private final double expMultiplier;
        private final double abilityCadenceMultiplier;

        DifficultyProfile(String token, double nonVampireHealthMultiplier, double rewardMultiplier, double expMultiplier, double abilityCadenceMultiplier) {
            this.token = token;
            this.nonVampireHealthMultiplier = nonVampireHealthMultiplier;
            this.rewardMultiplier = rewardMultiplier;
            this.expMultiplier = expMultiplier;
            this.abilityCadenceMultiplier = abilityCadenceMultiplier;
        }

        public String getToken() {
            return token;
        }

        public double getNonVampireHealthMultiplier() {
            return nonVampireHealthMultiplier;
        }

        public double getRewardMultiplier() {
            return rewardMultiplier;
        }

        public double getExpMultiplier() {
            return expMultiplier;
        }

        public double getAbilityCadenceMultiplier() {
            return abilityCadenceMultiplier;
        }

        public static DifficultyProfile fromToken(String token) {
            if (token == null || token.isBlank()) {
                return null;
            }
            String normalized = token.trim().toLowerCase();
            for (DifficultyProfile profile : values()) {
                if (profile.token.equals(normalized)) {
                    return profile;
                }
            }
            return null;
        }
    }

    /** What makes one Blood Moon different from the last. {@code witnesses} have been there since it began. */
    private record Night(Omen omen, List<EnemyKind> lineUp, Set<UUID> witnesses) { }

    private static final long NIGHT_START = 13000L;
    private static final long SUNRISE_END = 23500L;
    private static final long FIRE_PROTECTION_AFTER_EVENT_MS = 10L * 60L * 1000L;

    private final BloodMoonPlugin plugin;
    private final Set<UUID> activeWorldIds = new HashSet<>();
    private final Map<UUID, Night> nights = new HashMap<>();
    private final Map<UUID, Long> lastBloodMoonNight = new HashMap<>();
    private final Map<UUID, Long> lastNightRoll = new HashMap<>();
    private final Random random = new Random();
    private final Map<UUID, Long> fireProtectedUntil = new HashMap<>();
    private BukkitRunnable timeCheckTask;
    private BukkitRunnable spawnTask;
    private BukkitRunnable ambientParticleTask;
    private Integer chanceOverride;
    private DifficultyProfile difficultyProfile = DifficultyProfile.MEDIUM;

    private static final Particle.DustOptions BLOOD_MIST = new Particle.DustOptions(Color.fromRGB(145, 8, 8), 1.25F);
    private static final Particle.DustOptions SHADOW_MIST = new Particle.DustOptions(Color.fromRGB(45, 10, 10), 1.05F);

    public BloodMoonManager(BloodMoonPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Starts the periodic fallback time checker.
     */
    public void start() {
        stop();
        timeCheckTask = new BukkitRunnable() {
            @Override
            public void run() {
                fallbackTimeCheck();
            }
        };
        timeCheckTask.runTaskTimer(plugin, 100L, 100L);
    }

    /**
     * Stops manager-owned scheduler tasks.
     */
    public void stop() {
        if (timeCheckTask != null) {
            timeCheckTask.cancel();
            timeCheckTask = null;
        }
        stopSpawnTask();
    }

    /**
     * Handles a detected night transition.
     *
     * @param world world
     */
    public void handleNightTransition(World world) {
        if (world == null || !isConfiguredWorld(world) || isActive(world)) {
            return;
        }
        if (!isNight(world)) {
            return;
        }

        long night = getNightIndex(world);
        UUID id = world.getUID();
        if (lastNightRoll.getOrDefault(id, Long.MIN_VALUE) == night) {
            return;
        }
        lastNightRoll.put(id, night);

        if (!canTriggerNaturally(world, night)) {
            return;
        }
        if (random.nextInt(getCurrentChance()) == 0) {
            startBloodMoon(world, false);
        }
    }

    /**
     * Starts a Blood Moon.
     *
     * @param world world
     * @param forced whether command-forced
     * @return true if started
     */
    public boolean startBloodMoon(World world, boolean forced) {
        if (world == null || isActive(world)) {
            return false;
        }
        if (!forced && !isConfiguredWorld(world)) {
            return false;
        }
        if (!isNight(world)) {
            return false;
        }

        activeWorldIds.add(world.getUID());
        lastBloodMoonNight.put(world.getUID(), getNightIndex(world));
        Night night = rollNight(world);
        nights.put(world.getUID(), night);
        plugin.getSpecialEvents().onNight(world);
        forceStorm(world);
        broadcastStart(world, night.omen());
        startAmbientParticles();
        startSpawnTask();
        return true;
    }

    /**
     * Ends a Blood Moon in one world.
     *
     * @param world world
     * @param forced whether command-forced
     * @return true if ended
     */
    public boolean endBloodMoon(World world, boolean forced) {
        if (world == null || !isActive(world)) {
            return false;
        }

        activeWorldIds.remove(world.getUID());
        Night night = nights.remove(world.getUID());
        plugin.getSpecialEvents().stop(world);
        plugin.getNPCManager().cleanupWorld(world);
        for (Player player : world.getPlayers()) {
            plugin.getBleedEffect().cancelBleed(player);
            plugin.getInfectionEffect().cancelInfection(player);
            plugin.getItemLock().release(player);
            if (!forced && night != null && night.witnesses().contains(player.getUniqueId()) && Encounter.canFight(player)) {
                plugin.getLedger().recordNight(player);
            }
        }
        stopStorm(world);
        fireProtectedUntil.put(world.getUID(), System.currentTimeMillis() + FIRE_PROTECTION_AFTER_EVENT_MS);
        broadcastEnd(world);

        if (activeWorldIds.isEmpty()) {
            stopSpawnTask();
            stopAmbientParticles();
        }
        return true;
    }

    /**
     * Force ends every active event and clears managed NPCs.
     */
    public void forceEnd() {
        for (World world : new ArrayList<>(getActiveWorlds())) {
            endBloodMoon(world, true);
        }
        activeWorldIds.clear();
        nights.clear();
        plugin.getSpecialEvents().stopAll();
        stopSpawnTask();
        stopAmbientParticles();
        plugin.getNPCManager().cleanupAll();
    }

    /**
     * Returns whether a world has an active event.
     *
     * @param world world
     * @return active state
     */
    public boolean isActive(World world) {
        return world != null && activeWorldIds.contains(world.getUID());
    }

    /**
     * Returns whether fire may not spread or burn blocks: during an event and for ten minutes after it.
     *
     * @param world world
     * @return true while protected
     */
    public boolean isFireProtected(World world) {
        return world != null && (isActive(world)
            || System.currentTimeMillis() < fireProtectedUntil.getOrDefault(world.getUID(), 0L));
    }

    /**
     * Returns all active worlds.
     *
     * @return active worlds
     */
    public List<World> getActiveWorlds() {
        List<World> worlds = new ArrayList<>();
        for (World world : plugin.getServer().getWorlds()) {
            if (activeWorldIds.contains(world.getUID())) {
                worlds.add(world);
            }
        }
        return worlds;
    }

    /**
     * Sets a temporary 1-in-N chance override.
     *
     * @param chance chance denominator
     */
    public void setChanceOverride(int chance) {
        chanceOverride = Math.max(1, Math.min(100, chance));
    }

    /**
     * Clears the chance override.
     */
    public void clearChanceOverride() {
        chanceOverride = null;
    }

    /**
     * Returns the active chance denominator.
     *
     * @return chance denominator
     */
    public int getCurrentChance() {
        return chanceOverride == null ? plugin.getConfigManager().getBloodMoonChance() : chanceOverride;
    }

    /**
     * Returns whether chance is temporarily overridden.
     *
     * @return true if overridden
     */
    public boolean hasChanceOverride() {
        return chanceOverride != null;
    }

    public DifficultyProfile getDifficultyProfile() {
        return difficultyProfile;
    }

    public String getDifficultyToken() {
        return difficultyProfile.getToken();
    }

    public boolean setDifficulty(String token) {
        DifficultyProfile parsed = DifficultyProfile.fromToken(token);
        if (parsed == null) {
            return false;
        }
        difficultyProfile = parsed;
        return true;
    }

    public double getNonVampireHealthMultiplier() {
        return difficultyProfile.getNonVampireHealthMultiplier();
    }

    public double getRewardMultiplier() {
        return difficultyProfile.getRewardMultiplier();
    }

    public double getExpMultiplier() {
        return difficultyProfile.getExpMultiplier();
    }

    public double getAbilityCadenceMultiplier() {
        return difficultyProfile.getAbilityCadenceMultiplier();
    }

    /**
     * Formats the time until the next roll window for status output.
     *
     * @param world world
     * @return status text
     */
    public String describeNextWindow(World world) {
        if (world == null) {
            return "unknown";
        }
        if (isActive(world)) {
            return "active now";
        }
        long time = world.getTime();
        long ticksUntil;
        if (time < NIGHT_START) {
            ticksUntil = NIGHT_START - time;
        } else {
            ticksUntil = 24000L - time + NIGHT_START;
        }
        long seconds = ticksUntil / 20L;
        return ticksUntil + " ticks (~" + seconds + "s)";
    }

    /**
     * Checks whether a world is enabled in config.
     *
     * @param world world
     * @return true if enabled
     */
    public boolean isConfiguredWorld(World world) {
        return world != null && plugin.getConfigManager().getEnabledWorlds().contains(world.getName());
    }

    /**
     * Checks whether a world is currently in night range.
     *
     * @param world world
     * @return true if night
     */
    public boolean isNight(World world) {
        long time = world.getTime();
        return time >= NIGHT_START && time < SUNRISE_END;
    }

    private void fallbackTimeCheck() {
        for (World world : plugin.getServer().getWorlds()) {
            if (isActive(world)) {
                checkSunriseEnd(world);
                continue;
            }
            long time = world.getTime();
            if (time >= NIGHT_START && time <= NIGHT_START + 120L) {
                handleNightTransition(world);
            }
        }
    }

    private void checkSunriseEnd(World world) {
        long time = world.getTime();
        if (time >= SUNRISE_END || time < NIGHT_START) {
            endBloodMoon(world, false);
        }
    }

    private void startAmbientParticles() {
        if (ambientParticleTask != null) {
            return;
        }
        ambientParticleTask = new BukkitRunnable() {
            @Override
            public void run() {
                tickAmbientParticles();
            }
        };
        ambientParticleTask.runTaskTimer(plugin, 40L, 40L);
    }

    private void stopAmbientParticles() {
        if (ambientParticleTask != null) {
            ambientParticleTask.cancel();
            ambientParticleTask = null;
        }
    }

    private void tickAmbientParticles() {
        for (World world : getActiveWorlds()) {
            Night night = nights.get(world.getUID());
            for (Player player : world.getPlayers()) {
                Location origin = player.getLocation();
                if (night != null) {
                    night.omen().show(player, random);
                }
                for (int i = 0; i < 10; i++) {
                    double ox = (random.nextDouble() * 2.0 - 1.0) * 22.0;
                    double oy = random.nextDouble() * 8.0;
                    double oz = (random.nextDouble() * 2.0 - 1.0) * 22.0;
                    Location loc = origin.clone().add(ox, oy, oz);
                    world.spawnParticle(Particle.ASH, loc, 3, 0.16D, 0.22D, 0.16D, 0.0D);
                    if (random.nextDouble() < 0.65D) {
                        world.spawnParticle(Particle.DUST, loc, 2, 0.20D, 0.26D, 0.20D, 0.0D, BLOOD_MIST);
                    }
                    if (random.nextDouble() < 0.50D) {
                        world.spawnParticle(Particle.DUST, loc, 2, 0.16D, 0.20D, 0.16D, 0.0D, SHADOW_MIST);
                    }
                }

                if (night != null && !night.omen().isLoud()) {
                    continue;
                }
                if (random.nextDouble() < 0.18D) {
                    world.playSound(origin, Sound.AMBIENT_CRIMSON_FOREST_MOOD, 0.35F, 0.55F + random.nextFloat() * 0.2F);
                }
                if (random.nextDouble() < 0.12D) {
                    world.playSound(origin, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 0.30F, 0.60F + random.nextFloat() * 0.2F);
                }
                if (random.nextDouble() < 0.04D) {
                    world.playSound(origin, Sound.ENTITY_WITHER_AMBIENT, 0.25F, 0.55F + random.nextFloat() * 0.2F);
                }
                if (random.nextDouble() < 0.06D) {
                    world.playSound(origin, Sound.WEATHER_RAIN_ABOVE, 0.45F, 0.6F + random.nextFloat() * 0.2F);
                }
                if (random.nextDouble() < 0.025D) {
                    Location strike = origin.clone().add((random.nextDouble() * 2.0D - 1.0D) * 30.0D, 0.0D, (random.nextDouble() * 2.0D - 1.0D) * 30.0D);
                    if (Ground.loaded(strike)) {
                        strike.setY(world.getHighestBlockYAt(strike) + 1.0D);
                        world.strikeLightningEffect(strike);
                    }
                }
            }
        }
    }

    private boolean canTriggerNaturally(World world, long night) {
        long last = lastBloodMoonNight.getOrDefault(world.getUID(), Long.MIN_VALUE);
        return last != night && last != night - 1L;
    }

    private long getNightIndex(World world) {
        return world.getFullTime() / 24000L;
    }

    private void forceStorm(World world) {
        world.setStorm(true);
        world.setThundering(true);
        world.setWeatherDuration(24000);
        world.setThunderDuration(24000);
    }

    private void stopStorm(World world) {
        world.setStorm(false);
        world.setThundering(false);
        world.setWeatherDuration(12000);
        world.setThunderDuration(12000);
    }

    private void broadcastStart(World world, Omen omen) {
        String title = plugin.getConfigManager().getEventStartMessage();
        MessageUtils.title(world, title, "§7" + omen.title(), 10, 60, 10);
        MessageUtils.broadcastToWorld(world, title);
        MessageUtils.playWorldSound(world, Sound.ENTITY_WITHER_SPAWN, 1.0F, 0.5F);
    }

    private void broadcastEnd(World world) {
        MessageUtils.broadcastToWorld(world, plugin.getConfigManager().getEventEndMessage());
        MessageUtils.playWorldSound(world, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.0F, 1.0F);
    }

    private void startSpawnTask() {
        if (spawnTask != null) {
            return;
        }
        spawnTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (World world : getActiveWorlds()) {
                    spawnPulse(world);
                }
            }
        };
        spawnTask.runTaskTimer(plugin, 200L, 200L);
    }

    private void stopSpawnTask() {
        if (spawnTask != null) {
            spawnTask.cancel();
            spawnTask = null;
        }
    }

    private void spawnPulse(World world) {
        for (Player player : world.getPlayers()) {
            if (!Encounter.canFight(player)) {
                continue;
            }
            // The more enemies are already around, the longer the next one waits.
            int near = plugin.getNPCManager().countNear(player, null);
            if (random.nextDouble() < plugin.getConfigManager().getSpawnChance() / (1 + 2 * near)) {
                EnemyKind kind = pickEnemy(player);
                if (kind != null) {
                    plugin.getNPCManager().spawnNear(kind, player);
                }
            }
        }
    }

    // ─── The character of a night ────────────────────────────────────────────

    private Night rollNight(World world) {
        List<EnemyKind> available = new ArrayList<>();
        for (EnemyKind kind : EnemyKind.values()) {
            if (plugin.getConfigManager().getMaxPerPlayer(kind) > 0) {
                available.add(kind);
            }
        }
        // An omen must never announce an enemy the server owner has switched off.
        List<Omen> fitting = java.util.Arrays.stream(Omen.values()).filter(omen -> available.contains(omen.herald())).toList();
        List<Omen> omens = fitting.isEmpty() ? List.of(Omen.values()) : fitting;
        Omen omen = omens.get(random.nextInt(omens.size()));
        Set<UUID> witnesses = new HashSet<>();
        world.getPlayers().forEach(player -> witnesses.add(player.getUniqueId()));
        return new Night(omen, Omen.lineUp(available, omen.herald(), plugin.getConfigManager().getEnemiesPerNight(), random), witnesses);
    }

    /** An enemy of tonight's line-up that still has room near a player, or null. */
    public EnemyKind pickEnemy(Player player) {
        Night night = nights.get(player.getWorld().getUID());
        if (night == null) {
            return null;
        }
        List<EnemyKind> possible = night.lineUp().stream().filter(kind -> plugin.getNPCManager().allows(kind, player)).toList();
        return possible.isEmpty() ? null : possible.get(random.nextInt(possible.size()));
    }

    /** A player who died has not survived the night. */
    public void leaveNight(Player player) {
        nights.values().forEach(night -> night.witnesses().remove(player.getUniqueId()));
    }

    /** Omen and line-up of a world for the status command, or null without a Blood Moon. */
    public String describeNight(World world) {
        Night night = nights.get(world.getUID());
        return night == null ? null : night.omen().title() + " with " + String.join(", ",
            night.lineUp().stream().map(EnemyKind::title).toList());
    }
}

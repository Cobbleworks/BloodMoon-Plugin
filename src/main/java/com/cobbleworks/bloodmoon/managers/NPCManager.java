package com.cobbleworks.bloodmoon.managers;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.HitTarget;
import com.cobbleworks.bloodmoon.mobs.Clown;
import com.cobbleworks.bloodmoon.mobs.Ghost;
import com.cobbleworks.bloodmoon.mobs.Scarecrow;
import com.cobbleworks.bloodmoon.mobs.Vampire;
import com.cobbleworks.bloodmoon.mobs.Werewolf;
import com.cobbleworks.bloodmoon.mobs.Witch;
import com.cobbleworks.bloodmoon.mobs.Zombie;
import com.cobbleworks.bloodmoon.npc.BlockfolkBridge;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

/** Creates, ticks, and removes every Blood Moon enemy. */
public final class NPCManager {

    /** How far around a player enemies count towards the limits. */
    public static final double NEARBY = 96.0D;
    private static final double VARIANT_CHANCE = 1.0D / 12.0D;
    private static final double NEAREST_RANDOM = 24.0D;
    private static final double NEAREST_IN_VIEW = 12.0D;

    private final BloodMoonPlugin plugin;
    private final List<Encounter> encounters = new ArrayList<>();
    private final Map<UUID, Encounter> bodies = new HashMap<>();
    private final Map<UUID, HitTarget> links = new HashMap<>();
    private final Random random = new Random();
    private BlockfolkBridge blockfolk;

    public NPCManager(BloodMoonPlugin plugin) { this.plugin = plugin; }

    public void initializeBlockfolk() {
        if (blockfolk == null) {
            blockfolk = new BlockfolkBridge(plugin);
        }
    }

    public BlockfolkBridge getBlockfolk() { return blockfolk; }
    public boolean isBlockfolkReady() { return blockfolk != null; }

    /** The only clock of all enemies. */
    public void tick() {
        for (Encounter encounter : List.copyOf(encounters)) {
            try {
                encounter.tick();
            } catch (RuntimeException problem) {
                plugin.getLogger().log(Level.WARNING, "Removed a " + encounter.kind().title() + " after an error", problem);
                closeSafely(encounter);
            }
        }
    }

    // ─── Spawning ────────────────────────────────────────────────────────────

    public Optional<Encounter> spawn(EnemyKind kind, Location location, Player target) {
        return spawn(kind, location, target, random.nextDouble() < VARIANT_CHANCE);
    }

    public Optional<Encounter> spawn(EnemyKind kind, Location location, Player target, boolean variant) {
        if (!isBlockfolkReady() || location == null || location.getWorld() == null) {
            return Optional.empty();
        }
        Encounter encounter = switch (kind) {
            case VAMPIRE -> new Vampire(plugin, location, target, variant);
            case CLOWN -> new Clown(plugin, location, target, variant);
            case ZOMBIE -> new Zombie(plugin, location, target, variant);
            case WITCH -> new Witch(plugin, location, target, variant);
            case SCARECROW -> new Scarecrow(plugin, location, target, variant);
            case GHOST -> new Ghost(plugin, location, target, variant);
            case WEREWOLF -> new Werewolf(plugin, location, target, variant);
        };
        add(encounter);
        return Optional.of(encounter);
    }

    public Optional<Encounter> spawnNear(EnemyKind kind, Player player) {
        if (player == null || !player.isOnline()) {
            return Optional.empty();
        }
        return spawn(kind, findSpawnLocationNear(player, plugin.getConfigManager().getSpawnRadius(kind)), player);
    }

    /** Takes over an enemy that was created elsewhere, for example by a rare event. */
    public void add(Encounter encounter) { encounters.add(encounter); }

    /** Whether the limits leave room for one more of this kind. */
    public boolean allows(EnemyKind kind, Player player) {
        return hasRoomNear(player) && countNear(player, kind) < plugin.getConfigManager().getMaxPerPlayer(kind);
    }

    public boolean hasRoomNear(Player player) {
        return countNear(player, null) < plugin.getConfigManager().getMaxEnemiesPerPlayer();
    }

    /** Living enemies around a player; {@code kind} may be null for all of them. */
    public int countNear(Player player, EnemyKind kind) {
        int count = 0;
        for (Encounter encounter : encounters) {
            if (!encounter.isOver() && (kind == null || encounter.kind() == kind)) {
                Location at = encounter.at();
                if (at.getWorld() == player.getWorld() && at.distanceSquared(player.getLocation()) <= NEARBY * NEARBY) {
                    count++;
                }
            }
        }
        return count;
    }

    public List<Encounter> active() { return List.copyOf(encounters); }

    // ─── Bodies ──────────────────────────────────────────────────────────────

    public void index(Encounter encounter, LivingEntity body) { bodies.put(body.getUniqueId(), encounter); }

    public void forget(Encounter encounter) {
        encounters.remove(encounter);
        bodies.values().removeIf(value -> value == encounter);
    }

    /** Lets something other than a full enemy react to hits. */
    public void link(Entity entity, HitTarget target) {
        if (entity != null) {
            links.put(entity.getUniqueId(), target);
        }
    }

    public void unlink(Entity entity) {
        if (entity != null) {
            links.remove(entity.getUniqueId());
        }
    }

    public Encounter encounterOf(Entity entity) { return entity == null ? null : bodies.get(entity.getUniqueId()); }
    public HitTarget linkOf(Entity entity) { return entity == null ? null : links.get(entity.getUniqueId()); }

    // ─── Cleaning up ─────────────────────────────────────────────────────────

    public void cleanupWorld(World world) {
        for (Encounter encounter : active()) {
            if (encounter.at().getWorld() == world) {
                closeSafely(encounter);
            }
        }
        plugin.getEventEntities().removeAll(world);
    }

    public void cleanupAll() {
        active().forEach(this::closeSafely);
        encounters.clear();
        bodies.clear();
        links.clear();
        plugin.getEventEntities().removeAll(null);
    }

    /** One broken enemy must not keep the others from being removed. */
    private void closeSafely(Encounter encounter) {
        try {
            encounter.close();
        } catch (RuntimeException problem) {
            plugin.getLogger().log(Level.WARNING, "Could not close a " + encounter.kind().title() + " cleanly", problem);
            forget(encounter);
        }
    }

    public void shutdown() {
        cleanupAll();
        if (blockfolk != null) {
            blockfolk.shutdown();
        }
    }

    // ─── Places ──────────────────────────────────────────────────────────────

    private Location findSpawnLocationNear(Player player, int radius) {
        World world = player.getWorld();
        Location from = player.getLocation();
        // Somewhere the player is looking, so the entrance is seen.
        RayTraceResult ray = player.rayTraceBlocks(Math.max(radius, 48.0D));
        if (ray != null && ray.getHitBlock() != null) {
            Location seen = surface(world, ray.getHitBlock().getX(), ray.getHitBlock().getZ());
            if (seen != null && seen.distanceSquared(from) >= NEAREST_IN_VIEW * NEAREST_IN_VIEW && isGoodPlace(seen)) {
                return seen;
            }
        }
        for (int attempt = 0; attempt < 64; attempt++) {
            Location spot = surface(world, from.getBlockX() + random.nextInt(radius * 2 + 1) - radius,
                from.getBlockZ() + random.nextInt(radius * 2 + 1) - radius);
            if (spot != null && spot.distanceSquared(from) >= Math.pow(Math.min(NEAREST_RANDOM, radius * 0.6D), 2) && isGoodPlace(spot)) {
                return spot;
            }
        }
        return null;
    }

    /** Never loads a chunk; returns null where none is loaded. */
    private static Location surface(World world, int x, int z) {
        return world.isChunkLoaded(x >> 4, z >> 4) ? world.getHighestBlockAt(x, z).getLocation().add(0.5D, 1.0D, 0.5D) : null;
    }

    private boolean isGoodPlace(Location location) {
        Block feet = location.getBlock();
        return feet.getRelative(0, -1, 0).getType().isSolid() && feet.isPassable() && !feet.isLiquid()
            && feet.getRelative(0, 1, 0).isPassable() && feet.getLightFromBlocks() < 8
            && location.getY() < location.getWorld().getMaxHeight() - 2
            && !plugin.getSignaturePowers().isGuarded(location);
    }
}

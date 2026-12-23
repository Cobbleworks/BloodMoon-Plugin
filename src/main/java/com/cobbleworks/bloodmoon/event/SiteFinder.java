package com.cobbleworks.bloodmoon.event;

import com.cobbleworks.bloodmoon.encounter.Ground;
import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Looks for open, natural ground away from anything a player has built. Only reads loaded chunks. */
final class SiteFinder {

    private static final int NEAREST = 40;
    private static final int FURTHEST = 90;
    private static final int KEEP_AWAY = 16;
    private static final int MAX_SLOPE = 2;
    private static final Set<Material> NATURAL = EnumSet.of(Material.STONE, Material.GRAVEL, Material.SNOW_BLOCK, Material.CLAY,
        Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.SANDSTONE, Material.TERRACOTTA, Material.CALCITE);

    private SiteFinder() { }

    /** Tries one random place. Returns the middle of the site, or null if it does not fit. */
    static Location tryNear(Location player, int radius, Random random) {
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = NEAREST + random.nextDouble() * (FURTHEST - NEAREST);
        World world = player.getWorld();
        int x = player.getBlockX() + (int) (Math.cos(angle) * distance);
        int z = player.getBlockZ() + (int) (Math.sin(angle) * distance);
        if (!loadedAround(world, x, z)) {
            return null;
        }
        Block middle = surface(world, x, z);
        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                Block floor = surface(world, x + dx, z + dz);
                if (Math.abs(floor.getY() - middle.getY()) > MAX_SLOPE || !isNatural(floor.getType())
                        || !Ground.fits(floor.getRelative(0, 1, 0))) {
                    return null;
                }
            }
        }
        return isBuiltUp(world, x, middle.getY(), z) ? null : middle.getLocation().add(0.5D, 1.0D, 0.5D);
    }

    private static Block surface(World world, int x, int z) {
        return world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING);
    }

    private static boolean loadedAround(World world, int x, int z) {
        for (int cx = x - KEEP_AWAY >> 4; cx <= x + KEEP_AWAY >> 4; cx++) {
            for (int cz = z - KEEP_AWAY >> 4; cz <= z + KEEP_AWAY >> 4; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isNatural(Material type) {
        return NATURAL.contains(type) || Tag.DIRT.isTagged(type) || Tag.SAND.isTagged(type) || type == Material.GRASS_BLOCK;
    }

    /** Beds, chests, signs and other blocks with contents, doors, planks, or crops mean somebody lives here. */
    private static boolean isBuiltUp(World world, int x, int y, int z) {
        for (int cx = x - KEEP_AWAY >> 4; cx <= x + KEEP_AWAY >> 4; cx++) {
            for (int cz = z - KEEP_AWAY >> 4; cz <= z + KEEP_AWAY >> 4; cz++) {
                for (var state : world.getChunkAt(cx, cz).getTileEntities(false)) {
                    if (Math.abs(state.getX() - x) <= KEEP_AWAY && Math.abs(state.getZ() - z) <= KEEP_AWAY
                            && Math.abs(state.getY() - y) <= KEEP_AWAY) {
                        return true;
                    }
                }
            }
        }
        for (int dx = -KEEP_AWAY; dx <= KEEP_AWAY; dx += 2) {
            for (int dz = -KEEP_AWAY; dz <= KEEP_AWAY; dz += 2) {
                for (int dy = -3; dy <= 6; dy++) {
                    Material type = world.getType(x + dx, y + dy, z + dz);
                    if (Tag.DOORS.isTagged(type) || Tag.PLANKS.isTagged(type) || Tag.CROPS.isTagged(type) || Tag.FENCES.isTagged(type)
                            || Tag.STONE_BRICKS.isTagged(type) || type == Material.FARMLAND || type == Material.TORCH
                            || type == Material.WALL_TORCH || type == Material.DIRT_PATH) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}

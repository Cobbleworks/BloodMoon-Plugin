package com.cobbleworks.bloodmoon.encounter;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Finds places to stand without loading chunks or changing blocks. */
public final class Ground {

    private Ground() { }

    public static boolean loaded(Location at) {
        return at.getWorld() != null && at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4);
    }

    /** The closest spot with a floor and room for a body, at most {@code reach} blocks up or down; null if none. */
    public static Location stand(Location near, int reach) {
        if (!loaded(near)) {
            return null;
        }
        for (int step = 0; step <= reach; step++) {
            for (int sign = 1; sign >= -1; sign -= 2) {
                Block feet = near.getWorld().getBlockAt(near.getBlockX(), near.getBlockY() + step * sign, near.getBlockZ());
                if (fits(feet)) {
                    Location spot = near.clone();
                    spot.setY(floorTop(feet));
                    return spot;
                }
                if (step == 0) {
                    break;
                }
            }
        }
        return null;
    }

    public static boolean fits(Block feet) {
        Block floor = feet.getRelative(0, -1, 0);
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
            && !feet.getRelative(0, 1, 0).isLiquid() && !floor.isPassable();
    }

    private static double floorTop(Block feet) {
        Block floor = feet.getRelative(0, -1, 0);
        double top = floor.getBoundingBox().getMaxY();
        return top > 0.0D && top <= feet.getY() + 0.5D && top > floor.getY() ? top : feet.getY();
    }

    /** The furthest standing spot on the way from one place to another, stopping at walls. */
    public static Location reach(Location from, Location to) {
        World world = from.getWorld();
        Vector way = to.toVector().subtract(from.toVector()).setY(0);
        double length = way.length();
        if (length < 0.3D) {
            return from.clone();
        }
        way.multiply(1.0D / length);
        RayTraceResult wall = world.rayTraceBlocks(from.clone().add(0.0D, 1.1D, 0.0D), way, length,
            FluidCollisionMode.NEVER, true);
        if (wall != null) {
            length = Math.max(0.0D, wall.getHitPosition().distance(from.toVector().add(new Vector(0.0D, 1.1D, 0.0D))) - 0.8D);
        }
        for (double along = length; along > 0.5D; along -= 0.75D) {
            Location spot = stand(from.clone().add(way.clone().multiply(along)), 4);
            if (spot != null) {
                return spot;
            }
        }
        return from.clone();
    }

    public static boolean sees(Location from, Location to) {
        Vector way = to.toVector().subtract(from.toVector());
        double length = way.length();
        return from.getWorld() == to.getWorld() && (length < 0.2D
            || from.getWorld().rayTraceBlocks(from, way, length, FluidCollisionMode.NEVER, true) == null);
    }
}

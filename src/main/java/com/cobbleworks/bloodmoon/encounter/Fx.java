package com.cobbleworks.bloodmoon.encounter;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.util.Vector;

/** Particle shapes shared by all spells. Everything here is only visual. */
public final class Fx {

    public static final Color BLOOD = Color.fromRGB(190, 12, 22);
    public static final Color DARK_BLOOD = Color.fromRGB(110, 6, 14);
    public static final Color VIOLET = Color.fromRGB(176, 68, 224);
    public static final Color ACID = Color.fromRGB(123, 224, 74);
    public static final Color FROST = Color.fromRGB(159, 227, 255);
    public static final Color GOLD = Color.fromRGB(255, 200, 60);
    public static final Color WARNING = Color.fromRGB(255, 58, 42);
    public static final Color SOUL = Color.fromRGB(93, 240, 228);

    private Fx() { }

    public static void dust(Location at, Color color, float size, int count, double spread) {
        at.getWorld().spawnParticle(Particle.DUST, at, count, spread, spread, spread, 0.0D,
            new Particle.DustOptions(color, size));
    }

    /** A flat circle; {@code share} below one draws only part of it, for warnings that fill up. */
    public static void ring(Location centre, double radius, Color color, float size, double share) {
        int points = (int) Math.max(10, radius * 9);
        for (int i = 0; i < points * share; i++) {
            double angle = Math.PI * 2.0D * i / points;
            dust(centre.clone().add(Math.cos(angle) * radius, 0.12D, Math.sin(angle) * radius), color, size, 1, 0.0D);
        }
    }

    public static void ring(Location centre, double radius, Particle particle) {
        int points = (int) Math.max(10, radius * 7);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            centre.getWorld().spawnParticle(particle, centre.clone().add(Math.cos(angle) * radius, 0.15D,
                Math.sin(angle) * radius), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    public static void line(Location from, Location to, Color color, float size, double step) {
        Vector way = to.toVector().subtract(from.toVector());
        double length = way.length();
        if (length < 0.01D) {
            return;
        }
        way.multiply(1.0D / length);
        for (double along = 0.0D; along <= length; along += step) {
            dust(from.clone().add(way.clone().multiply(along)), color, size, 1, 0.0D);
        }
    }

    /** Beads running along a line from one point to another; call every tick. */
    public static void stream(Location from, Location to, Color color, int tick) {
        Vector way = to.toVector().subtract(from.toVector());
        for (int bead = 0; bead < 6; bead++) {
            double along = (bead / 6.0D + tick * 0.05D) % 1.0D;
            Location at = from.clone().add(way.clone().multiply(along));
            double sway = Math.sin(along * Math.PI) * 0.35D;
            at.add(Math.sin(tick * 0.4D + bead) * sway, Math.cos(tick * 0.3D + bead * 2) * sway, Math.cos(tick * 0.4D + bead) * sway);
            dust(at, color, 1.5F, 1, 0.02D);
        }
    }

    public static void burst(Location at, Particle particle, int count, double spread, double speed) {
        at.getWorld().spawnParticle(particle, at, count, spread, spread, spread, speed);
    }

    /** Crumbs of a block, without touching the block itself. */
    public static void crumbs(Location at, Material material, int count, double spread) {
        at.getWorld().spawnParticle(Particle.BLOCK, at, count, spread, spread * 0.4D, spread, 0.05D, material.createBlockData());
    }

    public static void sound(Location at, Sound sound, float volume, float pitch) {
        World world = at.getWorld();
        world.playSound(at, sound, org.bukkit.SoundCategory.HOSTILE, volume, pitch);
    }
}

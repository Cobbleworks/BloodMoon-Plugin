package com.cobbleworks.bloodmoon.encounter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A thrown object: a display that flies, may curve or home in, and reports what it reaches. */
public final class Shot implements Effect {

    private final EventEntities entities;
    private final Display display;
    private final Vector velocity;
    private Location at;
    private double gravity;
    private double radius = 0.75D;
    private int life = 80;
    private int age;
    private boolean pierces;
    private Player prey;
    private double homing;
    private Color trail;
    private Consumer<Player> onHit = player -> { };
    private Consumer<Location> onLand = location -> { };
    private final List<Entity> struck = new ArrayList<>();

    public Shot(EventEntities entities, Display display, Vector velocity) {
        this.entities = entities;
        this.display = display;
        this.velocity = velocity.clone();
        this.at = display.getLocation();
        display.setTeleportDuration(2);
    }

    /** Speed needed to land on a spot after the given flight time. */
    public static Vector lob(Location from, Location to, int ticks, double gravity) {
        Vector way = to.toVector().subtract(from.toVector()).multiply(1.0D / ticks);
        return way.setY(way.getY() + gravity * (ticks + 1) / 2.0D);
    }

    public Shot gravity(double value) { gravity = value; return this; }
    public Shot radius(double value) { radius = value; return this; }
    public Shot life(int ticks) { life = ticks; return this; }
    public Shot pierces() { pierces = true; return this; }
    public Shot trail(Color color) { trail = color; return this; }
    /** Bends towards a player by at most {@code strength} of its speed each tick. */
    public Shot homing(Player player, double strength) { prey = player; homing = strength; return this; }
    public Shot onHit(Consumer<Player> action) { onHit = action; return this; }
    /** Runs where the flight ends, whether it hit something or not. */
    public Shot onLand(Consumer<Location> action) { onLand = action; return this; }

    @Override
    public boolean tick() {
        if (!display.isValid()) {
            return false;
        }
        velocity.setY(velocity.getY() - gravity);
        double speed = velocity.length();
        if (prey != null && prey.isValid() && prey.getWorld() == at.getWorld() && speed > 0.01D) {
            Vector wish = prey.getLocation().add(0.0D, 1.0D, 0.0D).toVector().subtract(at.toVector());
            if (wish.lengthSquared() > 0.01D) {
                velocity.add(wish.normalize().multiply(speed * homing)).normalize().multiply(speed);
            }
        }
        Location next = at.clone().add(velocity);
        if (!Ground.loaded(next)) {
            return false;
        }
        for (Player player : at.getWorld().getPlayers()) {
            if (!struck.contains(player) && Encounter.canFight(player)
                    && distance(at.toVector(), next.toVector(), player.getLocation().add(0.0D, 0.9D, 0.0D).toVector()) < radius + 0.45D) {
                struck.add(player);
                onHit.accept(player);
                if (!pierces) {
                    onLand.accept(player.getLocation());
                    return false;
                }
            }
        }
        RayTraceResult wall = speed < 0.001D ? null
            : at.getWorld().rayTraceBlocks(at, velocity, speed, FluidCollisionMode.NEVER, true);
        if (wall != null) {
            onLand.accept(wall.getHitPosition().toLocation(at.getWorld()));
            return false;
        }
        at = next;
        display.teleport(at);
        if ((age & 1) == 0) {
            Transformation shape = display.getTransformation();
            shape.getLeftRotation().set(new Quaternionf().rotateY(age * 0.25F).rotateX(age * 0.18F));
            if (display instanceof org.bukkit.entity.BlockDisplay) {
                Vector3f half = new Vector3f(shape.getScale()).mul(-0.5F);
                shape.getTranslation().set(shape.getLeftRotation().transform(half));
            }
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(2);
            display.setTransformation(shape);
        }
        if (trail != null) {
            Fx.dust(at, trail, 1.1F, 2, 0.06D);
        }
        if (++age >= life) {
            onLand.accept(at);
            return false;
        }
        return true;
    }

    @Override
    public void end() { entities.remove(display); }

    /** Distance from a point to the stretch flown in one tick. */
    static double distance(Vector from, Vector to, Vector point) {
        Vector way = to.clone().subtract(from);
        double length = way.lengthSquared();
        double along = length < 1.0E-9D ? 0.0D
            : Math.max(0.0D, Math.min(1.0D, point.clone().subtract(from).dot(way) / length));
        return point.distance(from.clone().add(way.multiply(along)));
    }
}

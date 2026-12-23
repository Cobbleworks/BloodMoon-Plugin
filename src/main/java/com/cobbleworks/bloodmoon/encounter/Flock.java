package com.cobbleworks.bloodmoon.encounter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Bat;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Bats or crows that circle their master, then dive at a player one after another. */
public final class Flock implements Effect {

    private interface Bird {
        void move(Location at, int age);
        void vanish();
        boolean alive();
    }

    private static final class Member {
        final Bird bird;
        final double angle;
        final int leavesAt;
        Location at;
        Vector dive;
        int diving;

        Member(Bird bird, double angle, int leavesAt, Location at) {
            this.bird = bird;
            this.angle = angle;
            this.leavesAt = leavesAt;
            this.at = at;
        }
    }

    private final Encounter owner;
    private final Supplier<Location> centre;
    private final double radius;
    private final Supplier<Player> prey;
    private final Consumer<Player> bite;
    private final List<Member> members = new ArrayList<>();
    private int age;

    private Flock(Encounter owner, Supplier<Location> centre, double radius, Supplier<Player> prey, Consumer<Player> bite) {
        this.owner = owner;
        this.centre = centre;
        this.radius = radius;
        this.prey = prey;
        this.bite = bite;
    }

    /** Real bats: one hit each brings them down. */
    public static Flock bats(Encounter owner, int count, double radius, Supplier<Player> prey, Consumer<Player> bite) {
        Flock flock = new Flock(owner, owner::at, radius, prey, bite);
        flock.fill(count, at -> {
            Bat bat = at.getWorld().spawn(at, Bat.class, spawned -> {
                spawned.setAI(false);
                spawned.setAwake(true);
                owner.own(spawned);
            });
            owner.plugin.getNPCManager().link(bat, (player, damage) -> {
                Fx.burst(bat.getLocation(), org.bukkit.Particle.SMOKE, 6, 0.15D, 0.02D);
                owner.plugin.getNPCManager().unlink(bat);
                owner.discard(bat);
            });
            return new Bird() {
                @Override public void move(Location to, int age) { bat.teleport(to); }
                @Override public void vanish() { owner.plugin.getNPCManager().unlink(bat); owner.discard(bat); }
                @Override public boolean alive() { return bat.isValid(); }
            };
        });
        return flock;
    }

    public static Flock crows(Encounter owner, int count, double radius, Supplier<Location> centre, Supplier<Player> prey,
            Consumer<Player> bite) {
        Flock flock = new Flock(owner, centre, radius, prey, bite);
        flock.fill(count, at -> new Crow(owner, at));
        return flock;
    }

    private void fill(int count, java.util.function.Function<Location, Bird> hatch) {
        Location start = centre.get().add(0.0D, 1.6D, 0.0D);
        start.setYaw(0.0F);
        start.setPitch(0.0F);
        for (int i = 0; i < count; i++) {
            members.add(new Member(hatch.apply(start), Math.PI * 2.0D * i / count, 24 + i * 9, start.clone()));
        }
    }

    @Override
    public boolean tick() {
        age++;
        Player victim = prey.get();
        for (Member member : List.copyOf(members)) {
            if (!member.bird.alive() || (member.dive != null && ++member.diving > 26)) {
                leave(member);
                continue;
            }
            if (member.dive == null) {
                double angle = member.angle + age * 0.16D;
                double wide = Math.min(radius, 0.4D + age * 0.12D);
                Location to = centre.get().add(Math.cos(angle) * wide, 2.0D + Math.sin(age * 0.2D + member.angle * 3) * 0.7D,
                    Math.sin(angle) * wide);
                step(member, to);
                if (age >= member.leavesAt) {
                    if (victim == null) {
                        leave(member);
                    } else {
                        // Aimed once: stepping aside is enough to dodge a dive.
                        member.dive = victim.getLocation().add(0.0D, 1.0D, 0.0D).toVector().subtract(member.at.toVector())
                            .normalize().multiply(0.72D);
                    }
                }
                continue;
            }
            Location to = member.at.clone().add(member.dive);
            if (!Ground.loaded(to) || !to.getBlock().isPassable()) {
                leave(member);
                continue;
            }
            step(member, to);
            for (Player player : owner.playersNear(to, 2.6D)) {
                if (player.getLocation().add(0.0D, 0.9D, 0.0D).distanceSquared(to) < 1.3D) {
                    bite.accept(player);
                    leave(member);
                    break;
                }
            }
        }
        return !members.isEmpty();
    }

    private void step(Member member, Location to) {
        Vector way = to.toVector().subtract(member.at.toVector());
        if (way.lengthSquared() > 1.0E-4D) {
            to.setDirection(way);
        }
        member.at = to;
        member.bird.move(to, age);
    }

    private void leave(Member member) {
        Fx.burst(member.at, org.bukkit.Particle.SMOKE, 4, 0.1D, 0.02D);
        member.bird.vanish();
        members.remove(member);
    }

    @Override
    public void end() {
        members.forEach(member -> member.bird.vanish());
        members.clear();
    }

    /** A crow from three boxes that beats its wings. */
    private static final class Crow implements Bird {
        private static final Vector3f BODY = new Vector3f(0.24F, 0.2F, 0.46F);
        private static final Vector3f WING = new Vector3f(0.44F, 0.05F, 0.28F);
        private final Encounter owner;
        private final List<BlockDisplay> parts = new ArrayList<>();

        Crow(Encounter owner, Location at) {
            this.owner = owner;
            parts.add(owner.block(at, Material.BLACK_WOOL, new Vector3f(BODY), false));
            parts.add(owner.block(at, Material.BLACK_CONCRETE, new Vector3f(WING), false));
            parts.add(owner.block(at, Material.BLACK_CONCRETE, new Vector3f(WING), false));
            parts.forEach(part -> part.setTeleportDuration(2));
        }

        @Override public void move(Location to, int age) {
            float yaw = (float) -Math.toRadians(to.getYaw());
            float pitch = (float) Math.toRadians(to.getPitch());
            Location flat = to.clone();
            flat.setYaw(0.0F);
            flat.setPitch(0.0F);
            parts.forEach(part -> part.teleport(flat));
            if (age % 2 != 0) {
                return;
            }
            Quaternionf facing = new Quaternionf().rotateY(yaw).rotateX(pitch);
            shape(parts.get(0), facing, new Vector3f(), BODY);
            float beat = (float) Math.sin(age * 0.9D) * 0.7F;
            shape(parts.get(1), new Quaternionf(facing).rotateZ(beat), new Vector3f(0.32F, 0.05F, 0.0F), WING);
            shape(parts.get(2), new Quaternionf(facing).rotateZ(-beat), new Vector3f(-0.32F, 0.05F, 0.0F), WING);
        }

        private static void shape(BlockDisplay part, Quaternionf rotation, Vector3f middle, Vector3f size) {
            Vector3f corner = rotation.transform(new Vector3f(middle).sub(new Vector3f(size).mul(0.5F)));
            part.setInterpolationDelay(0);
            part.setInterpolationDuration(2);
            part.setTransformation(new Transformation(corner, rotation, new Vector3f(size), new Quaternionf()));
        }

        @Override public void vanish() { parts.forEach(owner::discard); }
        @Override public boolean alive() { return parts.get(0).isValid(); }
    }
}

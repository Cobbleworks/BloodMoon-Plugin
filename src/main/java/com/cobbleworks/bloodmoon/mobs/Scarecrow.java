package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Effect;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Flock;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.encounter.Spell;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Stance;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

/** Hangs on his post and comes closer whenever nobody looks. Slow, heavy, and readable. */
public final class Scarecrow extends Encounter {

    private static final double DRAIN_RANGE = 9.0D;
    private static final double DRAIN_BREAK_DAMAGE = 12.0D;
    private static final double DRAIN_HEAL_CAP = 0.10D;
    private static final double CREEP_STEP = 0.26D;
    private static final double SNEAK_ATTACK_BONUS = 1.5D;

    private final Spell reap;
    private boolean hung = true;
    /** Part of a Silent Field: stays on the post until someone hits it. */
    private boolean patient;
    private boolean drinking;
    private double drained;
    private BlockDisplay face;

    public Scarecrow(BloodMoonPlugin plugin, Location home, Player target, boolean variant) {
        super(plugin, EnemyKind.SCARECROW, home, target, variant);
        reap = spell("Reap").cooldown(130).weight(14).range(0, 5).windUp(24, Stance.THROW).strike(10, Stance.SLASH).recovery(28)
            .locksAim().sound(Sound.ITEM_TRIDENT_RETURN, 0.5F).onWind(this::showReap).onStrike(this::reap);
        spell("Harvest Drain").cooldown(320).weight(11).range(0, DRAIN_RANGE).windUp(22, Stance.CROUCH).strike(100, Stance.HORN)
            .recovery(20).breaksAt(DRAIN_BREAK_DAMAGE).sound(Sound.BLOCK_ROOTED_DIRT_BREAK, 0.6F)
            .onStart(() -> {
                drinking = false;
                drained = 0.0D;
            }).onWind(tick -> Fx.crumbs(at().add(0, 0.1, 0), Material.ROOTED_DIRT, 4, 0.4D)).onHold(this::drain);
        spell("Crowstorm").cooldown(300).weight(11).range(0, 20).blind().windUp(24, Stance.THROW).strike(12, Stance.BOW)
            .recovery(22).sound(Sound.ENTITY_PARROT_IMITATE_PHANTOM, 0.6F).onStart(() -> self.spin(24.0F))
            .onStrike(this::crows).onEnd(() -> self.spin(0.0F));
        spell("Fear").cooldown(320).weight(9).range(3, 14).windUp(30, Stance.BOW).strike(8, Stance.BOW).recovery(22)
            .sound(Sound.ENTITY_GHAST_SCREAM, 0.5F).onStart(this::raiseFace).onWind(this::holdFace).onStrike(this::fear)
            .onEnd(this::dropFace);
        spell("Bonfire").cooldown(260).weight(10).range(0, 14).windUp(20, Stance.CROUCH).strike(26, Stance.THROW).recovery(26)
            .locksAim().sound(Sound.ITEM_FIRECHARGE_USE, 0.6F)
            .onWind(tick -> Fx.burst(at().add(0, 0.2, 0), Particle.FLAME, 3, 0.4D, 0.01D)).onStrike(this::bonfire);
    }

    /** Turns this one into the real scarecrow of a Silent Field. */
    public Scarecrow inField() {
        patient = true;
        partOfEvent();
        return this;
    }

    public boolean isHung() { return hung; }

    // ─── On the post ─────────────────────────────────────────────────────────

    @Override
    protected void enter() {
        if (!emerge(home)) {
            return;
        }
        self.rig().show(Looks.SCYTHE, false);
        if (target != null) {
            self.face(target.getLocation());
        }
        self.hold(home);
    }

    @Override
    protected boolean script() {
        if (!hung) {
            return false;
        }
        LivingEntity body = body();
        body.setRotation(body.getLocation().getYaw(), 38.0F);
        if (patient || target == null) {
            return true;
        }
        if (distance(target) < 3.6D) {
            wake(true);
        } else if (!isWatched(at(), plugin) && age > 30) {
            Location next = creep(at(), target.getLocation(), 3.0D);
            if (next != null) {
                self.hold(next);
                body.setRotation(next.getYaw(), 38.0F);
                if (age % 14 == 0) {
                    Fx.sound(next, Sound.BLOCK_WOOD_STEP, 0.35F, 0.6F);
                }
            }
        }
        return true;
    }

    /** One small step towards a place, or null when there is no way. */
    public static Location creep(Location from, Location to, double stopAt) {
        Vector way = to.toVector().subtract(from.toVector()).setY(0);
        if (way.length() <= stopAt) {
            return null;
        }
        Location next = Ground.stand(from.clone().add(way.normalize().multiply(CREEP_STEP)), 2);
        if (next != null) {
            next.setDirection(way);
        }
        return next;
    }

    /** Whether any player nearby has this spot on screen. */
    public static boolean isWatched(Location spot, BloodMoonPlugin plugin) {
        Location middle = spot.clone().add(0, 1.4, 0);
        for (Player player : spot.getWorld().getPlayers()) {
            if (!canFight(player) || player.getLocation().distanceSquared(spot) > 48 * 48) {
                continue;
            }
            Vector to = middle.toVector().subtract(player.getEyeLocation().toVector());
            if (looksAt(player.getEyeLocation().getDirection(), to) && Ground.sees(player.getEyeLocation(), middle)) {
                return true;
            }
        }
        return false;
    }

    /** True inside the usual field of view, with some room for wide settings. */
    static boolean looksAt(Vector gaze, Vector to) {
        return to.lengthSquared() < 0.01D || gaze.clone().normalize().dot(to.clone().normalize()) > 0.42D;
    }

    /** Comes off the post. */
    public void wake(boolean strikesAtOnce) {
        if (!hung || self == null) {
            return;
        }
        hung = false;
        self.release();
        self.rig().shed(Looks.POST);
        self.rig().show(Looks.SCYTHE, true);
        later(50, () -> self.rig().fade());
        carry(Stance.CHARGE);
        Fx.sound(at(), Sound.BLOCK_WOOD_BREAK, 1.0F, 0.5F);
        Fx.sound(at(), Sound.ENTITY_PARROT_IMITATE_RAVAGER, 1.0F, 0.5F);
        Fx.crumbs(at().add(0, 1, 0), Material.HAY_BLOCK, 40, 0.6D);
        if (strikesAtOnce) {
            cast(reap);
        }
    }

    /** A crow that leaves a false scarecrow. It only flies away. */
    public void releaseCrow(Location from) {
        Fx.sound(from, Sound.ENTITY_PARROT_FLY, 0.9F, 0.6F);
        run(Flock.crows(this, 1, 2.0D, from::clone, () -> null, player -> { }));
    }

    /** What is left of a false scarecrow goes for the one who struck it. */
    public void burstIntoCrows(Location from, Player attacker) {
        Fx.sound(from, Sound.ENTITY_PARROT_IMITATE_PHANTOM, 1.0F, 0.7F);
        run(Flock.crows(this, 5, 1.8D, from::clone, () -> attacker, player -> {
            if (hurt(player, 2.5D)) {
                give(player, PotionEffectType.BLINDNESS, 25, 0);
            }
        }));
    }

    // ─── Spells ──────────────────────────────────────────────────────────────

    private void showReap(int tick) {
        if (tick % 3 != 0) {
            return;
        }
        Location from = at();
        Vector front = from.getDirection().setY(0).normalize();
        for (int i = -5; i <= 5; i++) {
            Fx.dust(from.clone().add(front.clone().rotateAroundY(i * 0.24D).multiply(4.8D)).add(0, 0.15, 0), Fx.WARNING, 1.4F,
                1, 0.0D);
        }
    }

    private void reap() {
        Location from = at();
        Vector front = from.getDirection().setY(0).normalize();
        Fx.sound(from, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2F, 0.5F);
        for (int i = -4; i <= 4; i++) {
            Fx.burst(from.clone().add(front.clone().rotateAroundY(i * 0.3D).multiply(3.2D)).add(0, 1, 0), Particle.SWEEP_ATTACK, 1,
                0.0D, 0.0D);
        }
        for (Player player : playersNear(from, 4.9D)) {
            Vector to = player.getLocation().toVector().subtract(from.toVector()).setY(0);
            if ((to.lengthSquared() < 1.0D || to.normalize().dot(front) > 0.3D) && hurt(player, phase > 1 ? 10.0D : 8.5D)) {
                shove(player, from, 0.8D);
                if (variant) {
                    plugin.getBleedEffect().applyBleed(player);
                }
            }
        }
    }

    private void drain(int tick) {
        List<Player> held = playersNear(at(), DRAIN_RANGE).stream().filter(this::canSee).toList();
        if (held.isEmpty()) {
            if (drinking) {
                finishCast(true);
            } else if (tick > 25) {
                endStrike();
            }
            return;
        }
        drinking = true;
        double landed = 0.0D;
        for (Player victim : held) {
            Fx.stream(victim.getLocation().add(0, 1.1, 0), hand(), Fx.ACID, tick);
            if (tick % 10 == 9) {
                landed += hurtBy(victim, phase > 1 ? 2.0D : 1.5D);
            }
        }
        if (landed > 0.0D) {
            double heal = drainHeal(landed, drained, maxHealth());
            drained += heal;
            heal(heal);
        }
        if (tick % 20 == 0) {
            Fx.sound(at(), Sound.BLOCK_SCULK_CATALYST_BLOOM, 0.7F, 1.2F);
        }
    }

    static double drainHeal(double landedDamage, double alreadyHealed, double maxHealth) {
        return Math.max(0.0D, Math.min(landedDamage * 0.5D, maxHealth * DRAIN_HEAL_CAP - alreadyHealed));
    }

    private void crows() {
        self.rig().show(Looks.CROW, false);
        Fx.sound(at(), Sound.ENTITY_PARROT_FLY, 1.0F, 0.5F);
        run(Flock.crows(this, phase > 1 ? 9 : 6, 3.0D, this::at, () -> target, player -> {
            if (hurt(player, 3.0D)) {
                give(player, PotionEffectType.BLINDNESS, 30, 0);
            }
        }));
        later(140, () -> self.rig().show(Looks.CROW, true));
    }

    private void raiseFace() { face = block(faceSpot(), Material.JACK_O_LANTERN, 0.3F); }

    private Location faceSpot() {
        Location spot = at().add(0, 2.9, 0).add(at().getDirection().setY(0).multiply(0.9D));
        spot.setYaw(0.0F);
        spot.setPitch(0.0F);
        return spot;
    }

    private void holdFace(int tick) {
        face.teleport(faceSpot());
        if (tick % 5 == 0) {
            resize(face, new Vector3f(0.3F + tick * 0.07F), 5);
        }
        Fx.burst(faceSpot(), Particle.SOUL_FIRE_FLAME, 1, 0.7D, 0.01D);
    }

    /** Only those who keep staring are harmed: look away before the mouth opens. */
    private void fear() {
        Location spot = faceSpot();
        Fx.sound(spot, Sound.ENTITY_WARDEN_ROAR, 1.0F, 1.4F);
        Fx.burst(spot, Particle.SOUL, 50, 1.0D, 0.15D);
        for (Player player : playersNear(at(), 15.0D)) {
            Vector to = spot.toVector().subtract(player.getEyeLocation().toVector());
            if (looksAt(player.getEyeLocation().getDirection(), to) && canSee(player) && hurt(player, 5.0D)) {
                give(player, PotionEffectType.DARKNESS, 80, 0);
                give(player, PotionEffectType.SLOWNESS, 60, 1);
            }
        }
    }

    private void dropFace() {
        if (face != null) {
            discard(face);
            face = null;
        }
    }

    /** High jump, then a ring of fire that has to be jumped over. Nothing really burns. */
    private void bonfire() {
        Location goal = target == null ? at() : target.getLocation();
        leap(goal, 5.0D, 22, Stance.THROW, tick -> {
            if (tick % 2 == 0) {
                Fx.burst(at(), Particle.FLAME, 3, 0.2D, 0.01D);
            }
        }, () -> {
            Location spot = at();
            Fx.sound(spot, Sound.ENTITY_GENERIC_EXPLODE, 0.8F, 0.7F);
            blast(spot, 1.8D, 5.0D, 0.6D);
            burnOutwards(spot);
            if (phase > 1) {
                later(18, () -> burnOutwards(spot));
            }
        });
    }

    private void burnOutwards(Location spot) {
        double[] reach = {0.8D};
        run(() -> {
            Fx.ring(spot, reach[0], variant ? Particle.SOUL_FIRE_FLAME : Particle.FLAME);
            reach[0] += 0.36D;
            return reach[0] < 8.0D;
        });
        wave(spot, 8.0D, 0.36D, Fx.WARNING, player -> {
            if (hurt(player, 5.0D)) {
                player.setFireTicks(Math.max(player.getFireTicks(), 40));
            }
        });
    }

    // ─── Reactions ───────────────────────────────────────────────────────────

    @Override
    protected double onIncoming(Player attacker, double damage) {
        if (!hung) {
            return damage;
        }
        wake(false);
        stagger(patient ? 80 : 20);
        return damage * SNEAK_ATTACK_BONUS;
    }

    @Override
    protected int phaseFor(double healthShare) { return healthShare <= 0.4D ? 2 : 1; }

    /** His hat catches fire and he stops holding back. */
    @Override
    protected void onPhase(int entered) {
        Fx.sound(at(), Sound.ITEM_FIRECHARGE_USE, 1.0F, 0.7F);
        run((Effect) () -> {
            if (age % 2 == 0 && self != null) {
                Fx.burst(at().add(0, 2.15, 0), Particle.FLAME, 2, 0.28D, 0.01D);
                Fx.burst(at().add(0, 2.4, 0), Particle.SMOKE, 1, 0.2D, 0.01D);
            }
            return true;
        });
    }

    @Override
    protected boolean showsBar() { return !hung; }

    @Override
    protected double haste() { return phase > 1 ? 0.75D : 1.0D; }

    @Override
    protected double meleeDamage() { return 4.5D; }

    @Override
    protected double meleeReach() { return 3.2D; }

    @Override
    protected float walkSpeed() { return phase > 1 ? 1.1F : 0.95F; }
}

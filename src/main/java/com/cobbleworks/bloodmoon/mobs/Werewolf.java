package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Stance;
import com.cobbleworks.bloodmoon.util.ServerAttributes;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** The one that keeps up with you: leaps, claws, a pack, and all fours near the end. */
public final class Werewolf extends Encounter {

    private static final int MAX_PACK = 3;

    private final List<Wolf> pack = new ArrayList<>();
    private Player prey;
    private int frenzy;
    private boolean feral;
    private boolean leftNext;

    public Werewolf(BloodMoonPlugin plugin, Location home, Player target, boolean variant) {
        super(plugin, EnemyKind.WEREWOLF, home, target, variant);
        spell("Pounce").cooldown(140).weight(14).range(5, 16).windUp(18, Stance.CROUCH).strike(18, Stance.PRONE).recovery(20)
            .locksAim().sound(Sound.ENTITY_WOLF_GROWL, 0.6F).onStrike(this::pounce);
        spell("Rending Claws").cooldown(110).weight(15).range(0, 4).windUp(12, Stance.BLOCK).strike(24, Stance.SLASH).recovery(18)
            .sound(Sound.ENTITY_WOLF_GROWL, 0.9F).onStart(() -> claws(true)).onHold(this::claw).onEnd(() -> claws(false));
        spell("Bite").cooldown(170).weight(10).range(0, 3.6).windUp(16, Stance.AIM).strike(6, Stance.AIM).recovery(22)
            .sound(Sound.ENTITY_WOLF_PANT, 0.5F).onStrike(this::bite);
        spell("Bone Slam").cooldown(220).weight(11).range(0, 7).blind().windUp(26, Stance.THROW).strike(12, Stance.CROUCH)
            .recovery(28).sound(Sound.ENTITY_RAVAGER_ROAR, 0.8F).onStrike(this::slam);
        spell("Moon Howl").cooldown(420).weight(9).range(0, 24).blind().windUp(34, Stance.SPY).strike(16, Stance.SPY).recovery(16)
            .locksAim().sound(Sound.ENTITY_WOLF_AMBIENT, 0.4F).onWind(this::drawBreath).onStrike(this::howl);
        spell("Wolf Pack").cooldown(480).weight(9).range(0, 24).blind().windUp(24, Stance.HORN).strike(10, Stance.HORN).recovery(18)
            .when(() -> living() == 0).sound(Sound.ENTITY_WOLF_AMBIENT, 0.6F).onStrike(this::callPack);
    }

    /** The leader of a Wild Hunt goes for one player and whoever defends them. */
    public Werewolf hunting(Player marked) {
        prey = marked;
        partOfEvent();
        return this;
    }

    @Override
    protected boolean wants(Player player) {
        return prey == null || player.equals(prey) || fighters().contains(player.getUniqueId());
    }

    @Override
    protected void enter() {
        if (emerge(home)) {
            claws(false);
            self.rig().show(Looks.EYES, false);
            Fx.sound(home, Sound.ENTITY_WOLF_AMBIENT, 1.4F, 0.4F);
            Fx.burst(home.clone().add(0, 1, 0), Particle.LARGE_SMOKE, 20, 0.5D, 0.03D);
        }
    }

    @Override
    protected boolean script() {
        if (frenzy > 0) {
            frenzy--;
            if (frenzy % 8 == 0) {
                Fx.dust(at().add(0, 1.2, 0), Fx.BLOOD, 1.0F, 2, 0.4D);
            }
        }
        return false;
    }

    private void claws(boolean out) {
        if (self != null && self.rig() != null) {
            self.rig().show(Looks.CLAWS, out);
        }
    }

    // ─── Spells ──────────────────────────────────────────────────────────────

    private void pounce() {
        if (target == null) {
            return;
        }
        List<Player> struck = new ArrayList<>();
        Fx.sound(at(), Sound.ENTITY_RAVAGER_ATTACK, 1.0F, 1.3F);
        leap(target.getLocation(), 1.4D, 13, Stance.PRONE, tick -> {
            for (Player player : playersNear(at(), 1.6D)) {
                if (!struck.contains(player)) {
                    struck.add(player);
                    tear(player, 6.0D, 0.5D);
                }
            }
        }, () -> {
            Fx.crumbs(at().add(0, 0.1, 0), Material.COARSE_DIRT, 24, 0.6D);
            Fx.sound(at(), Sound.ENTITY_GENERIC_BIG_FALL, 1.0F, 0.8F);
            if (feral && target != null && random.nextBoolean()) {
                later(8, this::pounceAgain);
            }
        });
    }

    private void pounceAgain() {
        if (!isCasting() && !isStaggered() && target != null && distance(target) > 3.0D) {
            pounce();
        }
    }

    private void claw(int tick) {
        if (tick % 8 != 0) {
            return;
        }
        self.take(leftNext ? Stance.SLASH_LEFT : Stance.SLASH);
        leftNext = !leftNext;
        Location from = at();
        Vector front = from.getDirection().setY(0).normalize();
        Fx.sound(from, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 0.8F);
        for (int i = -2; i <= 2; i++) {
            Location mark = from.clone().add(front.clone().rotateAroundY(i * 0.28D).multiply(2.3D)).add(0, 1.2D + i * (leftNext ? 0.2D : -0.2D), 0);
            Fx.dust(mark, Fx.BLOOD, 1.2F, 2, 0.05D);
        }
        for (Player player : playersNear(from, 3.4D)) {
            Vector to = player.getLocation().toVector().subtract(from.toVector()).setY(0);
            if (to.lengthSquared() < 1.0D || to.normalize().dot(front) > 0.4D) {
                // Three quick hits would otherwise be swallowed by the usual half second of immunity.
                player.setNoDamageTicks(0);
                tear(player, 3.0D, 0.15D);
            }
        }
        if (target != null && distance(target) > 2.4D) {
            Location step = Ground.reach(at(), at().add(front.multiply(1.2D)));
            self.place(step.setDirection(from.getDirection()));
        }
    }

    private void bite() {
        if (target == null || distance(target) > 3.8D) {
            Fx.sound(at(), Sound.ENTITY_EVOKER_FANGS_ATTACK, 0.8F, 0.7F);
            return;
        }
        Fx.sound(at(), Sound.ENTITY_EVOKER_FANGS_ATTACK, 1.0F, 0.9F);
        double landed = hurtBy(target, 6.0D);
        if (landed > 0.0D) {
            plugin.getBleedEffect().applyBleed(target);
            heal(landed * 0.5D);
        }
    }

    private void slam() {
        Location spot = at();
        Fx.sound(spot, Sound.ENTITY_GENERIC_EXPLODE, 0.8F, 0.6F);
        Fx.crumbs(spot.clone().add(0, 0.1, 0), Material.COARSE_DIRT, 60, 1.0D);
        for (int i = 0; i < 9; i++) {
            double angle = i * Math.PI * 2 / 9;
            var spike = vanish(block(spot.clone().add(Math.cos(angle) * 2.0D, 0, Math.sin(angle) * 2.0D), Material.BONE_BLOCK,
                new org.joml.Vector3f(0.22F, 0.1F, 0.22F), false), 24);
            resize(spike, new org.joml.Vector3f(0.22F, 1.4F, 0.22F), 4);
        }
        blast(spot, 2.4D, 6.0D, 0.7D);
        wave(spot, 7.0D, 0.4D, Fx.GOLD, player -> {
            if (hurt(player, 5.0D)) {
                player.setVelocity(new Vector(0, 0.55D, 0));
            }
        });
    }

    private void drawBreath(int tick) {
        self.face(at().add(at().getDirection().setY(0).multiply(4)).add(0, 7, 0));
        if (tick % 6 == 0) {
            Fx.ring(at(), 6.0D - tick * 0.15D, Fx.GOLD, 1.0F, 1.0D);
        }
    }

    private void howl() {
        Fx.sound(at(), Sound.ENTITY_WOLF_AMBIENT, 2.0F, 0.35F);
        Fx.sound(at(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5F, 1.5F);
        for (int i = 1; i <= 10; i += 3) {
            Fx.ring(at().add(0, 1.6, 0), i, Fx.GOLD, 1.4F, 1.0D);
        }
        frenzy = 200;
        living();
        pack.forEach(wolf -> wolf.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 1)));
        for (Player player : playersNear(at(), 10.0D)) {
            give(player, PotionEffectType.WEAKNESS, 80, 0);
            if (variant) {
                give(player, PotionEffectType.DARKNESS, 80, 0);
            }
        }
    }

    private int living() {
        pack.removeIf(wolf -> !wolf.isValid());
        return pack.size();
    }

    private void callPack() { summon(phase > 1 ? MAX_PACK : 2); }

    /** Brings wolves in from the side and sends them at the current target. */
    public void summon(int count) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            Location spot = Ground.stand(at().add(Math.cos(angle) * 5, 0, Math.sin(angle) * 5), 4);
            if (spot == null) {
                continue;
            }
            pack.add(spot.getWorld().spawn(spot, Wolf.class, wolf -> {
                own(wolf);
                wolf.setAdult();
                wolf.setAngry(true);
                var health = wolf.getAttribute(ServerAttributes.maxHealth());
                if (health != null) {
                    health.setBaseValue(10.0D);
                }
                wolf.setHealth(10.0D);
                var attack = wolf.getAttribute(ServerAttributes.attackDamage());
                if (attack != null) {
                    attack.setBaseValue(3.0D);
                }
                wolf.setTarget(target);
            }));
            Fx.burst(spot.add(0, 0.5, 0), Particle.LARGE_SMOKE, 12, 0.3D, 0.02D);
        }
        int[] tick = {0};
        run(() -> {
            if (++tick[0] % 40 == 0 && target != null) {
                pack.stream().filter(Wolf::isValid).forEach(wolf -> {
                    wolf.setAngry(true);
                    wolf.setTarget(target);
                });
            }
            return living() > 0;
        });
    }

    private void tear(Player player, double damage, double push) {
        if (hurt(player, damage)) {
            shove(player, at(), push);
            if (random.nextDouble() < plugin.getConfigManager().getBleedChance()) {
                plugin.getBleedEffect().applyBleed(player);
            }
        }
    }

    // ─── Reactions ───────────────────────────────────────────────────────────

    @Override
    protected int phaseFor(double healthShare) { return healthShare <= 0.25D ? 3 : healthShare <= 0.6D ? 2 : 1; }

    @Override
    protected void onPhase(int entered) {
        if (entered == 2) {
            self.rig().show(Looks.EYES, true);
            Fx.sound(at(), Sound.ENTITY_WOLF_GROWL, 1.4F, 0.5F);
            return;
        }
        // Feral: drops onto all fours and hardly pauses any more.
        feral = true;
        carry(Stance.PRONE);
        Fx.sound(at(), Sound.ENTITY_RAVAGER_ROAR, 1.2F, 0.9F);
        Fx.dust(at().add(0, 1, 0), Fx.BLOOD, 1.8F, 40, 0.7D);
    }

    @Override
    protected double haste() { return (feral ? 0.65D : 1.0D) * (frenzy > 0 ? 0.75D : 1.0D); }

    @Override
    protected float walkSpeed() { return feral ? 1.55F : frenzy > 0 ? 1.4F : 1.2F; }

    @Override
    protected int meleeInterval() { return feral ? 16 : 22; }

    @Override
    protected void onMelee(Player victim) {
        if (random.nextDouble() < plugin.getConfigManager().getBleedChance() * 0.5D) {
            plugin.getBleedEffect().applyBleed(victim);
        }
    }

    @Override
    protected void onDeath() { clearPack(); }

    @Override
    protected void onClose() { clearPack(); }

    private void clearPack() {
        pack.stream().filter(Wolf::isValid).forEach(wolf ->
            Fx.burst(wolf.getLocation().add(0, 0.5, 0), Particle.LARGE_SMOKE, 8, 0.2D, 0.02D));
        pack.forEach(this::discard);
        pack.clear();
    }
}

package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Stance;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Rabbit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

/** A show that turns nasty: every trick is announced, and every one of them can be dodged. */
public final class Clown extends Encounter {

    private static final Color[] CONFETTI = {Fx.GOLD, Fx.VIOLET, Color.fromRGB(255, 90, 160), Fx.SOUL, Fx.ACID};
    private static final Material[] BALLS = {Material.RED_WOOL, Material.YELLOW_WOOL, Material.LIME_WOOL,
        Material.LIGHT_BLUE_WOOL, Material.MAGENTA_WOOL, Material.ORANGE_WOOL};
    private static final double CAUGHT_DAMAGE = 10.0D;

    private final List<BlockDisplay> balls = new ArrayList<>();
    private Display prop;
    private boolean performing = true;
    private boolean playingDead;
    private boolean usedFakeDeath;
    private double hitsWhileDead;

    public Clown(BloodMoonPlugin plugin, Location home, Player target, boolean variant) {
        super(plugin, EnemyKind.CLOWN, home, target, variant);
        spell("Firework Volley").cooldown(180).weight(13).range(5, 20).windUp(20, Stance.THROW).strike(24, Stance.THROW)
            .recovery(18).sound(Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7F).onHold(this::fireworks);
        spell("Bunny Bombs").cooldown(300).range(4, 16).windUp(18, Stance.THROW).strike(8, Stance.SLASH).recovery(18)
            .sound(Sound.ENTITY_RABBIT_JUMP, 0.7F).onStrike(this::bunnies);
        spell("Juggle").cooldown(200).weight(12).range(3, 16).windUp(36, Stance.BLOCK).strike(34, Stance.HORN_LEFT).recovery(22)
            .breaksAt(12).sound(Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 0.8F).onStart(this::takeBalls).onWind(this::juggle)
            .onHold(this::throwBalls).onEnd(this::dropBalls);
        spell("Duck Inferno").cooldown(320).weight(8).range(4, 16).windUp(20, Stance.HORN).strike(8, Stance.SLASH).recovery(20)
            .sound(Sound.ENTITY_CHICKEN_AMBIENT, 0.6F).onStrike(this::duck);
        spell("Bait Gift").cooldown(360).weight(7).range(3, 16).windUp(16, Stance.CROUCH).strike(6, Stance.CROUCH).recovery(12)
            .sound(Sound.BLOCK_NOTE_BLOCK_CHIME, 1.6F).onStrike(this::gift);
        spell("Anvil Drop").cooldown(200).weight(12).range(0, 20).windUp(16, Stance.SPY).strike(34, Stance.SPY).recovery(14)
            .sound(Sound.BLOCK_ANVIL_PLACE, 1.6F).onStrike(() -> anvil(target))
            .onHold(tick -> {
                if (tick == 14 && phase > 1) {
                    anvil(target);
                }
            });
        spell("Big Reveal").cooldown(260).weight(10).range(0, 5).windUp(30, Stance.THROW).strike(8, Stance.SLASH).recovery(28)
            .locksAim().sound(Sound.ENTITY_ILLUSIONER_PREPARE_BLINDNESS, 1.2F).onStart(this::raiseProp).onWind(this::holdProp)
            .onStrike(this::swingProp).onEnd(this::dropProp);
    }

    // ─── Before the fight ────────────────────────────────────────────────────

    @Override
    protected void enter() {
        Fx.sound(home, Sound.BLOCK_NOTE_BLOCK_BIT, 1.0F, 1.4F);
        confetti(home.clone().add(0, 1, 0), 40);
        emerge(home);
    }

    /** Until someone comes close or hits him, he only performs. */
    @Override
    protected boolean script() {
        if (playingDead) {
            return true;
        }
        if (!performing) {
            return false;
        }
        if (age % 40 == 1) {
            carry(random.nextBoolean() ? Stance.HORN_LEFT : Stance.HORN);
            Fx.sound(at(), Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 0.8F, 0.8F + random.nextFloat() * 0.8F);
            confetti(at().add(0, 2.4, 0), 8);
        }
        if (target != null) {
            self.face(target.getEyeLocation());
            if (age % 20 == 0 && distance(target) > plugin.getConfigManager().getClownSnapRadius() + 1.0D) {
                self.follow(target, 0.55F);
            }
            if (distance(target) <= plugin.getConfigManager().getClownSnapRadius() && age > 40) {
                snap();
            }
        }
        return performing;
    }

    private void snap() {
        performing = false;
        carry(Stance.IDLE);
        self.rig().shed("balloon");
        Fx.sound(at(), Sound.ENTITY_GENERIC_EXPLODE, 0.5F, 2.0F);
        Fx.sound(at(), Sound.ENTITY_WITCH_CELEBRATE, 1.0F, 1.5F);
        later(50, () -> self.rig().fade());
    }

    // ─── Spells ──────────────────────────────────────────────────────────────

    private void fireworks(int tick) {
        int shots = phase > 1 ? 4 : 3;
        if (tick % 6 != 0 || tick / 6 >= shots || target == null) {
            return;
        }
        Location goal = target.getLocation().add(random.nextDouble() * 3 - 1.5D, 0.1D, random.nextDouble() * 3 - 1.5D);
        rocket(goal);
    }

    private void rocket(Location goal) {
        Location from = at().add(0, 2.3, 0);
        Fx.sound(from, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.9F, 1.1F);
        warnFlight(goal, 2.4D, 26);
        shoot(item(from, new ItemStack(Material.FIREWORK_ROCKET), 0.9F), Shotmath.lob(from, goal, 26))
            .gravity(Shotmath.GRAVITY).radius(0.4D).trail(Fx.GOLD).onLand(spot -> {
                boom(spot, 2.6D, 5.0D);
                confetti(spot.clone().add(0, 0.8, 0), 30);
            });
    }

    /** Shows where something will land while it is still in the air. */
    private void warnFlight(Location goal, double radius, int ticks) {
        warn(goal, radius, ticks, Fx.WARNING, () -> { });
    }

    private void bunnies() {
        for (int i = 0; i < (phase > 1 ? 4 : 3); i++) {
            Vector toss = at().getDirection().setY(0).normalize().rotateAroundY((i - 1) * 0.5D).multiply(0.45D).setY(0.35D);
            Rabbit rabbit = at().getWorld().spawn(at().add(0, 1.4, 0), Rabbit.class, spawned -> {
                spawned.setRabbitType(variant ? Rabbit.Type.BLACK : Rabbit.Type.WHITE);
                own(spawned);
                spawned.setVelocity(toss);
            });
            plugin.getNPCManager().link(rabbit, (player, damage) -> {
                Fx.burst(rabbit.getLocation(), Particle.CLOUD, 8, 0.2D, 0.04D);
                Fx.sound(rabbit.getLocation(), Sound.ENTITY_RABBIT_DEATH, 0.8F, 1.3F);
                drop(rabbit);
            });
            int fuse = 64 + i * 8;
            repeat(1, fuse, tick -> {
                if (!rabbit.isValid()) {
                    return;
                }
                if (tick % 10 == 0 && target != null) {
                    rabbit.getPathfinder().moveTo(target, 1.7D);
                }
                if (tick % (tick > fuse - 24 ? 3 : 9) == 0) {
                    Fx.dust(rabbit.getLocation().add(0, 0.6, 0), Fx.WARNING, 1.0F, 2, 0.05D);
                    Fx.sound(rabbit.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.5F, 0.8F + tick * 0.015F);
                }
                if (tick == fuse - 1) {
                    boom(rabbit.getLocation(), 2.5D, 5.0D);
                    drop(rabbit);
                }
            });
            run(new com.cobbleworks.bloodmoon.encounter.Effect() {
                @Override public boolean tick() { return rabbit.isValid(); }
                @Override public void end() { drop(rabbit); }
            });
        }
    }

    private void drop(Rabbit rabbit) {
        plugin.getNPCManager().unlink(rabbit);
        discard(rabbit);
    }

    private void takeBalls() {
        int count = phase > 1 ? 6 : 4;
        for (int i = 0; i < count; i++) {
            BlockDisplay ball = block(at().add(0, 1.4, 0), BALLS[i], 0.32F);
            ball.setTeleportDuration(1);
            balls.add(ball);
        }
    }

    private void juggle(int tick) {
        for (int i = 0; i < balls.size(); i++) {
            double along = (tick * 0.05D + (double) i / balls.size()) % 1.0D;
            Vector side = at().getDirection().setY(0).normalize().rotateAroundY(Math.PI / 2);
            Location spot = at().add(side.multiply(Math.cos(along * Math.PI) * 0.7D));
            spot.add(at().getDirection().setY(0).multiply(0.5D)).add(0, 1.2D + Math.sin(along * Math.PI) * 1.6D, 0);
            spot.setYaw(0.0F);
            spot.setPitch(0.0F);
            balls.get(i).teleport(spot);
        }
        if (tick % 6 == 0) {
            Fx.sound(at(), Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 0.7F, 1.0F + tick % 18 * 0.05F);
        }
        if (tick % 12 == 6) {
            self.take(tick % 24 == 6 ? Stance.HORN_LEFT : Stance.BLOCK);
        }
    }

    private void throwBalls(int tick) {
        juggle(tick);
        if (tick % 5 != 0 || balls.isEmpty() || target == null) {
            return;
        }
        BlockDisplay ball = balls.removeLast();
        Vector way = target.getLocation().add(0, 1.0, 0).toVector().subtract(ball.getLocation().toVector()).normalize().multiply(0.8D);
        Fx.sound(at(), Sound.ENTITY_SNOWBALL_THROW, 0.9F, 1.2F);
        body().swingOffHand();
        shoot(ball, way).life(36).onHit(player -> {
            if (hurt(player, 3.0D)) {
                shove(player, at(), 0.35D);
            }
        }).onLand(spot -> Fx.sound(spot, Sound.ENTITY_SLIME_JUMP, 0.8F, 1.6F));
    }

    private void dropBalls() {
        balls.forEach(this::discard);
        balls.clear();
    }

    private void duck() {
        if (target == null) {
            return;
        }
        Location goal = target.getLocation();
        Location from = at().add(0, 2.2, 0);
        warnFlight(goal, 3.0D, 24);
        shoot(block(from, Material.YELLOW_CONCRETE, 0.6F), Shotmath.lob(from, goal, 24)).gravity(Shotmath.GRAVITY)
            .trail(Fx.GOLD).onLand(this::burningDuck);
    }

    private void burningDuck(Location spot) {
        Location base = Ground.stand(spot, 2) == null ? spot : Ground.stand(spot, 2);
        base.setYaw(0.0F);
        base.setPitch(0.0F);
        int life = 84;
        vanish(block(base.clone().add(0, 0.3, 0), Material.YELLOW_CONCRETE, new Vector3f(0.8F, 0.55F, 1.1F), true), life);
        vanish(block(base.clone().add(0, 0.8, 0.35), Material.YELLOW_WOOL, 0.5F), life);
        vanish(block(base.clone().add(0, 0.76, 0.68), Material.ORANGE_CONCRETE, new Vector3f(0.28F, 0.12F, 0.24F), true), life);
        Fx.sound(base, Sound.ENTITY_CHICKEN_HURT, 1.0F, 0.6F);
        Fx.sound(base, Sound.ITEM_FIRECHARGE_USE, 0.9F, 0.8F);
        double[] angle = {0.0D};
        repeat(2, life / 2, step -> {
            angle[0] += 0.11D;
            for (int arm = 0; arm < 3; arm++) {
                Vector way = new Vector(Math.cos(angle[0] + arm * Math.PI * 2 / 3), 0, Math.sin(angle[0] + arm * Math.PI * 2 / 3));
                for (double far = 0.8D; far < 4.4D; far += 0.45D) {
                    Location flame = base.clone().add(way.clone().multiply(far)).add(0, 0.35, 0);
                    flame.getWorld().spawnParticle(Particle.FLAME, flame, 1, 0.03, 0.03, 0.03, 0.0);
                }
                if (step % 5 == 0) {
                    for (Player player : playersNear(base, 4.6D)) {
                        Vector to = player.getLocation().toVector().subtract(base.toVector()).setY(0);
                        if (to.lengthSquared() < 0.8D || to.normalize().dot(way) > 0.93D) {
                            hurt(player, 2.0D);
                            player.setFireTicks(Math.max(player.getFireTicks(), 30));
                        }
                    }
                }
            }
        });
    }

    /** A wrapped present with something shiny on top. It is not a present. */
    private void gift() {
        Location spot = Ground.stand(at().add(at().getDirection().setY(0).multiply(1.4D)), 2);
        if (spot == null) {
            return;
        }
        spot.setYaw(0.0F);
        spot.setPitch(0.0F);
        List<Display> parts = List.of(block(spot.clone().add(0, 0.35, 0), Material.MAGENTA_WOOL, 0.7F),
            block(spot.clone().add(0, 0.36, 0), Material.YELLOW_WOOL, new Vector3f(0.18F, 0.74F, 0.74F), true),
            block(spot.clone().add(0, 0.36, 0), Material.YELLOW_WOOL, new Vector3f(0.74F, 0.74F, 0.18F), true),
            item(spot.clone().add(0, 1.2, 0), new ItemStack(Material.DIAMOND), 0.6F));
        parts.forEach(part -> vanish(part, 240));
        repeat(1, 238, tick -> {
            if (!parts.getFirst().isValid()) {
                return;
            }
            if (tick % 12 == 0) {
                Fx.dust(spot.clone().add(0, 1.2, 0), Fx.GOLD, 0.8F, 2, 0.2D);
                resize(parts.getFirst(), new Vector3f(0.7F, tick % 24 == 0 ? 0.62F : 0.74F, 0.7F), 10);
            }
            if (tick > 16 && !playersNear(spot, 1.7D).isEmpty()) {
                parts.forEach(this::discard);
                Fx.sound(spot, Sound.ENTITY_WITCH_CELEBRATE, 1.0F, 1.7F);
                confetti(spot.clone().add(0, 0.8, 0), 60);
                for (Player player : blast(spot, 2.4D, 4.0D, 0.0D)) {
                    player.setVelocity(new Vector(0, 0.85D, 0));
                    give(player, PotionEffectType.NAUSEA, 60, 0);
                }
            }
        });
    }

    private void anvil(Player victim) {
        if (victim == null) {
            return;
        }
        Location spot = victim.getLocation();
        spot.setYaw(0.0F);
        spot.setPitch(0.0F);
        Location ceiling = spot.clone().add(0, 11, 0);
        BlockDisplay anvil = block(ceiling, Material.ANVIL, 1.3F);
        Fx.sound(spot, Sound.ITEM_TRIDENT_RETURN, 1.0F, 0.6F);
        int fall = 26;
        vanish(anvil, fall + 34);
        warn(spot, 2.0D, fall, Fx.WARNING, () -> {
            Fx.sound(spot, Sound.BLOCK_ANVIL_LAND, 1.0F, 0.7F);
            Fx.crumbs(spot.clone().add(0, 0.2, 0), Material.STONE, 40, 0.8D);
            blast(spot, 2.0D, 8.0D, 0.4D);
        });
        repeat(1, fall + 1, tick -> {
            double along = (double) tick / fall;
            anvil.teleport(spot.clone().add(0, 0.65D + 10.4D * (1.0D - along * along), 0));
        });
    }

    /** Lifts a giant copy of what the player holds. The real item stays in the player's hand. */
    private void raiseProp() {
        ItemStack held = target == null ? null : target.getInventory().getItemInMainHand();
        prop = item(at().add(0, 3.2, 0), held == null || held.isEmpty() ? new ItemStack(Material.MACE) : held, 0.4F);
        resize(prop, new Vector3f(2.6F), 26);
    }

    private void holdProp(int tick) {
        prop.teleport(at().add(0, 3.2D + Math.sin(tick * 0.4D) * 0.1D, 0));
        Location front = at();
        for (int i = -3; i <= 3 && tick % 3 == 0; i++) {
            Vector way = front.getDirection().setY(0).normalize().rotateAroundY(i * 0.3D);
            Fx.dust(front.clone().add(way.multiply(4.6D)).add(0, 0.15, 0), Fx.WARNING, 1.3F, 1, 0.0D);
        }
    }

    private void swingProp() {
        Location from = at();
        Vector front = from.getDirection().setY(0).normalize();
        Fx.sound(from, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 0.5F);
        for (Player player : playersNear(from, 5.0D)) {
            Vector to = player.getLocation().toVector().subtract(from.toVector()).setY(0);
            if (to.lengthSquared() < 1.0D || to.normalize().dot(front) > 0.45D) {
                if (hurt(player, 8.0D)) {
                    shove(player, from, 1.1D);
                }
            }
        }
        Display swung = prop;
        prop = null;
        vanish(swung, 12);
        repeat(1, 8, tick -> {
            Vector way = front.clone().rotateAroundY(1.2D - tick * 0.34D).multiply(2.8D);
            swung.teleport(from.clone().add(way).add(0, 1.4, 0));
            Fx.burst(from.clone().add(way).add(0, 1.2, 0), Particle.SWEEP_ATTACK, 1, 0.1D, 0.0D);
        });
    }

    private void dropProp() {
        if (prop != null) {
            discard(prop);
            prop = null;
        }
    }

    private void boom(Location spot, double radius, double damage) {
        Fx.burst(spot, Particle.EXPLOSION, 1, 0.0D, 0.0D);
        Fx.sound(spot, Sound.ENTITY_GENERIC_EXPLODE, 0.7F, 1.4F);
        blast(spot, radius, damage, 0.6D);
    }

    private void confetti(Location at, int amount) {
        for (int i = 0; i < amount; i++) {
            Fx.dust(at, CONFETTI[i % CONFETTI.length], 1.0F, 1, 0.9D);
        }
    }

    // ─── Fake death ──────────────────────────────────────────────────────────

    private void fakeDeath() {
        usedFakeDeath = true;
        playingDead = true;
        hitsWhileDead = 0.0D;
        finishCast(false);
        self.halt();
        self.take(Stance.LIE);
        Fx.sound(at(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 1.0F, 0.6F);
        later(8, () -> Fx.sound(at(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 1.0F, 0.5F));
        int[] tick = {0};
        run(() -> {
            if (!playingDead) {
                return false;
            }
            tick[0]++;
            if (tick[0] % 25 == 0) {
                // The tell: a corpse does not giggle.
                confetti(at().add(0, 0.5, 0), 3);
                Fx.sound(at(), Sound.ENTITY_WITCH_AMBIENT, 0.25F, 1.9F);
            }
            if (tick[0] > 120 || (tick[0] > 36 && !playersNear(at(), 2.3D).isEmpty())) {
                playingDead = false;
                self.take(Stance.BOW);
                Fx.sound(at(), Sound.ENTITY_WITCH_CELEBRATE, 1.2F, 1.8F);
                boom(at(), 3.0D, 6.0D);
                confetti(at().add(0, 1, 0), 60);
                later(12, () -> self.take(Stance.IDLE));
                return false;
            }
            return true;
        });
    }

    // ─── Reactions ───────────────────────────────────────────────────────────

    @Override
    protected void onHurt(Player attacker, double damage) {
        if (performing) {
            snap();
        }
        if (playingDead) {
            hitsWhileDead += damage;
            if (hitsWhileDead >= CAUGHT_DAMAGE) {
                playingDead = false;
                stagger(70);
            }
        } else if (!usedFakeDeath && health() - damage < maxHealth() * 0.6D && health() > damage) {
            fakeDeath();
        }
    }

    @Override
    protected boolean showsBar() { return !playingDead; }

    @Override
    protected int phaseFor(double healthShare) {
        return healthShare <= plugin.getConfigManager().getClownManicHpThreshold() ? 2 : 1;
    }

    /** Manic: the party hat pops off and the tricks come faster. */
    @Override
    protected void onPhase(int entered) {
        self.rig().shed(Looks.HAT);
        Fx.sound(at(), Sound.ENTITY_CHICKEN_EGG, 1.0F, 0.5F);
        Fx.sound(at(), Sound.ENTITY_WITCH_CELEBRATE, 1.0F, 0.7F);
        confetti(at().add(0, 2.2, 0), 50);
        later(60, () -> self.rig().fade());
    }

    @Override
    protected double haste() { return phase > 1 ? Math.max(0.5D, plugin.getConfigManager().getClownManicCooldownMultiplier()) : 1.0D; }

    @Override
    protected double keepsDistance() { return performing ? 0.0D : 6.0D; }

    @Override
    protected double meleeDamage() { return 3.0D; }

    @Override
    protected float walkSpeed() { return 1.2F; }
}

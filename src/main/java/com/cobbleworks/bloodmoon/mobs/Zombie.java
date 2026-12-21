package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.look.Stance;
import com.cobbleworks.bloodmoon.util.ServerAttributes;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.joml.Vector3f;

/** Climbs out of a grave, spreads infection, and does not stay down the first time. */
public final class Zombie extends Encounter {

    private static final int RISE_TICKS = 46;
    private static final double GRAVE_DEPTH = 1.8D;
    private static final double EARLY_BONUS = 1.5D;
    /** Damage needed to finish the collapsed body. */
    private static final double CORPSE_HEALTH = 15.0D;
    private static final int CORPSE_TICKS = 70;
    private static final int MAX_HORDE = 4;

    private final List<org.bukkit.entity.Zombie> horde = new ArrayList<>();
    private final Color venom;
    private int rising;
    private int down;
    private boolean roseAgain;
    private Location grasp;

    public Zombie(BloodMoonPlugin plugin, Location home, Player target, boolean variant) {
        super(plugin, EnemyKind.ZOMBIE, home, target, variant);
        venom = variant ? Fx.FROST : Fx.ACID;
        spell("Acid Spit").cooldown(150).weight(13).range(3, 14).windUp(18, Stance.CROUCH).strike(12, Stance.BOW).recovery(20)
            .sound(Sound.ENTITY_PLAYER_BURP, 0.5F).onWind(tick -> Fx.dust(at().add(0, 1.3, 0), venom, 1.0F, 2, 0.15D))
            .onHold(this::spit);
        spell("Grave Grasp").cooldown(220).weight(12).range(0, 14).windUp(26, Stance.CROUCH_THROW).strike(14, Stance.CROUCH)
            .recovery(22).sound(Sound.BLOCK_ROOTED_DIRT_BREAK, 0.5F).onStart(this::markGrave).onStrike(this::handsUp);
        spell("Charge Leap").cooldown(170).weight(12).range(4, 13).windUp(16, Stance.CROUCH).strike(18, Stance.BOW).recovery(24)
            .locksAim().sound(Sound.ENTITY_RAVAGER_ROAR, 1.3F).onStrike(this::charge);
        spell("Zombie Horde").cooldown(460).weight(9).range(0, 24).blind().windUp(28, Stance.THROW).strike(16, Stance.CROUCH)
            .recovery(24).when(() -> living() < 2).sound(Sound.ENTITY_ZOMBIE_AMBIENT, 0.5F).onStrike(this::callHorde);
    }

    // ─── Entrance ────────────────────────────────────────────────────────────

    @Override
    protected void enter() {
        Location grave = home.clone().subtract(0, GRAVE_DEPTH, 0);
        if (!emerge(grave)) {
            return;
        }
        rising = RISE_TICKS;
        self.hold(grave);
        self.take(Stance.THROW);
        mound(home, RISE_TICKS + 40);
    }

    /** Loose earth around a grave, made of the ground it stands on. */
    private void mound(Location at, int ticks) {
        Material ground = earth(at);
        for (int i = 0; i < 7; i++) {
            double angle = i * Math.PI * 2 / 7;
            BlockDisplay clod = vanish(block(at.clone().add(Math.cos(angle) * 0.75D, 0.02D, Math.sin(angle) * 0.75D), ground,
                0.1F), ticks + i * 3);
            clod.setBrightness(null);
            resize(clod, new Vector3f(0.42F, 0.24F + i % 3 * 0.1F, 0.42F), 20);
        }
    }

    private static Material earth(Location at) {
        Material below = at.getBlock().getRelative(BlockFace.DOWN).getType();
        return below.isSolid() && below.isBlock() ? below : Material.COARSE_DIRT;
    }

    @Override
    protected boolean script() {
        if (rising > 0) {
            rise();
            return true;
        }
        if (down > 0) {
            lieDown();
            return true;
        }
        return false;
    }

    private void rise() {
        rising--;
        double along = 1.0D - (double) rising / RISE_TICKS;
        self.hold(home.clone().subtract(0, GRAVE_DEPTH * (1.0D - along), 0));
        if (rising % 5 == 0) {
            Fx.crumbs(home.clone().add(0, 0.1, 0), earth(home), 16, 0.5D);
            Fx.sound(home, Sound.BLOCK_ROOTED_DIRT_BREAK, 0.9F, 0.5F + (float) along * 0.4F);
        }
        if (rising == RISE_TICKS / 2) {
            self.take(Stance.BOW);
        }
        if (rising == 0) {
            self.release();
            self.place(home);
            Fx.sound(home, Sound.ENTITY_ZOMBIE_AMBIENT, 1.2F, 0.5F);
            carry(Stance.BOW);
        }
    }

    // ─── Spells ──────────────────────────────────────────────────────────────

    private void spit(int tick) {
        if (tick % 4 != 0 || target == null) {
            return;
        }
        Location from = at().add(0, 1.5, 0).add(at().getDirection().setY(0).multiply(0.6D));
        from.setYaw(0.0F);
        from.setPitch(0.0F);
        double spread = tick / 4 == 0 ? 0.0D : 1.6D;
        Location goal = target.getLocation().add((random.nextDouble() - 0.5D) * 2 * spread, 0.2D,
            (random.nextDouble() - 0.5D) * 2 * spread);
        Fx.sound(from, Sound.ENTITY_LLAMA_SPIT, 1.0F, 0.6F);
        shoot(block(from, variant ? Material.PACKED_ICE : Material.SLIME_BLOCK, 0.34F), Shotmath.lob(from, goal, 16))
            .gravity(Shotmath.GRAVITY).trail(venom).onHit(player -> {
                if (hurt(player, 3.0D)) {
                    infect(player);
                }
            }).onLand(this::puddle);
    }

    private void infect(Player player) {
        if (variant) {
            player.setFreezeTicks(Math.max(player.getFreezeTicks(), 160));
            give(player, PotionEffectType.SLOWNESS, 60, 1);
        } else {
            plugin.getInfectionEffect().applyInfection(player);
        }
    }

    private void puddle(Location spot) {
        Fx.sound(spot, Sound.ENTITY_SLIME_SQUISH, 0.8F, 0.7F);
        repeat(5, 12, tick -> {
            Fx.dust(spot.clone().add(0, 0.1, 0), venom, 1.6F, 8, 0.55D);
            if (tick % 3 == 0) {
                playersNear(spot, 1.4D).forEach(player -> hurt(player, 1.0D));
            }
        });
    }

    private void markGrave() {
        grasp = target == null ? at() : target.getLocation();
        Location spot = grasp;
        warn(spot, 1.8D, 26, Fx.WARNING, () -> { });
        repeat(6, 4, tick -> Fx.crumbs(spot.clone().add(0, 0.1, 0), earth(spot), 14, 0.8D));
    }

    private void handsUp() {
        Location spot = grasp;
        spot.setYaw(0.0F);
        spot.setPitch(0.0F);
        Fx.sound(spot, Sound.ENTITY_SKELETON_HURT, 1.0F, 0.5F);
        for (int i = 0; i < 10; i++) {
            double angle = i * Math.PI * 2 / 10;
            BlockDisplay finger = vanish(block(spot.clone().add(Math.cos(angle) * 1.1D, 0, Math.sin(angle) * 1.1D),
                variant ? Material.BLUE_ICE : Material.BONE_BLOCK, new Vector3f(0.16F, 0.1F, 0.16F), false), 44);
            resize(finger, new Vector3f(0.16F, 1.5F + i % 3 * 0.4F, 0.16F), 5);
        }
        for (Player player : playersNear(spot, 1.9D)) {
            if (hurt(player, 4.0D)) {
                give(player, PotionEffectType.SLOWNESS, 36, 4);
            }
        }
    }

    private void charge() {
        if (target == null) {
            return;
        }
        leap(target.getLocation(), 1.6D, 14, Stance.BOW, tick -> { }, () -> {
            Location spot = at();
            Fx.sound(spot, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0F, 0.6F);
            Fx.crumbs(spot.clone().add(0, 0.1, 0), earth(spot), 50, 1.2D);
            Fx.ring(spot, 2.8D, venom, 1.6F, 1.0D);
            for (Player player : blast(spot, 2.8D, 6.0D, 0.6D)) {
                infect(player);
            }
        });
    }

    private int living() {
        horde.removeIf(zombie -> !zombie.isValid());
        return horde.size();
    }

    private void callHorde() {
        int room = Math.min(phase > 1 ? 4 : 3, MAX_HORDE - living());
        for (int i = 0; i < room; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            Location spot = Ground.stand(at().add(Math.cos(angle) * 3.5D, 0, Math.sin(angle) * 3.5D), 3);
            if (spot == null) {
                continue;
            }
            mound(spot, 50);
            org.bukkit.entity.Zombie risen = spot.getWorld().spawn(spot.clone().subtract(0, 1.6D, 0),
                org.bukkit.entity.Zombie.class, zombie -> {
                    own(zombie);
                    zombie.setAI(false);
                    zombie.setAdult();
                    zombie.setShouldBurnInDay(false);
                    zombie.setCanBreakDoors(false);
                    zombie.getEquipment().clear();
                    var health = zombie.getAttribute(ServerAttributes.maxHealth());
                    if (health != null) {
                        health.setBaseValue(12.0D);
                    }
                    zombie.setHealth(12.0D);
                });
            horde.add(risen);
            repeat(1, 30, tick -> {
                if (!risen.isValid()) {
                    return;
                }
                risen.teleport(spot.clone().subtract(0, 1.6D * (1.0D - (tick + 1) / 30.0D), 0));
                if (tick % 6 == 0) {
                    Fx.crumbs(spot.clone().add(0, 0.1, 0), earth(spot), 10, 0.4D);
                }
                if (tick == 29) {
                    risen.setAI(true);
                    risen.setTarget(target);
                }
            });
        }
    }

    // ─── Not dead yet ────────────────────────────────────────────────────────

    @Override
    protected boolean cheatsDeath() {
        if (roseAgain) {
            return false;
        }
        roseAgain = true;
        down = CORPSE_TICKS;
        finishCast(false);
        body().setHealth(Math.min(CORPSE_HEALTH, maxHealth()));
        self.halt();
        self.take(Stance.PRONE);
        Fx.sound(at(), Sound.ENTITY_ZOMBIE_DEATH, 1.0F, 0.6F);
        Fx.crumbs(at().add(0, 0.4, 0), Material.NETHER_WART_BLOCK, 40, 0.6D);
        return true;
    }

    private void lieDown() {
        down--;
        if (down % 14 == 0) {
            // The twitching gets louder: finish him, or fight him again.
            Fx.crumbs(at().add(0, 0.3, 0), Material.BONE_BLOCK, 10, 0.4D);
            Fx.sound(at(), Sound.ENTITY_SKELETON_AMBIENT, 1.0F, 0.6F + (CORPSE_TICKS - down) * 0.008F);
        }
        if (down == 0) {
            body().setHealth(Math.max(1.0D, maxHealth() * plugin.getConfigManager().getZombieRisenHpFraction()));
            carry(Stance.BOW);
            Fx.sound(at(), Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 1.0F, 0.6F);
            Fx.burst(at().add(0, 1, 0), Particle.SOUL, 24, 0.5D, 0.06D);
        }
    }

    @Override
    protected double onIncoming(Player attacker, double damage) { return rising > 0 ? damage * EARLY_BONUS : damage; }

    @Override
    protected void onMelee(Player victim) {
        if (random.nextDouble() < 0.35D) {
            infect(victim);
        }
    }

    @Override
    protected double haste() { return roseAgain ? 0.75D : phase > 1 ? 0.9D : 1.0D; }

    @Override
    protected float walkSpeed() { return roseAgain ? 1.28F : 1.0F; }

    @Override
    protected double meleeDamage() { return 4.5D; }

    @Override
    protected void onDeath() { clearHorde(); }

    @Override
    protected void onClose() { clearHorde(); }

    private void clearHorde() {
        for (LivingEntity zombie : horde) {
            if (zombie.isValid()) {
                Fx.burst(zombie.getLocation().add(0, 1, 0), Particle.SMOKE, 12, 0.3D, 0.03D);
            }
            discard(zombie);
        }
        horde.clear();
    }
}

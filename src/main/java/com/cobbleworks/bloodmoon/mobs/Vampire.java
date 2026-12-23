package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Flock;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Stance;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Bat;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

/** A blood mage who arrives as a bat, drinks from the living, and melts away when cornered. */
public final class Vampire extends Encounter {

    private Bat disguise;
    private int stalking;
    private BlockDisplay orb;
    private boolean pooled;
    private final List<BlockDisplay> pool = new ArrayList<>();

    public Vampire(BloodMoonPlugin plugin, Location home, Player target, boolean variant) {
        super(plugin, EnemyKind.VAMPIRE, home, target, variant);
        spell("Transfusion").cooldown(220).weight(12).range(2, 11).windUp(20, Stance.HORN).strike(42, Stance.HORN)
            .recovery(24).breaksAt(12).sound(Sound.ENTITY_WARDEN_HEARTBEAT, 1.4F)
            .onWind(tick -> Fx.dust(hand(), Fx.BLOOD, 1.0F + tick * 0.05F, 3, 0.12D)).onHold(this::drink);
        spell("Tides of Blood").cooldown(260).weight(12).range(0, 8).blind().windUp(30, Stance.CHARGE).strike(8, Stance.AIM)
            .recovery(28).sound(Sound.ENTITY_EVOKER_PREPARE_WOLOLO, 0.6F)
            .onStart(() -> orb = block(hand(), Material.REDSTONE_BLOCK, 0.1F)).onWind(this::swell).onStrike(this::tides)
            .onEnd(this::dropOrb);
        spell("Hemoplague").cooldown(300).range(4, 18).windUp(22, Stance.THROW).strike(8, Stance.SLASH).recovery(22)
            .sound(Sound.ENTITY_WITHER_AMBIENT, 1.6F)
            .onWind(tick -> Fx.dust(at().add(0.0D, 2.4D, 0.0D), Fx.BLOOD, 1.0F + tick * 0.06F, 4, 0.05D + tick * 0.008D))
            .onStrike(this::hemoplague);
        spell("Blood Bolts").cooldown(130).weight(14).range(4, 20).windUp(16, Stance.AIM).strike(24, Stance.AIM).recovery(14)
            .sound(Sound.ITEM_CROSSBOW_LOADING_END, 0.7F).onHold(this::bolts);
        spell("Bat Swarm").cooldown(420).weight(9).range(0, 20).windUp(20, Stance.THROW).strike(10, Stance.BOW).recovery(20)
            .sound(Sound.ENTITY_BAT_TAKEOFF, 0.6F).onWind(tick -> Fx.burst(at().add(0, 1.2, 0), Particle.SMOKE, 3, 0.4D, 0.02D))
            .onStrike(() -> run(Flock.bats(this, phase > 1 ? 9 : 6, 2.6D, () -> target, player -> hurt(player, 2.0D))));
        spell("Sanguine Pool").cooldown(400).weight(9).range(0, 14).blind().windUp(14, Stance.CROUCH).strike(46, Stance.CROUCH)
            .recovery(26).locksAim().sound(Sound.ITEM_BUCKET_EMPTY_LAVA, 0.5F)
            .onWind(tick -> Fx.dust(at().add(0, 0.1, 0), Fx.DARK_BLOOD, 2.0F, 6, 0.5D)).onStrike(this::melt)
            .onHold(this::flow).onEnd(this::surface);
    }

    // ─── Entrance ────────────────────────────────────────────────────────────

    @Override
    protected void enter() {
        var config = plugin.getConfigManager();
        stalking = config.getStalkTicksMin() + random.nextInt(config.getStalkTicksMax() - config.getStalkTicksMin() + 1);
        disguise = home.getWorld().spawn(home.clone().add(0, 3, 0), Bat.class, bat -> {
            bat.setAI(false);
            bat.setAwake(true);
            var size = bat.getAttribute(Attribute.SCALE);
            if (size != null) {
                size.setBaseValue(1.5D);
            }
            own(bat);
        });
        plugin.getNPCManager().link(disguise, (player, damage) -> unmask());
    }

    @Override
    protected Location lastSeen() {
        return disguise != null && disguise.isValid() ? disguise.getLocation() : home.clone();
    }

    @Override
    protected boolean script() {
        if (self != null) {
            return false;
        }
        if (disguise == null || !disguise.isValid()) {
            close();
            return true;
        }
        Location at = disguise.getLocation();
        if (age % 3 == 0) {
            Fx.dust(at.clone().add(0, 0.3, 0), Fx.BLOOD, 0.7F, 1, 0.05D);
        }
        double angle = age * 0.045D;
        Location wish = target == null ? home.clone().add(Math.cos(angle) * 4, 4, Math.sin(angle) * 4)
            : target.getLocation().add(Math.cos(angle) * 7, 4.2D + Math.sin(age * 0.12D), Math.sin(angle) * 7);
        Vector way = wish.toVector().subtract(at.toVector());
        if (way.length() > 0.24D) {
            way.normalize().multiply(0.24D);
        }
        Location next = at.clone().add(way);
        if (way.lengthSquared() > 0.001D) {
            next.setDirection(way);
        }
        disguise.teleport(next);
        if (target != null && --stalking <= 0 && distance(target) < 14.0D) {
            unmask();
        }
        return true;
    }

    /** The bat bursts and the Vampire stands where it was. */
    private void unmask() {
        if (self != null) {
            return;
        }
        Location ground = Ground.stand(lastSeen(), 10);
        if (ground == null) {
            stalking = 20;
            return;
        }
        Fx.burst(lastSeen(), Particle.LARGE_SMOKE, 30, 0.4D, 0.04D);
        plugin.getNPCManager().unlink(disguise);
        discard(disguise);
        if (!emerge(ground)) {
            return;
        }
        self.rig().show(Looks.EYES, false);
        Fx.sound(ground, Sound.ENTITY_VEX_CHARGE, 1.0F, 0.5F);
        Fx.sound(ground, Sound.ITEM_ARMOR_EQUIP_ELYTRA, 1.0F, 0.6F);
        Fx.burst(ground.add(0, 1, 0), Particle.LARGE_SMOKE, 40, 0.5D, 0.05D);
        playersNear(ground, 10.0D).forEach(player -> give(player, PotionEffectType.DARKNESS, 50, 0));
    }

    // ─── Spells ──────────────────────────────────────────────────────────────

    private void drink(int tick) {
        Player victim = target;
        if (victim == null || distance(victim) > 13.0D || !canSee(victim)) {
            endStrike();
            return;
        }
        Fx.stream(victim.getLocation().add(0, 1.1, 0), hand(), Fx.BLOOD, tick);
        if (tick % 10 == 5) {
            heal(hurtBy(victim, phase > 1 ? 2.5D : 2.0D));
            Fx.sound(victim.getLocation(), Sound.ENTITY_GENERIC_DRINK, 0.7F, 0.6F);
        }
    }

    private void swell(int tick) {
        orb.teleport(flatHand());
        if (tick % 4 == 0) {
            resize(orb, new Vector3f(0.1F + tick * 0.025F), 4);
        }
        Fx.dust(flatHand(), Fx.BLOOD, 1.2F, 3, 1.2D - tick * 0.035D);
    }

    private Location flatHand() {
        Location hand = hand();
        hand.setYaw(0.0F);
        hand.setPitch(0.0F);
        return hand;
    }

    private void tides() {
        dropOrb();
        Fx.sound(at(), Sound.ENTITY_GENERIC_SPLASH, 1.0F, 0.5F);
        Fx.sound(at(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.5F, 1.6F);
        Consumer<Player> onHit = player -> {
            if (hurt(player, 7.0D)) {
                shove(player, at(), 0.7D);
                bleed(player);
            }
        };
        Location centre = at();
        wave(centre, 8.0D, 0.45D, Fx.BLOOD, onHit);
        for (int i = 0; i < 12; i++) {
            Vector way = new Vector(Math.cos(i * Math.PI / 6), 0.04D, Math.sin(i * Math.PI / 6)).multiply(0.45D);
            shoot(block(flatHand(), i % 2 == 0 ? Material.REDSTONE_BLOCK : Material.RED_CONCRETE, 0.24F), way).life(18)
                .trail(Fx.BLOOD);
        }
        if (variant) {
            later(16, () -> wave(centre, 8.0D, 0.45D, Fx.WARNING, onHit));
        }
    }

    private void dropOrb() {
        if (orb != null) {
            discard(orb);
            orb = null;
        }
    }

    private void hemoplague() {
        if (target == null) {
            return;
        }
        Location from = at().add(0, 2.4, 0);
        from.setYaw(0.0F);
        from.setPitch(0.0F);
        shoot(block(from, Material.NETHER_WART_BLOCK, 0.55F), Shotmath.lob(from, target.getLocation(), 18))
            .gravity(Shotmath.GRAVITY).trail(Fx.BLOOD).onLand(this::plague);
    }

    private void plague(Location centre) {
        Fx.sound(centre, Sound.BLOCK_HONEY_BLOCK_BREAK, 1.0F, 0.5F);
        Fx.dust(centre.clone().add(0, 0.6, 0), Fx.BLOOD, 2.0F, 60, 1.6D);
        for (Player victim : playersNear(centre, 4.0D)) {
            BlockDisplay mark = vanish(block(above(victim), Material.REDSTONE_BLOCK, 0.28F), 72);
            repeat(1, 70, tick -> {
                if (!canFight(victim)) {
                    discard(mark);
                    return;
                }
                mark.teleport(above(victim));
                if (tick % 10 == 0) {
                    resize(mark, new Vector3f(tick % 20 == 0 ? 0.42F : 0.28F), 8);
                    Fx.sound(victim.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 0.8F, 1.0F + tick * 0.01F);
                }
                if (tick == 69) {
                    Fx.dust(victim.getLocation().add(0, 1, 0), Fx.BLOOD, 2.0F, 40, 0.5D);
                    Fx.sound(victim.getLocation(), Sound.ENTITY_SLIME_SQUISH, 1.0F, 0.5F);
                    heal(hurtBy(victim, 6.0D));
                }
            });
        }
    }

    private static Location above(Player player) {
        Location at = player.getLocation().add(0, 2.4, 0);
        at.setYaw(0.0F);
        at.setPitch(0.0F);
        return at;
    }

    private void bolts(int tick) {
        int count = phase > 1 ? 5 : 3;
        if (tick % 4 != 0 || tick / 4 >= count || target == null) {
            return;
        }
        Location from = flatHand();
        Vector way = target.getLocation().add(0, 1.0, 0).toVector().subtract(from.toVector()).normalize().multiply(0.85D);
        Fx.sound(from, Sound.ENTITY_ARROW_SHOOT, 0.8F, 0.6F);
        shoot(block(from, Material.REDSTONE_BLOCK, 0.26F), way).life(34).trail(Fx.BLOOD).onHit(player -> {
            if (hurt(player, 3.5D)) {
                bleed(player);
            }
        });
    }

    private void melt() {
        pooled = true;
        self.setHidden(true);
        Fx.sound(at(), Sound.ENTITY_SLIME_SQUISH, 1.0F, 0.5F);
        for (int i = 0; i < 14; i++) {
            pool.add(block(at(), i % 3 == 0 ? Material.NETHER_WART_BLOCK : Material.RED_CONCRETE,
                new Vector3f(0.9F, 0.06F, 0.9F), false));
        }
    }

    private void flow(int tick) {
        Location now = at();
        if (target != null && tick < 34) {
            Location behind = target.getLocation().subtract(target.getLocation().getDirection().setY(0).normalize().multiply(2.0D));
            Vector way = behind.toVector().subtract(now.toVector()).setY(0);
            if (way.length() > 0.5D) {
                Location next = Ground.stand(now.clone().add(way.normalize().multiply(Math.min(way.length(), 0.42D))), 2);
                if (next != null) {
                    self.place(next);
                    now = next;
                }
            }
        }
        for (int i = 0; i < pool.size(); i++) {
            double angle = i * 2.4D;
            double wide = Math.sqrt(i) * 0.4D;
            Location spot = now.clone().add(Math.cos(angle) * wide, 0.03D + i * 0.002D, Math.sin(angle) * wide);
            spot.setYaw(0.0F);
            spot.setPitch(0.0F);
            pool.get(i).teleport(spot);
        }
        Fx.dust(now.clone().add(0, 0.15, 0), Fx.DARK_BLOOD, 1.6F, 3, 0.6D);
        if (tick > 34) {
            Fx.ring(now, 2.4D, Fx.WARNING, 1.1F, (tick - 34) / 11.0D);
        }
        if (tick % 10 == 9) {
            for (Player player : playersNear(now, 1.7D)) {
                hurt(player, 1.5D);
                give(player, PotionEffectType.SLOWNESS, 25, 1);
            }
        }
    }

    private void surface() {
        pool.forEach(this::discard);
        pool.clear();
        if (!pooled) {
            return;
        }
        pooled = false;
        if (self == null || isOver()) {
            return;
        }
        self.setHidden(false);
        Location at = at();
        Fx.dust(at.clone().add(0, 1, 0), Fx.BLOOD, 2.0F, 50, 0.7D);
        Fx.sound(at, Sound.ENTITY_GENERIC_SPLASH, 1.0F, 0.6F);
        blast(at, 2.4D, 6.0D, 0.5D);
    }

    // ─── Reactions ───────────────────────────────────────────────────────────

    @Override
    protected double onIncoming(Player attacker, double damage) { return pooled ? 0.0D : damage; }

    @Override
    protected void onMelee(Player victim) {
        if (random.nextDouble() < plugin.getConfigManager().getBleedChance()) {
            bleed(victim);
        }
    }

    private void bleed(Player player) { plugin.getBleedEffect().applyBleed(player); }

    /** Wounded: the hem of the cape tears away and his eyes begin to glow. */
    @Override
    protected void onPhase(int entered) {
        self.rig().shed(Looks.CAPE_HEM);
        self.rig().show(Looks.EYES, true);
        Fx.sound(at(), Sound.ENTITY_PHANTOM_FLAP, 1.0F, 0.5F);
        Fx.sound(at(), Sound.ENTITY_WITHER_AMBIENT, 0.7F, 1.4F);
        later(60, () -> self.rig().fade());
    }

    @Override
    protected double haste() { return phase > 1 ? 0.8D : 1.0D; }

    @Override
    protected float walkSpeed() { return phase > 1 ? 1.3F : 1.15F; }

    @Override
    protected void onClose() {
        if (disguise != null) {
            plugin.getNPCManager().unlink(disguise);
            discard(disguise);
        }
    }
}

package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Effect;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.encounter.Spell;
import com.cobbleworks.bloodmoon.look.Stance;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

/** Spells shared by the Witch, the acolytes, and the Alpha Witch. */
abstract class Witchcraft extends Encounter {

    private static final double CAGE_RADIUS = 3.2D;
    private static final double VESSEL_REACH = 13.0D;

    private enum Brew {
        HARM(Color.fromRGB(120, 10, 20)), POISON(Fx.ACID), SLOWNESS(Fx.FROST);

        final Color color;

        Brew(Color color) { this.color = color; }
    }

    private final List<Player> vessel = new ArrayList<>();
    private BlockDisplay doom;
    private double doomPower;
    private boolean sharing;
    private Location circle;

    Witchcraft(BloodMoonPlugin plugin, Location home, Player target, boolean variant) {
        super(plugin, EnemyKind.WITCH, home, target, variant);
    }

    // ─── Spell book ──────────────────────────────────────────────────────────

    final Spell lightningMark(int marks) {
        return spell("Lightning Mark").cooldown(170).weight(13).range(0, 22).windUp(18, Stance.THROW).strike(34, Stance.THROW)
            .recovery(16).sound(Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.8F).onHold(tick -> {
                if (tick % 12 == 0 && tick / 12 < marks && target != null) {
                    strike(target.getLocation());
                }
            });
    }

    private void strike(Location spot) {
        Fx.sound(spot, Sound.BLOCK_BEACON_ACTIVATE, 0.8F, 1.8F);
        warn(spot, 2.1D, 26, Fx.GOLD, () -> {
            spot.getWorld().strikeLightningEffect(spot);
            blast(spot, 2.1D, 7.0D, 0.3D);
        });
    }

    final Spell hexCircle() {
        return spell("Hex Circle").cooldown(260).weight(11).range(0, 16).windUp(26, Stance.THROW).strike(10, Stance.THROW)
            .recovery(18).sound(Sound.ENTITY_EVOKER_PREPARE_SUMMON, 0.8F).onStart(() -> {
                circle = target == null ? at() : target.getLocation();
                warn(circle, 4.0D, 26, Fx.VIOLET, () -> { });
            }).onStrike(() -> {
                Location centre = circle;
                Fx.sound(centre, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0F, 0.5F);
                repeat(5, 22, tick -> {
                    Fx.ring(centre, 4.0D, Fx.VIOLET, 1.4F, 1.0D);
                    Fx.ring(centre, 2.0D + Math.sin(tick * 0.7D), Fx.VIOLET, 0.9F, 1.0D);
                    if (tick % 3 == 0) {
                        for (Player player : playersNear(centre, 4.0D)) {
                            hurt(player, 2.0D);
                            give(player, PotionEffectType.SLOWNESS, 25, 1);
                        }
                    }
                });
            });
    }

    final Spell voidCage() {
        return spell("Void Cage").cooldown(340).weight(9).range(2, 16).windUp(24, Stance.AIM).strike(10, Stance.CHARGE)
            .recovery(18).sound(Sound.BLOCK_END_PORTAL_FRAME_FILL, 0.6F).onStart(() -> {
                circle = target == null ? at() : target.getLocation();
                warn(circle, CAGE_RADIUS, 24, Fx.VIOLET, () -> { });
            }).onStrike(this::cage);
    }

    private void cage() {
        Location centre = circle;
        centre.setYaw(0.0F);
        centre.setPitch(0.0F);
        List<Player> caught = new ArrayList<>(playersNear(centre, CAGE_RADIUS));
        if (caught.isEmpty()) {
            return;
        }
        Fx.sound(centre, Sound.BLOCK_IRON_DOOR_CLOSE, 1.0F, 0.5F);
        int life = 90;
        for (int i = 0; i < 14; i++) {
            double angle = i * Math.PI * 2 / 14;
            BlockDisplay bar = vanish(block(centre.clone().add(Math.cos(angle) * CAGE_RADIUS, 1.4D, Math.sin(angle) * CAGE_RADIUS),
                i % 2 == 0 ? Material.CRYING_OBSIDIAN : Material.PURPLE_STAINED_GLASS, new Vector3f(0.18F, 0.1F, 0.18F), true), life);
            resize(bar, new Vector3f(0.18F, 2.9F, 0.18F), 6);
        }
        repeat(1, life, tick -> caught.removeIf(player -> {
            // A pearl or a teleport out of the cage counts as an escape.
            if (!canFight(player) || player.getWorld() != centre.getWorld()
                    || flatDistance(player.getLocation(), centre) > CAGE_RADIUS + 1.6D) {
                return true;
            }
            if (flatDistance(player.getLocation(), centre) > CAGE_RADIUS - 0.55D) {
                Vector in = centre.toVector().subtract(player.getLocation().toVector()).setY(0).normalize().multiply(0.32D);
                player.setVelocity(in.setY(Math.min(0.0D, player.getVelocity().getY())));
                Fx.dust(player.getLocation().add(0, 1, 0), Fx.VIOLET, 1.2F, 3, 0.2D);
            }
            return false;
        }));
    }

    final Spell switching() {
        return spell("Switching Spell").cooldown(300).weight(8).range(5, 16).windUp(28, Stance.BLOCK).strike(6, Stance.BOW)
            .recovery(20).sound(Sound.BLOCK_PORTAL_TRIGGER, 1.8F).onWind(tick -> {
                if (target != null) {
                    Fx.stream(target.getLocation().add(0, 1, 0), hand(), Fx.VIOLET, tick);
                }
            }).onStrike(() -> {
                // Hiding behind something breaks the link.
                if (target == null || !canSee(target)) {
                    return;
                }
                Location mine = Ground.stand(at(), 2);
                Location theirs = Ground.stand(target.getLocation(), 2);
                if (mine == null || theirs == null) {
                    return;
                }
                mine.setYaw(target.getLocation().getYaw());
                mine.setPitch(target.getLocation().getPitch());
                Fx.burst(mine.clone().add(0, 1, 0), Particle.REVERSE_PORTAL, 40, 0.4D, 0.1D);
                Fx.burst(theirs.clone().add(0, 1, 0), Particle.REVERSE_PORTAL, 40, 0.4D, 0.1D);
                target.teleport(mine);
                self.place(theirs);
                give(target, PotionEffectType.NAUSEA, 60, 0);
                Fx.sound(theirs, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0F, 0.7F);
            });
    }

    final Spell potionVolley(int bottles) {
        return spell("Potion Volley").cooldown(120).weight(15).range(3, 16).windUp(18, Stance.HORN).strike(bottles * 6, Stance.SLASH)
            .recovery(16).sound(Sound.ITEM_BOTTLE_FILL, 0.8F).onHold(tick -> {
                if (tick % 6 == 0 && target != null) {
                    throwBrew(Brew.values()[random.nextInt(Brew.values().length)], tick / 6);
                }
            });
    }

    private void throwBrew(Brew brew, int index) {
        Location from = at().add(0, 1.7, 0);
        Location goal = target.getLocation().add(index == 0 ? 0 : random.nextDouble() * 4 - 2, 0.1D,
            index == 0 ? 0 : random.nextDouble() * 4 - 2);
        ItemStack bottle = new ItemStack(Material.SPLASH_POTION);
        bottle.editMeta(PotionMeta.class, meta -> meta.setColor(brew.color));
        body().swingMainHand();
        Fx.sound(from, Sound.ENTITY_WITCH_THROW, 1.0F, 0.9F);
        warn(goal, 1.9D, 18, brew.color, () -> { });
        shoot(item(from, bottle, 0.7F), Shotmath.lob(from, goal, 18)).gravity(Shotmath.GRAVITY).trail(brew.color).radius(0.4D)
            .onLand(spot -> {
                Fx.sound(spot, Sound.ENTITY_SPLASH_POTION_BREAK, 1.0F, 1.0F);
                Fx.dust(spot.clone().add(0, 0.4, 0), brew.color, 1.8F, 40, 0.8D);
                for (Player player : playersNear(spot, 2.1D)) {
                    if (hurt(player, brew == Brew.HARM ? 5.0D : 2.0D)) {
                        switch (brew) {
                            case POISON -> give(player, PotionEffectType.POISON, 70, 0);
                            case SLOWNESS -> give(player, PotionEffectType.SLOWNESS, 80, 1);
                            case HARM -> { }
                        }
                    }
                }
            });
    }

    final Spell wisps(int count) {
        return spell("Will-o'-Wisp").cooldown(320).weight(10).range(3, 20).windUp(22, Stance.THROW).strike(8, Stance.BOW)
            .recovery(16).sound(Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7F).onStrike(() -> {
                for (int i = 0; i < count; i++) {
                    wisp(i * Math.PI * 2 / count);
                }
            });
    }

    /** Slower than a sprinting player, and it goes out when lured into a wall. */
    private void wisp(double angle) {
        Location from = at().add(Math.cos(angle) * 1.2D, 1.6D, Math.sin(angle) * 1.2D);
        Vector drift = new Vector(Math.cos(angle), 0.15D, Math.sin(angle)).multiply(0.2D);
        shoot(block(from, Material.SEA_LANTERN, 0.34F), drift).homing(target, 0.12D).life(130).radius(0.6D).trail(Fx.SOUL)
            .onHit(player -> {
                if (hurt(player, 4.0D)) {
                    player.setFireTicks(Math.max(player.getFireTicks(), 40));
                }
            }).onLand(spot -> {
                Fx.burst(spot, Particle.SOUL_FIRE_FLAME, 14, 0.2D, 0.04D);
                Fx.sound(spot, Sound.BLOCK_FIRE_EXTINGUISH, 0.6F, 1.5F);
            });
    }

    // ─── Guarded spells ──────────────────────────────────────────────────────

    final void learn(GuardedSpell guarded) {
        switch (guarded) {
            case SHARED_VESSEL -> sharedVessel();
            case RUNE_TRAPS -> runeTraps();
            case DEADLY_SPELL -> deadlySpell();
        }
    }

    /** While linked, half of every hit on her is passed on to the linked players. Run or hide to break it. */
    private void sharedVessel() {
        spell("Shared Vessel").cooldown(420).weight(11).range(0, VESSEL_REACH).windUp(24, Stance.HORN).strike(8, Stance.AIM)
            .recovery(16).sound(Sound.ENTITY_WARDEN_HEARTBEAT, 0.7F).onStrike(() -> {
                vessel.clear();
                playersNear(at(), VESSEL_REACH).stream().filter(this::canSee)
                    .sorted(Comparator.comparingDouble(this::distance)).limit(2).forEach(vessel::add);
                int[] tick = {0};
                run(new Effect() {
                    @Override public boolean tick() {
                        vessel.removeIf(player -> !canFight(player) || distance(player) > VESSEL_REACH || !canSee(player));
                        vessel.forEach(player -> Fx.stream(at().add(0, 1.2, 0), player.getLocation().add(0, 1.1, 0), Fx.BLOOD, tick[0]));
                        return !vessel.isEmpty() && ++tick[0] < 160;
                    }
                    @Override public void end() { vessel.clear(); }
                });
            });
    }

    @Override
    protected void onHurt(Player attacker, double damage) {
        if (doom != null) {
            doomPower = Math.max(0.0D, doomPower - damage * 0.06D);
        }
        // Thorns on a linked player would send the shared damage back and forth.
        if (!vessel.isEmpty() && !sharing) {
            sharing = true;
            double share = Math.min(3.0D, damage * 0.5D / vessel.size());
            List.copyOf(vessel).forEach(player -> hurt(player, share));
            sharing = false;
        }
    }

    private void runeTraps() {
        spell("Rune Traps").cooldown(360).weight(11).range(0, 18).windUp(24, Stance.CROUCH_THROW).strike(10, Stance.CROUCH)
            .recovery(18).sound(Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.6F).onStrike(() -> {
                Location middle = target == null ? at() : target.getLocation();
                for (int i = 0; i < 5; i++) {
                    double angle = i * Math.PI * 2 / 5 + random.nextDouble();
                    Location spot = Ground.stand(middle.clone().add(Math.cos(angle) * (2 + random.nextDouble() * 3), 0,
                        Math.sin(angle) * (2 + random.nextDouble() * 3)), 3);
                    if (spot != null) {
                        rune(spot);
                    }
                }
            });
    }

    private void rune(Location spot) {
        spot.setYaw(0.0F);
        spot.setPitch(0.0F);
        BlockDisplay plate = block(spot.clone().add(0, 0.03, 0), Material.SHROOMLIGHT, new Vector3f(0.9F, 0.05F, 0.9F), true);
        int[] tick = {0};
        run(new Effect() {
            @Override public boolean tick() {
                tick[0]++;
                if (tick[0] % 6 == 0) {
                    Fx.ring(spot, 1.0D, tick[0] < 30 ? Fx.GOLD : Fx.WARNING, 1.0F, 1.0D);
                }
                if (tick[0] >= 30 && !playersNear(spot, 1.0D).isEmpty()) {
                    Fx.sound(spot, Sound.ENTITY_GENERIC_EXPLODE, 0.7F, 1.5F);
                    Fx.burst(spot.clone().add(0, 0.5, 0), Particle.LAVA, 10, 0.4D, 0.0D);
                    for (Player player : playersNear(spot, 1.6D)) {
                        if (hurt(player, 5.0D)) {
                            player.setVelocity(new Vector(0, 0.75D, 0));
                        }
                    }
                    return false;
                }
                return tick[0] < 260;
            }
            @Override public void end() { discard(plate); }
        });
    }

    /** Three seconds of charging. Every hit on her makes it smaller. */
    private void deadlySpell() {
        spell("Deadly Spell").cooldown(420).weight(10).range(0, 22).blind().windUp(60, Stance.THROW).strike(10, Stance.SLASH)
            .recovery(30).sound(Sound.ENTITY_WITHER_SPAWN, 1.8F).onStart(() -> {
                doomPower = 0.4D;
                doom = block(overhead(), Material.CRYING_OBSIDIAN, 0.2F);
            }).onWind(tick -> {
                doomPower = Math.min(1.0D, doomPower + 0.01D);
                doom.teleport(overhead());
                if (tick % 5 == 0) {
                    resize(doom, new Vector3f(0.2F + (float) (doomPower * 1.3D)), 5);
                    Fx.sound(at(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8F, 0.5F + tick * 0.015F);
                }
                Fx.dust(overhead(), Fx.VIOLET, 1.4F, 4, 1.0D);
            }).onStrike(() -> {
                BlockDisplay thrown = doom;
                double power = doomPower;
                doom = null;
                if (target == null) {
                    discard(thrown);
                    return;
                }
                Vector way = target.getLocation().add(0, 1, 0).toVector().subtract(thrown.getLocation().toVector()).normalize()
                    .multiply(0.42D);
                Fx.sound(at(), Sound.ENTITY_WITHER_SHOOT, 1.0F, 0.6F);
                shoot(thrown, way).homing(target, 0.05D).life(90).radius(0.5D + power * 0.4D).trail(Fx.VIOLET).onLand(spot -> {
                    Fx.sound(spot, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 0.6F);
                    Fx.dust(spot, Fx.VIOLET, 2.5F, 70, 1.4D);
                    blast(spot, 1.6D + power * 1.6D, 3.0D + power * 9.0D, 0.7D);
                });
            }).onEnd(() -> {
                if (doom != null) {
                    discard(doom);
                    doom = null;
                }
            });
    }

    private Location overhead() {
        Location spot = at().add(0, 3.6, 0);
        spot.setYaw(0.0F);
        spot.setPitch(0.0F);
        return spot;
    }

    @Override
    protected double keepsDistance() { return 8.0D; }

    @Override
    protected double meleeDamage() { return 3.0D; }
}

package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Effect;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Rig;
import com.cobbleworks.bloodmoon.look.Stance;
import com.cobbleworks.bloodmoon.loot.Signature;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** A drifting veil with nobody inside, until someone brings a light. */
public final class Ghost extends Encounter {

    /** Share of the damage that reaches him while no light shows him. */
    private static final double VEILED_DAMAGE = 0.35D;
    private static final double LIGHT_REACH = 10.0D;
    private static final int LIGHT_NEEDED = 9;
    private static final int GRIP_TICKS = 80;
    private static final Material[] FURNITURE = {Material.BOOKSHELF, Material.JUKEBOX, Material.FLOWER_POT,
        Material.CANDLE, Material.OAK_TRAPDOOR, Material.CAULDRON, Material.PAINTING};

    private final List<Display> lifted = new ArrayList<>();
    private boolean revealed;
    private Vector lane;
    private double side = 1.0D;

    public Ghost(BloodMoonPlugin plugin, Location home, Player target, boolean variant) {
        super(plugin, EnemyKind.GHOST, home, target, variant);
        spell("Echo").cooldown(260).weight(11).range(0, 16).windUp(18, Stance.BLOCK).strike(46, Stance.BLOCK).recovery(16)
            .sound(Sound.BLOCK_BELL_RESONATE, 0.6F).onStrike(this::echo);
        spell("Wailing Shriek").cooldown(220).weight(11).range(0, 7).windUp(26, Stance.CROUCH).strike(10, Stance.BOW).recovery(24)
            .sound(Sound.ENTITY_GHAST_WARN, 0.6F)
            .onWind(tick -> Fx.ring(at(), 7.0D - tick * 0.22D, Fx.FROST, 1.2F, 1.0D)).onStrike(this::shriek);
        spell("Spectral Surge").cooldown(200).weight(12).range(4, 16).windUp(24, Stance.AIM).strike(22, Stance.PRONE).recovery(26)
            .locksAim().sound(Sound.ENTITY_PHANTOM_AMBIENT, 0.6F).onWind(this::aimLane).onStrike(this::surge);
        spell("Poltergeist Throw").cooldown(240).weight(12).range(4, 18).windUp(34, Stance.HORN_LEFT).strike(32, Stance.SLASH)
            .recovery(18).breaksAt(9).sound(Sound.BLOCK_ENDER_CHEST_OPEN, 0.6F).onStart(this::lift).onWind(this::float_)
            .onHold(this::fling).onEnd(this::dropAll);
        spell("Paranormal").cooldown(420).weight(7).range(0, 16).blind().windUp(20, Stance.HORN).strike(8, Stance.BOW).recovery(14)
            .sound(Sound.AMBIENT_CAVE, 1.0F).onStrike(this::haunt);
        spell("Cold Grip").cooldown(300).weight(9).range(0, 9).windUp(26, Stance.HORN).strike(8, Stance.BLOCK).recovery(18)
            .sound(Sound.BLOCK_POWDER_SNOW_STEP, 0.6F).onWind(tick -> {
                if (target != null) {
                    Fx.stream(hand(), target.getLocation().add(0, 1.1, 0), Fx.FROST, tick);
                }
            }).onStrike(this::grip);
    }

    @Override
    protected void enter() {
        if (emerge(home)) {
            self.setBodyInvisible(true);
            carry(Stance.HORN_LEFT);
            self.hold(home.clone().add(0, 0.5, 0));
            Fx.sound(home, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 1.0F, 1.2F);
        }
    }

    @Override
    protected boolean script() {
        if (age % 5 == 0) {
            show(isLit());
        }
        if (age % 6 == 0) {
            Fx.burst(at().add(0, 0.6, 0), Particle.SOUL, 1, 0.3D, 0.01D);
        }
        return false;
    }

    // ─── Light ───────────────────────────────────────────────────────────────

    private boolean isLit() {
        Location at = at();
        if (at.getBlock().getLightFromBlocks() >= LIGHT_NEEDED) {
            return true;
        }
        for (Player player : playersNear(at, LIGHT_REACH)) {
            if (shines(player.getInventory().getItemInMainHand()) || shines(player.getInventory().getItemInOffHand())) {
                return true;
            }
        }
        return false;
    }

    private static boolean shines(ItemStack stack) {
        if (Signature.of(stack) == Signature.WARDEN_LIGHT) {
            return true;
        }
        Material type = stack.getType();
        return type == Material.LAVA_BUCKET || (type.isBlock() && !type.isAir() && type.createBlockData().getLightEmission() >= 7);
    }

    private void show(boolean lit) {
        if (lit == revealed || self == null) {
            return;
        }
        revealed = lit;
        self.setBodyInvisible(!lit);
        self.rig().paint(Looks.LAMP_FLAME, lit ? Material.GRAY_CONCRETE : Material.SEA_LANTERN, !lit);
        Fx.sound(at(), lit ? Sound.BLOCK_FIRE_EXTINGUISH : Sound.ITEM_FIRECHARGE_USE, 0.8F, 1.4F);
        Fx.burst(at().add(0, 1, 0), Particle.SOUL_FIRE_FLAME, 20, 0.4D, 0.03D);
    }

    @Override
    protected double onIncoming(Player attacker, double damage) {
        if (!revealed) {
            Fx.burst(at().add(0, 1.2, 0), Particle.CLOUD, 6, 0.3D, 0.02D);
            return damage * VEILED_DAMAGE;
        }
        return damage;
    }

    // ─── Flight ──────────────────────────────────────────────────────────────

    @Override
    protected boolean glide(double distance) {
        Location now = at();
        if (age % 90 == 0) {
            side = -side;
        }
        Vector away = now.toVector().subtract(target.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 0.01D) {
            away = new Vector(1, 0, 0);
        }
        Location wish = target.getLocation().add(away.normalize().rotateAroundY(side * 0.35D).multiply(6.0D));
        wish.setY(target.getLocation().getY() + 0.6D + Math.sin(age * 0.07D) * 0.35D);
        Vector way = wish.toVector().subtract(now.toVector());
        double speed = revealed ? 0.15D : 0.21D;
        if (way.length() > speed) {
            way.normalize().multiply(speed);
        }
        Location next = now.clone().add(way);
        if (!isFree(next)) {
            next = now.clone().add(0, speed, 0);
        }
        if (isFree(next)) {
            self.hold(next);
        }
        self.face(target.getEyeLocation());
        return true;
    }

    private static boolean isFree(Location at) {
        return Ground.loaded(at) && at.getBlock().isPassable() && at.clone().add(0, 1, 0).getBlock().isPassable();
    }

    // ─── Spells ──────────────────────────────────────────────────────────────

    /** Three empty veils close in from different sides; the way out is between them. */
    private void echo() {
        if (target == null) {
            return;
        }
        Location centre = target.getLocation();
        double turn = random.nextDouble() * Math.PI * 2;
        int count = variant ? 5 : 3;
        for (int i = 0; i < count; i++) {
            Vector in = new Vector(Math.cos(turn + i * Math.PI * 2 / count), 0, Math.sin(turn + i * Math.PI * 2 / count));
            Location start = centre.clone().add(in.clone().multiply(7.0D)).add(0, 0.4, 0);
            Rig veil = apparition(start, look());
            float yaw = start.clone().setDirection(in.clone().multiply(-1)).getYaw();
            List<Player> touched = new ArrayList<>();
            int[] tick = {0};
            run(new Effect() {
                @Override public boolean tick() {
                    int now = tick[0]++;
                    double far = now < 18 ? 0.0D : (now - 18) * 0.5D;
                    Location spot = start.clone().subtract(in.clone().multiply(far));
                    veil.update(spot, yaw, yaw, 0.0F, Stance.BOW);
                    if (now < 18 && now % 3 == 0) {
                        Fx.line(start.clone().add(0, -0.2, 0), centre.clone().add(0, 0.2, 0), Fx.FROST, 0.8F, 0.8D);
                    }
                    for (Player player : now < 18 ? List.<Player>of() : playersNear(spot, 1.4D)) {
                        if (!touched.contains(player)) {
                            touched.add(player);
                            if (hurt(player, 3.5D)) {
                                chill(player);
                            }
                        }
                    }
                    return now < 46;
                }
                @Override public void end() { veil.remove(); }
            });
        }
    }

    private void shriek() {
        Location from = at();
        Fx.sound(from, Sound.ENTITY_GHAST_SCREAM, 1.2F, 0.7F);
        Fx.sound(from, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.5F, 1.8F);
        for (int i = 1; i < 8; i++) {
            Fx.ring(from.clone().add(0, 0.8, 0), i, Fx.FROST, 1.4F, 1.0D);
        }
        for (Player player : playersNear(from, 6.5D)) {
            if (canSee(player) && hurt(player, 5.0D)) {
                shove(player, from, 1.2D);
                give(player, PotionEffectType.DARKNESS, 60, 0);
                chill(player);
            }
        }
    }

    private void aimLane(int tick) {
        if (tick < 16 && target != null) {
            lane = target.getLocation().toVector().subtract(at().toVector()).setY(0);
            if (lane.lengthSquared() < 0.1D) {
                lane = at().getDirection().setY(0);
            }
            lane.normalize();
        }
        if (tick % 2 == 0 && lane != null) {
            Vector edge = lane.clone().rotateAroundY(Math.PI / 2).multiply(0.9D);
            Location start = at().add(0, 0.1, 0);
            Location end = start.clone().add(lane.clone().multiply(14.0D));
            Fx.line(start.clone().add(edge), end.clone().add(edge), Fx.SOUL, 1.0F, 0.7D);
            Fx.line(start.clone().subtract(edge), end.clone().subtract(edge), Fx.SOUL, 1.0F, 0.7D);
        }
    }

    private void surge() {
        if (lane == null) {
            return;
        }
        Vector way = lane.clone().multiply(0.75D);
        List<Player> struck = new ArrayList<>();
        Fx.sound(at(), Sound.ENTITY_PHANTOM_SWOOP, 1.2F, 0.6F);
        repeat(1, 19, tick -> {
            Location next = at().add(way);
            if (self.stance() != Stance.PRONE || !isFree(next)) {
                return;
            }
            next.setDirection(way);
            self.place(next);
            Fx.burst(next.clone().add(0, 0.4, 0), Particle.SOUL_FIRE_FLAME, 3, 0.2D, 0.01D);
            for (Player player : playersNear(next, 1.7D)) {
                if (!struck.contains(player)) {
                    struck.add(player);
                    if (hurt(player, 6.0D)) {
                        shove(player, next, 0.6D);
                        chill(player);
                    }
                }
            }
        });
    }

    private void lift() {
        int count = phase > 1 ? 6 : 4;
        for (int i = 0; i < count; i++) {
            ItemDisplay piece = item(at().add(0, 0.4, 0), new ItemStack(FURNITURE[random.nextInt(FURNITURE.length)]), 0.8F);
            piece.setTeleportDuration(3);
            lifted.add(piece);
        }
    }

    private void float_(int tick) {
        for (int i = 0; i < lifted.size(); i++) {
            double angle = tick * 0.09D + i * Math.PI * 2 / Math.max(1, lifted.size());
            lifted.get(i).teleport(flat(at().add(Math.cos(angle) * 1.9D, 0.4D + Math.min(1.8D, tick * 0.06D), Math.sin(angle) * 1.9D)));
        }
    }

    private void fling(int tick) {
        float_(34 + tick);
        if (tick % 5 != 0 || lifted.isEmpty() || target == null) {
            return;
        }
        Display piece = lifted.removeLast();
        Vector way = target.getLocation().add(0, 0.9, 0).toVector().subtract(piece.getLocation().toVector()).normalize().multiply(0.78D);
        Fx.sound(at(), Sound.ENTITY_WITCH_THROW, 1.0F, 0.6F);
        body().swingMainHand();
        shoot(piece, way).life(36).onHit(player -> hurt(player, 3.5D))
            .onLand(spot -> Fx.sound(spot, Sound.BLOCK_WOOD_BREAK, 0.9F, 0.8F));
    }

    private void dropAll() {
        lifted.forEach(this::discard);
        lifted.clear();
    }

    private static Location flat(Location at) {
        at.setYaw(0.0F);
        at.setPitch(0.0F);
        return at;
    }

    /** The ground around one player seems to change. Only their client is told, and it is told the truth again after. */
    private void haunt() {
        Player victim = target;
        if (victim == null) {
            return;
        }
        List<Location> fakes = new ArrayList<>();
        BlockData soul = Material.SOUL_SOIL.createBlockData();
        for (int i = 0; i < 26; i++) {
            Location spot = Ground.stand(victim.getLocation().add(random.nextInt(9) - 4, 0, random.nextInt(9) - 4), 2);
            Block floor = spot == null ? null : spot.getBlock().getRelative(0, -1, 0);
            if (floor != null && floor.getType().isOccluding()) {
                victim.sendBlockChange(floor.getLocation(), soul);
                fakes.add(floor.getLocation());
            }
        }
        give(victim, PotionEffectType.DARKNESS, 90, 0);
        int[] tick = {0};
        run(new Effect() {
            @Override public boolean tick() {
                if (!victim.isOnline() || victim.isDead()) {
                    return false;
                }
                if (tick[0] % 24 == 6) {
                    Location behind = victim.getLocation().subtract(victim.getLocation().getDirection().setY(0).multiply(2.5D));
                    Sound[] whispers = {Sound.ENTITY_CREEPER_PRIMED, Sound.BLOCK_WOODEN_DOOR_OPEN, Sound.ENTITY_PLAYER_BREATH,
                        Sound.ENTITY_ZOMBIE_AMBIENT};
                    victim.playSound(behind, whispers[random.nextInt(whispers.length)], 0.8F, 0.7F);
                }
                for (Location fake : fakes) {
                    if (random.nextInt(18) == 0) {
                        victim.spawnParticle(Particle.SOUL, fake.clone().add(0.5, 1.1, 0.5), 1, 0.2, 0.1, 0.2, 0.01);
                    }
                }
                return ++tick[0] < 110;
            }
            @Override public void end() {
                if (victim.isOnline()) {
                    fakes.stream().filter(fake -> fake.getWorld() == victim.getWorld() && Ground.loaded(fake))
                        .forEach(fake -> victim.sendBlockChange(fake, fake.getBlock().getBlockData()));
                }
            }
        });
    }

    /** Freezes the grip on one hotbar slot. The item never leaves the inventory. */
    private void grip() {
        Player victim = target;
        if (victim == null || distance(victim) > 10.0D || !canSee(victim) || !hurt(victim, 2.0D)) {
            return;
        }
        chill(victim);
        ItemStack held = victim.getInventory().getItemInMainHand();
        if (held.isEmpty()) {
            return;
        }
        plugin.getItemLock().lock(victim, victim.getInventory().getHeldItemSlot(), GRIP_TICKS);
        Fx.sound(victim.getLocation(), Sound.BLOCK_GLASS_PLACE, 1.0F, 0.6F);
        ItemDisplay copy = vanish(item(victim.getLocation().add(0, 2.2, 0), held, 0.7F), GRIP_TICKS);
        copy.setTeleportDuration(2);
        repeat(1, GRIP_TICKS - 1, tick -> {
            if (victim.isOnline() && copy.isValid()) {
                copy.teleport(flat(victim.getLocation().add(Math.cos(tick * 0.16D) * 0.9D, 2.1D, Math.sin(tick * 0.16D) * 0.9D)));
                Fx.dust(copy.getLocation(), Fx.FROST, 0.9F, 1, 0.1D);
            }
        });
    }

    private void chill(Player player) {
        player.setFreezeTicks(Math.max(player.getFreezeTicks(), 60));
        give(player, PotionEffectType.SLOWNESS, 40, 0);
    }

    // ─── Reactions ───────────────────────────────────────────────────────────

    @Override
    protected void onPhase(int entered) {
        Fx.sound(at(), Sound.ENTITY_VEX_CHARGE, 1.0F, 0.5F);
        Fx.burst(at().add(0, 1, 0), Particle.SOUL, 40, 0.6D, 0.1D);
    }

    @Override
    protected double haste() { return phase > 1 ? 0.8D : 1.0D; }

    @Override
    protected double meleeDamage() { return 0.0D; }
}

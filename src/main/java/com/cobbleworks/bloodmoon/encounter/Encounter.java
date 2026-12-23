package com.cobbleworks.bloodmoon.encounter;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Piece;
import com.cobbleworks.bloodmoon.look.Rig;
import com.cobbleworks.bloodmoon.look.Stance;
import com.cobbleworks.bloodmoon.util.ServerAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One enemy: its body, its spells, and everything it has put into the world. The manager ticks it;
 * nothing here starts a scheduler task of its own, so closing the encounter ends all of it.
 */
public abstract class Encounter {

    /** Extra health for every fighter after the first. */
    public static final double HEALTH_PER_FIGHTER = 0.6D;
    private static final int DEATH_TICKS = 50;
    private static final int ABANDON_TICKS = 60 * 20;
    private static final double GIVE_UP_DISTANCE = 96.0D;
    private static final double STAGGER_BONUS = 1.25D;

    protected final BloodMoonPlugin plugin;
    protected final EnemyKind kind;
    protected final Location home;
    protected final Random random = new Random();
    /** A rare form with other colours and one changed spell. */
    protected final boolean variant;
    protected Puppet self;
    protected Player target;
    protected int age;
    protected int phase = 1;

    private final EventEntities entities;
    private final List<Spell> spells = new ArrayList<>();
    private final Map<Spell, Integer> cooldowns = new HashMap<>();
    private final EffectRunner effects;
    private final Set<UUID> fighters = new HashSet<>();
    private Spell casting;
    private Spell lastSpell;
    private CastClock clock;
    private CastClock.Beat beat;
    private double castDamage;
    private int rest = 40;
    private int meleeRest;
    private int stagger;
    private int unwatched;
    private int missing;
    private int deathTicks;
    private Location lastAt;
    private boolean busy;
    private boolean closed;
    private Stance carry = Stance.IDLE;
    private double baseHealth;
    private boolean bossLike;
    private Runnable whenDead = () -> { };

    protected Encounter(BloodMoonPlugin plugin, EnemyKind kind, Location home, Player target, boolean variant) {
        this.plugin = plugin;
        this.kind = kind;
        this.home = home.clone();
        this.target = target;
        this.variant = variant;
        this.entities = plugin.getEventEntities();
        this.effects = new EffectRunner(plugin.getLogger());
    }

    // ─── For subclasses ──────────────────────────────────────────────────────

    /** Brings the enemy into the world. Most override this with an entrance of their own. */
    protected void enter() { emerge(home); }

    /** Runs every tick before the usual fight. Return true to skip the fight, for scripted moments. */
    protected boolean script() { return false; }

    /** Runs once each time the enemy enters a later phase. */
    protected void onPhase(int entered) { }

    /** Changes the damage of a hit; zero or less ignores the hit. */
    protected double onIncoming(Player attacker, double damage) { return damage; }

    /** After damage was taken. */
    protected void onHurt(Player attacker, double damage) { }

    /** Return true to survive a deadly hit. */
    protected boolean cheatsDeath() { return false; }

    protected void onMelee(Player victim) { }
    protected void onDeath() { }
    /** Always called last, also when an event is stopped. */
    protected void onClose() { }
    protected double meleeDamage() { return 4.0D; }
    protected int meleeInterval() { return 24; }
    protected double meleeReach() { return 2.7D; }
    protected float walkSpeed() { return 1.0F; }
    /** Distance the enemy likes to keep; zero walks right up to the player. */
    protected double keepsDistance() { return 0.0D; }
    /** Below one, spells come faster. */
    protected double haste() { return 1.0D; }
    protected int phaseFor(double healthShare) { return healthShare <= 0.5D ? 2 : 1; }
    protected List<Piece> look() { return variant ? Looks.variant(kind) : Looks.of(kind); }
    protected Skin skin() { return plugin.getConfigManager().getSkin(kind); }
    protected float size() { return Looks.scale(kind); }
    protected double startHealth() { return plugin.getConfigManager().getHealth(kind); }

    protected final Spell spell(String name) {
        Spell spell = new Spell(name);
        spells.add(spell);
        return spell;
    }

    protected final void forget(Spell spell) { spells.remove(spell); }

    protected final boolean emerge(Location at) {
        if (self != null || closed) {
            return self != null;
        }
        Puppet puppet = new Puppet(plugin, kind.title(), skin(), look(), size(), false);
        baseHealth = startHealth();
        if (!puppet.spawn(at, baseHealth)) {
            puppet.remove();
            close();
            return false;
        }
        self = puppet;
        plugin.getNPCManager().index(this, puppet.body());
        self.take(carry);
        return true;
    }

    /** The stance between spells. Steady arms keep props such as the scythe in place while walking. */
    protected final void carry(Stance stance) {
        carry = stance;
        if (self != null && casting == null && stagger == 0) {
            self.take(stance);
        }
    }

    // ─── Tick ────────────────────────────────────────────────────────────────

    /** Called by the manager once per tick. */
    public final void tick() {
        if (closed) {
            return;
        }
        age++;
        if (age == 1) {
            enter();
        }
        effects.tick();
        if (closed) {
            return;
        }
        if (deathTicks > 0) {
            tickDeath();
            return;
        }
        LivingEntity body = body();
        if (self != null && body == null) {
            // The chunk unloaded or something removed the body: there is nothing left to fight.
            if (++missing > 40) {
                close();
            }
            return;
        }
        missing = 0;
        at();
        if (age % 10 == 0) {
            chooseTarget();
        }
        if (target == null) {
            if (++unwatched > ABANDON_TICKS && !bossLike) {
                close();
                return;
            }
        } else {
            unwatched = 0;
        }
        if (self == null) {
            script();
            return;
        }
        cooldowns.replaceAll((spell, ticks) -> ticks - 1);
        meleeRest--;
        if (stagger > 0) {
            tickStagger();
        } else if (casting != null) {
            tickCast();
        } else if (!busy && !script()) {
            fight();
        }
        if (!closed && self != null) {
            self.tick();
            if (!self.hidden()) {
                self.rig().bar(showsBar() ? health() / maxHealth() : Double.NaN);
            }
        }
    }

    protected boolean showsBar() { return true; }

    /** Runs every tick for enemies that fly instead of walking. Return true to skip walking. */
    protected boolean glide(double distance) { return false; }

    private void fight() {
        if (target == null) {
            if (age % 80 == 0) {
                wander();
            }
            return;
        }
        double distance = distance(target);
        if (--rest <= 0 && startSpell(distance)) {
            return;
        }
        if (!glide(distance) && age % 6 == 0) {
            move(distance);
        }
        if (distance < meleeReach() && meleeRest <= 0 && meleeDamage() > 0.0D && canSee(target)) {
            melee(target);
        }
    }

    private void move(double distance) {
        double wanted = keepsDistance();
        if (wanted <= 0.0D || distance > wanted + 4.0D) {
            self.follow(target, walkSpeed());
        } else if (distance < wanted - 2.0D) {
            Vector away = at().toVector().subtract(target.getLocation().toVector()).setY(0);
            if (away.lengthSquared() < 0.01D) {
                away = new Vector(1, 0, 0);
            }
            Location retreat = Ground.reach(at(), at().add(away.normalize().multiply(5.0D)));
            self.walkTo(retreat, walkSpeed() * 1.1F);
        } else {
            if (age % 60 == 0) {
                Vector side = target.getLocation().toVector().subtract(at().toVector()).setY(0)
                    .rotateAroundY(random.nextBoolean() ? Math.PI / 2 : -Math.PI / 2);
                if (side.lengthSquared() > 0.01D) {
                    self.walkTo(Ground.reach(at(), at().add(side.normalize().multiply(3.5D))), walkSpeed());
                }
            }
            self.face(target.getEyeLocation());
        }
    }

    private void wander() {
        Location spot = Ground.stand(home.clone().add(random.nextInt(13) - 6, 0, random.nextInt(13) - 6), 4);
        if (spot != null) {
            self.walkTo(spot, 0.5F);
        }
    }

    protected final void melee(Player victim) {
        meleeRest = meleeInterval();
        self.face(victim.getEyeLocation());
        body().swingMainHand();
        if (hurt(victim, meleeDamage())) {
            onMelee(victim);
        }
    }

    // ─── Spells ──────────────────────────────────────────────────────────────

    private boolean startSpell(double distance) {
        List<Spell> ready = new ArrayList<>();
        int total = 0;
        boolean sight = canSee(target);
        for (Spell spell : spells) {
            if (cooldowns.getOrDefault(spell, 0) <= 0 && distance >= spell.minRange && distance <= spell.maxRange
                    && (sight || !spell.needsSight) && spell.when.getAsBoolean()) {
                ready.add(spell);
            }
        }
        if (ready.size() > 1) {
            ready.remove(lastSpell);
        }
        for (Spell spell : ready) {
            total += spell.weight;
        }
        if (total <= 0) {
            rest = 10;
            return false;
        }
        int pick = random.nextInt(total);
        for (Spell spell : ready) {
            pick -= spell.weight;
            if (pick < 0) {
                cast(spell);
                return true;
            }
        }
        return false;
    }

    protected final void cast(Spell spell) {
        if (casting != null) {
            finishCast(false);
        }
        casting = spell;
        lastSpell = spell;
        castDamage = 0.0D;
        clock = new CastClock(spell.windUp, spell.strike, spell.recovery);
        beat = null;
        double pace = plugin.getBloodMoonManager().getAbilityCadenceMultiplier() * haste();
        cooldowns.put(spell, (int) (spell.cooldown * pace));
        rest = (int) ((36 + random.nextInt(24)) * pace);
        if (!spell.mobile) {
            self.halt();
        }
        spell.onStart.run();
    }

    private void tickCast() {
        Spell spell = casting;
        CastClock.Beat now = clock.beat();
        boolean first = now != beat;
        beat = now;
        if (target != null && now != CastClock.Beat.RECOVERY && (now == CastClock.Beat.WIND_UP || spell.tracks)
                && self.stance().body() != Stance.Body.PRONE) {
            self.face(target.getEyeLocation());
        }
        switch (now) {
            case WIND_UP -> {
                if (first) {
                    self.take(spell.windStance);
                    Fx.sound(at(), spell.sound, 1.0F, spell.pitch);
                }
                spell.onWind.accept(clock.tick());
            }
            case STRIKE -> {
                if (first) {
                    self.take(spell.strikeStance);
                    spell.onStrike.run();
                }
                if (casting == spell) {
                    spell.onHold.accept(clock.tick());
                }
            }
            case RECOVERY -> {
                if (first) {
                    self.take(carry);
                }
            }
            case DONE -> finishCast(false);
        }
        if (casting == spell && clock != null) {
            clock.advance();
        }
    }

    /** Ends the strike now and leaves the usual opening. */
    protected final void endStrike() {
        if (clock != null) {
            clock.skipToRecovery();
        }
    }

    /** Stops the cast. When broken by the player, the enemy is left open. */
    protected final void finishCast(boolean broken) {
        Spell spell = casting;
        if (spell == null) {
            return;
        }
        casting = null;
        clock = null;
        spell.onEnd.run();
        if (broken) {
            stagger(50);
        } else if (self != null && deathTicks == 0 && self.stance() != carry) {
            self.take(carry);
        }
    }

    protected final boolean isCasting() { return casting != null; }

    /** Leaves the enemy kneeling and easier to hurt. */
    protected final void stagger(int ticks) {
        if (casting != null) {
            finishCast(false);
        }
        stagger = Math.max(stagger, ticks);
        self.halt();
        self.take(Stance.CROUCH);
        Fx.sound(at(), Sound.ITEM_SHIELD_BREAK, 0.9F, 0.7F);
    }

    protected final boolean isStaggered() { return stagger > 0; }

    private void tickStagger() {
        if (stagger % 4 == 0) {
            Fx.burst(at().add(0.0D, 1.7D, 0.0D), Particle.CRIT, 2, 0.3D, 0.0D);
        }
        if (--stagger == 0) {
            self.take(carry);
            rest = Math.max(rest, 12);
        }
    }

    // ─── Damage ──────────────────────────────────────────────────────────────

    /** Called by the listener. Returns the damage to apply; zero or less cancels the hit. */
    public final double takeHit(Player attacker, double damage) {
        if (closed || deathTicks > 0 || self == null) {
            return 0.0D;
        }
        double changed = onIncoming(attacker, damage * (1.0D - kind.armor()));
        if (changed <= 0.0D) {
            return 0.0D;
        }
        if (stagger > 0) {
            changed *= STAGGER_BONUS;
        }
        if (attacker != null) {
            join(attacker);
        }
        if (changed >= health() && cheatsDeath()) {
            return 0.0D;
        }
        Fx.sound(at(), kind.hurtSound(), 0.9F, kind.hurtPitch());
        if (casting != null && casting.breakDamage > 0.0D && beat != CastClock.Beat.RECOVERY) {
            castDamage += changed;
            if (castDamage >= casting.breakDamage) {
                finishCast(true);
            }
        }
        onHurt(attacker, changed);
        int next = phaseFor((health() - changed) / maxHealth());
        while (phase < next && health() > changed) {
            phase++;
            onPhase(phase);
        }
        return changed;
    }

    /** Every extra fighter makes the enemy tougher, so groups get a fight as well. */
    private void join(Player player) {
        if (!canFight(player) || !fighters.add(player.getUniqueId()) || fighters.size() == 1) {
            return;
        }
        LivingEntity body = body();
        double extra = baseHealth * HEALTH_PER_FIGHTER;
        setMaxHealth(baseHealth + extra * (fighters.size() - 1));
        body.setHealth(Math.min(maxHealth(), body.getHealth() + extra));
    }

    protected final void setMaxHealth(double value) {
        var attribute = body().getAttribute(ServerAttributes.maxHealth());
        if (attribute != null) {
            attribute.setBaseValue(value);
        }
    }

    /** Raises health for good and heals all of it. */
    protected final void strengthen(double factor) {
        baseHealth *= factor;
        setMaxHealth(maxHealth() * factor);
        body().setHealth(maxHealth());
    }

    protected final void heal(double amount) {
        LivingEntity body = body();
        if (body != null && !body.isDead() && amount > 0.0D) {
            body.setHealth(Math.min(maxHealth(), body.getHealth() + amount));
            Fx.burst(at().add(0.0D, 1.2D, 0.0D), Particle.HEART, 1, 0.3D, 0.0D);
        }
    }

    /** Hurts a player with this enemy as the source, so armour, totems and protection plugins count. */
    protected final boolean hurt(Player victim, double damage) {
        return hurtBy(victim, damage) > 0.0D;
    }

    /** Same as {@link #hurt}, but returns the health that was really lost. */
    protected final double hurtBy(Player victim, double damage) {
        if (victim == null || !canFight(victim)) {
            return 0.0D;
        }
        LivingEntity body = body();
        double before = victim.getHealth() + victim.getAbsorptionAmount();
        if (body == null) {
            victim.damage(damage);
        } else {
            victim.damage(damage, body);
        }
        return Math.max(0.0D, before - victim.getHealth() - victim.getAbsorptionAmount());
    }

    /** Hurts everyone in a circle once and pushes them away. */
    protected final List<Player> blast(Location centre, double radius, double damage, double push) {
        List<Player> hit = playersNear(centre, radius);
        for (Player player : hit) {
            if (hurt(player, damage) && push > 0.0D) {
                shove(player, centre, push);
            }
        }
        return hit;
    }

    protected final void shove(Player player, Location from, double strength) {
        Vector away = player.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (away.lengthSquared() < 0.01D) {
            away = new Vector(random.nextDouble() - 0.5D, 0, random.nextDouble() - 0.5D);
        }
        player.setVelocity(away.normalize().multiply(strength).setY(Math.min(0.55D, strength * 0.45D)));
    }

    protected final void give(Player player, PotionEffectType type, int ticks, int level) {
        player.addPotionEffect(new PotionEffect(type, ticks, level, false, true, true));
    }

    // ─── Things in the world ─────────────────────────────────────────────────

    protected final void run(Effect effect) { effects.add(effect); }

    protected final void later(int ticks, Runnable action) {
        int[] left = {ticks};
        run(() -> {
            if (--left[0] > 0) {
                return true;
            }
            action.run();
            return false;
        });
    }

    /** Runs {@code action} with 0, 1, 2… every {@code period} ticks. */
    protected final void repeat(int period, int times, IntConsumer action) {
        int[] tick = {0};
        run(() -> {
            if (tick[0] % period == 0) {
                action.accept(tick[0] / period);
            }
            return ++tick[0] < period * times;
        });
    }

    protected final <T extends Entity> T own(T entity) { return entities.own(entity); }
    protected final void discard(Entity entity) { entities.remove(entity); }

    protected final BlockDisplay block(Location at, Material material, float size) {
        return block(at, material, new Vector3f(size), true);
    }

    protected final BlockDisplay block(Location at, Material material, Vector3f size, boolean bright) {
        BlockData data = material.createBlockData();
        return flat(at).getWorld().spawn(flat(at), BlockDisplay.class, display -> {
            display.setBlock(data);
            display.setTransformation(new Transformation(new Vector3f(size).mul(-0.5F), new Quaternionf(), size,
                new Quaternionf()));
            if (bright) {
                display.setBrightness(new Display.Brightness(15, 15));
            }
            entities.own(display);
        });
    }

    protected final ItemDisplay item(Location at, ItemStack stack, float size) {
        return flat(at).getWorld().spawn(flat(at), ItemDisplay.class, display -> {
            display.setItemStack(stack.asOne());
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size),
                new Quaternionf()));
            display.setBrightness(new Display.Brightness(15, 15));
            entities.own(display);
        });
    }

    /** The add-ons of an enemy without a body. The caller moves it and must remove it. */
    protected final Rig apparition(Location at, List<Piece> pieces) {
        return new Rig(entities, at, pieces, 1.0F, false);
    }

    protected final Shot shoot(Display display, Vector velocity) {
        Shot shot = new Shot(entities, display, velocity);
        run(shot);
        return shot;
    }

    /** Resizes a prop smoothly around its centre. */
    protected final void resize(Display display, Vector3f size, int ticks) {
        if (display == null || !display.isValid()) {
            return;
        }
        Vector3f shift = display instanceof BlockDisplay ? new Vector3f(size).mul(-0.5F) : new Vector3f();
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(new Transformation(shift, new Quaternionf(), size, new Quaternionf()));
    }

    /** A prop that disappears after some time or with its owner. */
    protected final <T extends Display> T vanish(T display, int ticks) {
        int[] left = {ticks};
        run(new Effect() {
            @Override public boolean tick() { return --left[0] > 0; }
            @Override public void end() { discard(display); }
        });
        return display;
    }

    private static Location flat(Location at) {
        Location spot = at.clone();
        spot.setYaw(0.0F);
        spot.setPitch(0.0F);
        return spot;
    }

    /** A circle on the ground that fills up; whoever still stands in it when it is full gets hit. */
    protected final void warn(Location centre, double radius, int ticks, Color color, Runnable then) {
        int[] tick = {0};
        run(() -> {
            if (tick[0] % 3 == 0) {
                Fx.ring(centre, radius, color, 1.2F, 1.0D);
                Fx.ring(centre, radius * tick[0] / ticks, color, 0.8F, 1.0D);
            }
            if (++tick[0] < ticks) {
                return true;
            }
            then.run();
            return false;
        });
    }

    /** A shock wave along the ground. Jumping over it avoids it. */
    protected final void wave(Location centre, double radius, double speed, Color color, Consumer<Player> onHit) {
        Set<Player> struck = new HashSet<>();
        double[] reach = {0.8D};
        run(() -> {
            Fx.ring(centre, reach[0], color, 1.6F, 1.0D);
            for (Player player : playersNear(centre, radius + 1.0D)) {
                double distance = flatDistance(player.getLocation(), centre);
                double height = player.getLocation().getY() - centre.getY();
                if (Math.abs(distance - reach[0]) < speed + 0.35D && height < 0.45D && height > -1.5D && struck.add(player)) {
                    onHit.accept(player);
                }
            }
            reach[0] += speed;
            return reach[0] < radius;
        });
    }

    /** Carries the body along an arc to a spot. Walking and casting wait until it lands. */
    protected final void leap(Location to, double height, int ticks, Stance stance, IntConsumer onWay, Runnable onLand) {
        Location from = at();
        Location goal = Ground.reach(from, to);
        busy = true;
        self.take(stance);
        self.halt();
        Vector way = goal.toVector().subtract(from.toVector());
        float yaw = way.lengthSquared() > 0.01D ? from.clone().setDirection(way).getYaw() : from.getYaw();
        int[] tick = {0};
        run(new Effect() {
            @Override public boolean tick() {
                if (deathTicks > 0) {
                    return false;
                }
                double along = Math.min(1.0D, (double) ++tick[0] / ticks);
                Location step = from.clone().add(way.clone().multiply(along));
                step.setY(step.getY() + Math.sin(along * Math.PI) * height);
                step.setYaw(yaw);
                step.setPitch(0.0F);
                self.place(step);
                onWay.accept(tick[0]);
                return along < 1.0D;
            }
            @Override public void end() {
                busy = false;
                if (!closed && deathTicks == 0 && self != null) {
                    self.take(carry);
                    onLand.run();
                }
            }
        });
    }

    // ─── Queries ─────────────────────────────────────────────────────────────

    protected final LivingEntity body() { return self == null ? null : self.body(); }

    /** Where the enemy is; its starting point before it has a body. */
    public final Location at() {
        LivingEntity body = body();
        if (body != null) {
            lastAt = body.getLocation();
        }
        // A dying body no longer counts as valid, but everything that follows still needs its place.
        return lastAt == null ? lastSeen() : lastAt.clone();
    }

    /** Where it is before it has a body. */
    protected Location lastSeen() { return home.clone(); }

    protected final Location hand() {
        return at().add(0.0D, 1.35D * Looks.scale(kind), 0.0D).add(at().getDirection().setY(0).multiply(0.6D));
    }

    protected final double distance(Player player) {
        return player.getWorld() == at().getWorld() ? player.getLocation().distance(at()) : Double.MAX_VALUE;
    }

    protected static double flatDistance(Location a, Location b) { return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()); }

    protected final boolean canSee(Player player) {
        return Ground.sees(at().add(0.0D, 1.6D, 0.0D), player.getEyeLocation());
    }

    protected final List<Player> playersNear(Location centre, double radius) {
        return centre.getWorld().getPlayers().stream().filter(Encounter::canFight)
            .filter(player -> player.getLocation().distanceSquared(centre) <= radius * radius).toList();
    }

    public static boolean canFight(Player player) {
        return player.isOnline() && !player.isDead() && player.isValid()
            && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    private void chooseTarget() {
        World world = at().getWorld();
        if (target != null && (!canFight(target) || target.getWorld() != world || distance(target) > range() * 1.6D)) {
            target = null;
        }
        Player closest = world.getPlayers().stream().filter(Encounter::canFight).filter(this::wants)
            .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(at()))).orElse(null);
        if (closest == null) {
            return;
        }
        double distance = distance(closest);
        if (distance > GIVE_UP_DISTANCE) {
            target = null;
        } else if (distance <= range() && (target == null || distance < distance(target) * 0.6D)) {
            target = closest;
        }
    }

    /** Which players this enemy cares about. */
    protected boolean wants(Player player) { return true; }
    protected double range() { return kind.range(); }

    public final double health() { return body() == null ? 0.0D : body().getHealth(); }

    public final double maxHealth() {
        LivingEntity body = body();
        var attribute = body == null ? null : body.getAttribute(ServerAttributes.maxHealth());
        return attribute == null ? 1.0D : Math.max(1.0D, attribute.getValue());
    }

    public final EnemyKind kind() { return kind; }
    public final boolean isVariant() { return variant; }
    public final boolean isOver() { return closed || deathTicks > 0; }
    public final boolean isClosed() { return closed; }
    public final Puppet puppet() { return self; }
    public final Set<UUID> fighters() { return Set.copyOf(fighters); }

    /** Marks part of a rare event, which counts and pays out on its own terms. */
    protected final void partOfEvent() { bossLike = true; }
    public final boolean isPartOfEvent() { return bossLike; }

    public final void onDeathCall(Runnable action) { whenDead = action; }

    // ─── End ─────────────────────────────────────────────────────────────────

    /** The body died. Effects stop at once; the add-ons fall off and fade. */
    public final void die() {
        if (isOver()) {
            return;
        }
        deathTicks = DEATH_TICKS;
        finishCast(false);
        Location spot = at();
        effects.endAll();
        Fx.sound(spot, kind.deathSound(), 1.0F, kind.deathPitch());
        Rig rig = self.rig();
        rig.hideBar();
        rig.shed(null);
        onDeath();
        plugin.getSignatureLoot().reward(this, spot);
        whenDead.run();
    }

    private void tickDeath() {
        deathTicks--;
        if (self != null && self.rig() != null && deathTicks == 18) {
            self.rig().fade();
        }
        if (deathTicks == 0) {
            close();
        }
    }

    /** Removes the enemy and everything it created. Safe to call more than once. */
    public final void close() {
        if (closed) {
            return;
        }
        try {
            finishCast(false);
            closed = true;
            effects.close();
            onClose();
        } finally {
            // Whatever goes wrong above, the body must not stay behind.
            closed = true;
            effects.close();
            if (self != null) {
                self.remove();
            }
            plugin.getNPCManager().forget(this);
        }
    }
}

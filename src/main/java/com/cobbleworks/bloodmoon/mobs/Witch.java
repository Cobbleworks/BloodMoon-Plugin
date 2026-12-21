package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Effect;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.encounter.Puppet;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Stance;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** A caster who hides between two false reflections of herself. */
public final class Witch extends Witchcraft {

    private static final int MIRROR_TICKS = 260;
    private static final double MIRROR_STEP = 0.3D;

    /** A mirrored body: the hat bends the other way and the book floats on the other side. */
    private final class Reflection {
        final Puppet puppet;
        final double turn;
        Stance shown = Stance.IDLE;

        Reflection(Puppet puppet, double turn) {
            this.puppet = puppet;
            this.turn = turn;
        }

        void tick(Vector fromTarget) {
            LivingEntity body = puppet.body();
            if (body == null || target == null) {
                return;
            }
            if (shown != self.stance()) {
                shown = self.stance();
                puppet.take(shown);
            }
            Location now = body.getLocation();
            Vector way = target.getLocation().add(fromTarget.clone().rotateAroundY(turn)).toVector().subtract(now.toVector()).setY(0);
            if (way.length() > MIRROR_STEP) {
                Location next = Ground.stand(now.clone().add(way.normalize().multiply(MIRROR_STEP)), 2);
                if (next != null) {
                    puppet.place(next);
                }
            }
            puppet.face(target.getEyeLocation());
            puppet.tick();
            puppet.rig().bar(health() / maxHealth());
        }
    }

    private final List<Reflection> mirrors = new ArrayList<>();

    public Witch(BloodMoonPlugin plugin, Location home, Player target, boolean variant) {
        super(plugin, home, target, variant);
        spell("Mirror Image").cooldown(560).weight(16).range(0, 18).windUp(24, Stance.THROW).strike(8, Stance.AIM).recovery(6)
            .sound(Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1.0F).when(mirrors::isEmpty).onStart(() -> self.spin(30.0F))
            .onWind(tick -> Fx.burst(at().add(0, 1, 0), Particle.WITCH, 4, 0.5D, 0.05D)).onStrike(this::mirror)
            .onEnd(() -> self.spin(0.0F));
        lightningMark(2);
        hexCircle();
        voidCage();
        switching().when(mirrors::isEmpty);
        potionVolley(3);
        wisps(variant ? 5 : 3);
    }

    @Override
    protected void enter() {
        Fx.sound(home, Sound.ENTITY_WITCH_AMBIENT, 1.2F, 0.7F);
        Fx.burst(home.clone().add(0, 1, 0), Particle.WITCH, 40, 0.5D, 0.2D);
        emerge(home);
    }

    // ─── Mirror Image ────────────────────────────────────────────────────────

    private void mirror() {
        self.spin(0.0F);
        if (target == null) {
            return;
        }
        Vector from = at().toVector().subtract(target.getLocation().toVector()).setY(0);
        double reach = Math.max(4.5D, Math.min(7.0D, from.length()));
        Vector spoke = from.lengthSquared() < 0.1D ? new Vector(reach, 0, 0) : from.normalize().multiply(reach);
        List<Location> spots = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Location spot = Ground.stand(target.getLocation().add(spoke.clone().rotateAroundY(i * Math.PI * 2 / 3)), 4);
            if (spot == null) {
                // No room for three: better no trick than one that gives itself away.
                return;
            }
            spots.add(spot);
        }
        int real = random.nextInt(3);
        Location mine = spots.get(real);
        for (int i = 1; i < 3; i++) {
            Location spot = spots.get((real + i) % 3);
            Puppet copy = new Puppet(plugin, kind().title(), skin(), look(), size(), true);
            if (!copy.spawn(spot, 20.0D)) {
                copy.remove();
                continue;
            }
            Reflection reflection = new Reflection(copy, i * Math.PI * 2 / 3);
            plugin.getNPCManager().link(copy.body(), (player, damage) -> shatter(reflection, player));
            mirrors.add(reflection);
        }
        self.place(mine);
        Collections.shuffle(mirrors, random);
        for (Location spot : spots) {
            Fx.burst(spot.clone().add(0, 1, 0), Particle.WITCH, 30, 0.4D, 0.1D);
            Fx.sound(spot, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.0F, 1.0F);
        }
        int[] tick = {0};
        run(new Effect() {
            @Override public boolean tick() {
                if (target != null) {
                    Vector fromTarget = at().toVector().subtract(target.getLocation().toVector()).setY(0);
                    List.copyOf(mirrors).forEach(reflection -> reflection.tick(fromTarget));
                }
                return !mirrors.isEmpty() && ++tick[0] < MIRROR_TICKS;
            }
            @Override public void end() { dissolve(); }
        });
    }

    /** The wrong one: it breaks like glass and curses whoever struck it. */
    private void shatter(Reflection reflection, Player attacker) {
        if (!mirrors.remove(reflection)) {
            return;
        }
        LivingEntity body = reflection.puppet.body();
        if (body != null) {
            Fx.crumbs(body.getLocation().add(0, 1, 0), Material.PINK_STAINED_GLASS, 60, 0.4D);
            Fx.sound(body.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0F, 0.7F);
        }
        reflection.puppet.remove();
        hurt(attacker, 3.0D);
        give(attacker, PotionEffectType.SLOWNESS, 60, 1);
        give(attacker, PotionEffectType.DARKNESS, 60, 0);
        Fx.dust(attacker.getLocation().add(0, 1, 0), Fx.VIOLET, 1.6F, 24, 0.4D);
    }

    private void dissolve() {
        for (Reflection reflection : mirrors) {
            LivingEntity body = reflection.puppet.body();
            if (body != null) {
                Fx.burst(body.getLocation().add(0, 1, 0), Particle.WITCH, 20, 0.4D, 0.1D);
            }
            reflection.puppet.remove();
        }
        mirrors.clear();
    }

    @Override
    protected void onHurt(Player attacker, double damage) {
        super.onHurt(attacker, damage);
        if (!mirrors.isEmpty() && attacker != null) {
            Fx.sound(at(), Sound.BLOCK_GLASS_BREAK, 1.2F, 0.5F);
            dissolve();
            stagger(60);
        }
    }

    // ─── Reactions ───────────────────────────────────────────────────────────

    /** Unravelling: the point of her hat burns off and she casts faster. */
    @Override
    protected void onPhase(int entered) {
        Fx.sound(at(), Sound.ENTITY_WITCH_CELEBRATE, 1.0F, 0.6F);
        run(() -> {
            if (age % 3 == 0 && self != null) {
                Fx.dust(at().add(0, 2.6, 0), Fx.VIOLET, 1.1F, 1, 0.15D);
            }
            return true;
        });
        self.rig().paint(Looks.EYES, Material.REDSTONE_BLOCK, true);
    }

    @Override
    protected double haste() { return phase > 1 ? 0.78D : 1.0D; }

    @Override
    protected void onClose() { dissolve(); }
}

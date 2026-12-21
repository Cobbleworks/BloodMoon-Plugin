package com.cobbleworks.bloodmoon.event;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.encounter.Puppet;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Stance;
import com.cobbleworks.bloodmoon.loot.Signature;
import com.cobbleworks.bloodmoon.mobs.Scarecrow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

/**
 * Nine scarecrows in a ring. They move only while nobody looks, and only one of them is alive.
 * The crow on his shoulder does not fly away when somebody comes close; all the others do.
 */
final class SilentField extends SpecialEvent {

    static final int RADIUS = 11;
    private static final int COUNT = 9;
    private static final double CROW_FEAR = 6.0D;

    private static final class Dummy {
        final Puppet puppet;
        final Location start;
        boolean crowGone;

        Dummy(Puppet puppet, Location start) {
            this.puppet = puppet;
            this.start = start;
        }
    }

    private final List<Dummy> dummies = new ArrayList<>();
    private Scarecrow real;
    private Location realStart;
    private boolean found;

    SilentField(BloodMoonPlugin plugin, Location centre) { super(plugin, centre); }

    @Override
    protected void begin() {
        int alive = random.nextInt(COUNT);
        for (int i = 0; i < COUNT; i++) {
            double angle = i * Math.PI * 2 / COUNT;
            Location spot = Ground.stand(centre.clone().add(Math.cos(angle) * 9.0D, 0, Math.sin(angle) * 9.0D), 4);
            if (spot == null) {
                spot = centre.clone();
            }
            spot.setDirection(centre.toVector().subtract(spot.toVector()));
            if (i == alive) {
                realStart = spot;
                real = add(new Scarecrow(plugin, spot, null, false).inField());
                real.onDeathCall(this::reward);
            } else {
                dummy(spot);
            }
        }
        Fx.sound(centre, Sound.ENTITY_PARROT_IMITATE_PHANTOM, 3.0F, 0.4F);
    }

    private void dummy(Location spot) {
        Puppet puppet = new Puppet(plugin, EnemyKind.SCARECROW.title(), plugin.getConfigManager().getSkin(EnemyKind.SCARECROW),
            Looks.falseScarecrow(), 1.0F, false);
        if (!puppet.spawn(spot, 20.0D)) {
            puppet.remove();
            return;
        }
        puppet.take(Stance.IDLE);
        puppet.hold(spot);
        Dummy dummy = new Dummy(puppet, spot.clone());
        plugin.getNPCManager().link(puppet.body(), (player, damage) -> wrong(dummy, player));
        dummies.add(dummy);
    }

    @Override
    protected void play() {
        if (real.isClosed() || real.isOver()) {
            if (!found) {
                fold();
            }
            return;
        }
        if (!real.isHung()) {
            if (!dummies.isEmpty()) {
                collapse();
            }
            return;
        }
        Player nearest = playersWithin(28.0D).stream()
            .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(centre))).orElse(null);
        for (Dummy dummy : List.copyOf(dummies)) {
            LivingEntity body = dummy.puppet.body();
            if (body == null) {
                dummy.puppet.remove();
                dummies.remove(dummy);
                continue;
            }
            body.setRotation(body.getLocation().getYaw(), 38.0F);
            Location now = body.getLocation();
            if (!dummy.crowGone && !playersNear(now, CROW_FEAR).isEmpty()) {
                dummy.crowGone = true;
                dummy.puppet.rig().show(Looks.CROW, false);
                real.releaseCrow(now);
            }
            if (nearest != null) {
                sneak(now, dummy.start, nearest, dummy.puppet);
            }
            dummy.puppet.tick();
        }
        if (nearest != null && real.puppet() != null) {
            sneak(real.at(), realStart, nearest, real.puppet());
        }
    }

    private void sneak(Location now, Location start, Player prey, Puppet puppet) {
        if (Scarecrow.isWatched(now, plugin)) {
            return;
        }
        Player closest = playersNear(now, 28.0D).stream()
            .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(now))).orElse(prey);
        Location next = Scarecrow.creep(now, closest.getLocation(), 1.7D);
        if (next != null) {
            puppet.hold(next);
            puppet.body().setRotation(next.getYaw(), 38.0F);
            if (age % 26 == 0) {
                Fx.sound(next, Sound.BLOCK_WOOD_STEP, 0.4F, 0.6F);
            }
            return;
        }
        if (closest.getLocation().distanceSquared(now) < 6.0D) {
            // It reached somebody's back: a scratch, and it is on its old post again.
            closest.damage(3.0D);
            closest.addPotionEffect(new org.bukkit.potion.PotionEffect(PotionEffectType.DARKNESS, 40, 0, false, true, true));
            Fx.sound(now, Sound.ENTITY_PARROT_IMITATE_RAVAGER, 1.0F, 0.6F);
            Fx.crumbs(now.clone().add(0, 1, 0), Material.HAY_BLOCK, 30, 0.4D);
            puppet.hold(start);
            puppet.body().setRotation(start.getYaw(), 38.0F);
        }
    }

    private List<Player> playersNear(Location at, double radius) {
        return playersWithin(48.0D).stream().filter(player -> player.getLocation().distanceSquared(at) <= radius * radius).toList();
    }

    /** The wrong one bursts into crows that go for whoever hit it. */
    private void wrong(Dummy dummy, Player attacker) {
        if (!dummies.remove(dummy)) {
            return;
        }
        LivingEntity body = dummy.puppet.body();
        Location spot = body == null ? dummy.start : body.getLocation();
        dummy.puppet.remove();
        Fx.crumbs(spot.clone().add(0, 1.2, 0), Material.HAY_BLOCK, 80, 0.5D);
        Fx.sound(spot, Sound.BLOCK_GRASS_BREAK, 1.2F, 0.5F);
        real.burstIntoCrows(spot, attacker);
    }

    private void collapse() {
        found = true;
        for (Dummy dummy : dummies) {
            Fx.crumbs(dummy.start.clone().add(0, 1, 0), Material.HAY_BLOCK, 30, 0.4D);
            dummy.puppet.remove();
        }
        dummies.clear();
    }

    private void reward() {
        found = true;
        Location spot = real.at();
        for (Player player : winners(spot)) {
            plugin.getLedger().recordEvent(player, RareEvent.FIELD);
            plugin.getSignatureLoot().eventReward(player, spot, Signature.EFFIGY, 0.4D, 2);
        }
        later(60, this::fold);
    }

    @Override
    protected void onEnd() {
        dummies.forEach(dummy -> dummy.puppet.remove());
        dummies.clear();
    }
}

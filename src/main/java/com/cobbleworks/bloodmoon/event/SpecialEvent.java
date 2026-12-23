package com.cobbleworks.bloodmoon.event;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Effect;
import com.cobbleworks.bloodmoon.encounter.EffectRunner;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A rare scene of a Blood Moon. Built only from displays and enemies, so it leaves nothing behind. */
abstract class SpecialEvent {

    private static final int DESERTED_TICKS = 60 * 20;
    private static final int FOLD_TICKS = 20;

    protected final BloodMoonPlugin plugin;
    protected final Location centre;
    protected final Random random = new Random();
    protected int age;
    private final EffectRunner effects;
    private final List<Encounter> enemies = new ArrayList<>();
    private final List<Display> scenery = new ArrayList<>();
    private final Set<UUID> participants = new HashSet<>();
    private int deserted;
    private int folding = -1;
    private boolean ended;

    SpecialEvent(BloodMoonPlugin plugin, Location centre) {
        this.plugin = plugin;
        this.centre = centre.clone();
        this.centre.setYaw(0.0F);
        this.centre.setPitch(0.0F);
        this.effects = new EffectRunner(plugin.getLogger());
    }

    /** Runs once when the scene appears. */
    protected abstract void begin();

    /** Runs every tick while the scene is open. */
    protected abstract void play();

    /** Removes what the subclass created itself. */
    protected void onEnd() { }

    final boolean isEnded() { return ended; }
    final Location centre() { return centre.clone(); }

    final void tick() {
        if (ended) {
            return;
        }
        if (age++ == 0) {
            begin();
        }
        effects.tick();
        if (folding >= 0) {
            if (folding-- == 0) {
                end();
            }
            return;
        }
        for (Encounter enemy : enemies) {
            participants.addAll(enemy.fighters());
        }
        deserted = playersWithin(watchRadius()).isEmpty() ? deserted + 1 : 0;
        if (deserted > DESERTED_TICKS) {
            fold();
            return;
        }
        play();
    }

    protected double watchRadius() { return 64.0D; }

    /** Lets the scenery shrink away, then ends the event. */
    protected final void fold() {
        if (folding >= 0) {
            return;
        }
        folding = FOLD_TICKS;
        scenery.forEach(display -> shape(display, new Vector3f(), FOLD_TICKS - 2));
        enemies.stream().filter(enemy -> !enemy.isOver()).forEach(Encounter::close);
    }

    /** Removes everything at once. */
    final void end() {
        if (ended) {
            return;
        }
        ended = true;
        effects.close();
        onEnd();
        List.copyOf(enemies).forEach(Encounter::close);
        scenery.forEach(plugin.getEventEntities()::remove);
        scenery.clear();
    }

    protected final <T extends Encounter> T add(T enemy) {
        enemies.add(enemy);
        plugin.getNPCManager().add(enemy);
        return enemy;
    }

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

    /** A box standing on {@code foot} that grows into place. */
    protected final BlockDisplay prop(Location foot, BlockData data, float width, float height, float depth, boolean bright) {
        Location at = foot.clone();
        at.setYaw(0.0F);
        at.setPitch(0.0F);
        BlockDisplay display = at.getWorld().spawn(at, BlockDisplay.class, spawned -> {
            spawned.setBlock(data);
            spawned.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(), new Quaternionf()));
            spawned.setViewRange(2.0F);
            if (bright) {
                spawned.setBrightness(new Display.Brightness(15, 15));
            }
            plugin.getEventEntities().own(spawned);
        });
        scenery.add(display);
        // A display ignores a size change sent in the tick it appears.
        later(2, () -> shape(display, new Vector3f(width, height, depth), 18));
        return display;
    }

    protected final BlockDisplay prop(Location foot, Material material, float width, float height, float depth) {
        return prop(foot, material.createBlockData(), width, height, depth, false);
    }

    protected static void shape(Display display, Vector3f size, int ticks) {
        if (display.isValid()) {
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(ticks);
            display.setTransformation(new Transformation(new Vector3f(-size.x / 2.0F, 0.0F, -size.z / 2.0F), new Quaternionf(), size,
                new Quaternionf()));
        }
    }

    protected final List<Player> playersWithin(double radius) {
        return centre.getWorld().getPlayers().stream().filter(Encounter::canFight)
            .filter(player -> player.getLocation().distanceSquared(centre) <= radius * radius).toList();
    }

    /** Everyone who fought and is still close enough to collect a reward. */
    protected final List<Player> winners(Location near) {
        return participants.stream().map(Bukkit::getPlayer).filter(player -> player != null && player.isOnline()
            && player.getWorld() == near.getWorld() && player.getLocation().distanceSquared(near) < 64 * 64).toList();
    }
}

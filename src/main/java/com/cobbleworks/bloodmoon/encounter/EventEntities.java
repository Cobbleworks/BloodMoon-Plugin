package com.cobbleworks.bloodmoon.encounter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * The one list of everything a Blood Moon puts into a world. Whatever is on it is never saved, and
 * the final sweep removes it even if its own controller failed to.
 */
public final class EventEntities {

    /** Survives a crash, so leftovers can be recognised when their chunk loads again. */
    public static final String TAG = "bloodmoon-event";

    private final Map<UUID, Entity> live = new HashMap<>();

    /** Takes responsibility for an entity: not saved, no item pickup, removed with the event. */
    public <T extends Entity> T own(T entity) {
        entity.setPersistent(false);
        entity.addScoreboardTag(TAG);
        if (entity instanceof LivingEntity living) {
            living.setCanPickupItems(false);
        }
        live.put(entity.getUniqueId(), entity);
        return entity;
    }

    public boolean owns(Entity entity) {
        return entity != null && live.containsKey(entity.getUniqueId());
    }

    public void remove(Entity entity) {
        if (entity != null) {
            live.remove(entity.getUniqueId());
            entity.remove();
        }
    }

    /** Forgets entities that died or were removed elsewhere. */
    public void prune() {
        live.values().removeIf(entity -> !entity.isValid());
    }

    public int count(World world) {
        prune();
        return (int) live.values().stream().filter(entity -> world == null || entity.getWorld() == world).count();
    }

    /** Removes everything in one world, or everywhere when {@code world} is null. */
    public int removeAll(World world) {
        List<Entity> doomed = live.values().stream()
            .filter(entity -> world == null || entity.getWorld() == world).toList();
        int removed = 0;
        for (Entity entity : doomed) {
            removed += entity.isValid() ? 1 : 0;
            remove(entity);
        }
        return removed;
    }

    /** Deletes tagged entities nobody owns any more, for example after a crash. */
    public int sweep(Collection<? extends Entity> candidates) {
        int removed = 0;
        for (Entity entity : new ArrayList<>(candidates)) {
            if (!(entity instanceof Player) && !owns(entity)
                    && (entity.getScoreboardTags().contains(TAG) || isLegacyHealthBar(entity))) {
                entity.remove();
                removed++;
            }
        }
        return removed;
    }

    /** Older releases built health bars from armour stands without a tag. */
    private static boolean isLegacyHealthBar(Entity entity) {
        if (!(entity instanceof ArmorStand stand) || !stand.isInvisible() || !stand.isMarker() || !stand.isSmall()) {
            return false;
        }
        String name = stand.getCustomName();
        return name != null && name.contains("§7[") && (name.contains("§c■") || name.contains("§7□"));
    }
}

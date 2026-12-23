package com.cobbleworks.bloodmoon.effects;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;

/** The Ghost's grip: the item in one slot stays where it is but cannot be used for a moment. */
public final class ItemLock {

    private record Grip(int slot, long until) { }

    private final Map<UUID, Grip> grips = new HashMap<>();

    public void lock(Player player, int slot, int ticks) {
        grips.put(player.getUniqueId(), new Grip(slot, System.currentTimeMillis() + ticks * 50L));
    }

    public boolean isLocked(Player player) {
        Grip grip = grips.get(player.getUniqueId());
        if (grip == null) {
            return false;
        }
        if (System.currentTimeMillis() >= grip.until()) {
            grips.remove(player.getUniqueId());
            return false;
        }
        return player.getInventory().getHeldItemSlot() == grip.slot();
    }

    public void release(Player player) { grips.remove(player.getUniqueId()); }

    public void releaseAll() { grips.clear(); }
}

package com.cobbleworks.bloodmoon.encounter;

import org.bukkit.entity.Player;

/** Something a player can hit that is not a full enemy, such as a mirror image. */
@FunctionalInterface
public interface HitTarget {
    void onHit(Player attacker, double damage);
}

package com.cobbleworks.bloodmoon.listeners;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Lingering effects on players: how they are cured, and that they end with a death or a logout. */
public final class PlayerListener implements Listener {

    private final BloodMoonPlugin plugin;

    public PlayerListener(BloodMoonPlugin plugin) { this.plugin = plugin; }

    /** The Ghost holds on to one slot: the item stays in the inventory but cannot be used for a moment. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && plugin.getItemLock().isLocked(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getItem() != null && plugin.getItemLock().isLocked(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Material type = event.getItem().getType();
        if (type == Material.MILK_BUCKET) {
            plugin.getBleedEffect().cancelBleed(event.getPlayer());
            plugin.getInfectionEffect().cancelInfection(event.getPlayer());
        } else if (type == Material.GOLDEN_APPLE || type == Material.ENCHANTED_GOLDEN_APPLE) {
            plugin.getInfectionEffect().cancelInfection(event.getPlayer());
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        clear(event.getEntity());
        plugin.getBloodMoonManager().leaveNight(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) { clear(event.getPlayer()); }

    private void clear(Player player) {
        plugin.getBleedEffect().cancelBleed(player);
        plugin.getInfectionEffect().cancelInfection(player);
        plugin.getItemLock().release(player);
    }
}

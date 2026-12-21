package com.cobbleworks.bloodmoon.listeners;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.effects.EventProps;
import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.weather.LightningStrikeEvent;

/**
 * Keeps Blood Moon storms from burning down the world and event props out of hoppers.
 */
public final class WorldProtectionListener implements Listener {

    /** Fires on these blocks burn forever by design, such as fireplaces. */
    private static final Set<Material> ETERNAL_FIRE_BASES = EnumSet.of(
        Material.NETHERRACK, Material.MAGMA_BLOCK, Material.SOUL_SAND, Material.SOUL_SOIL, Material.BEDROCK);

    private final BloodMoonPlugin plugin;

    public WorldProtectionListener(BloodMoonPlugin plugin) {
        this.plugin = plugin;
    }

    /** Storm lightning keeps its look and sound but no longer ignites, hurts, or transforms anything. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onStormLightning(LightningStrikeEvent event) {
        if (event.getCause() != LightningStrikeEvent.Cause.WEATHER
                || !plugin.getBloodMoonManager().isActive(event.getWorld())) {
            return;
        }
        Location strike = event.getLightning().getLocation();
        event.setCancelled(true);
        event.getWorld().strikeLightningEffect(strike);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFireSpread(BlockIgniteEvent event) {
        if (stopsIgnition(event.getCause()) && plugin.getBloodMoonManager().isFireProtected(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    /**
     * Fire that can neither spread nor consume its fuel would wait for the protection to end,
     * so put it out instead.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (!plugin.getBloodMoonManager().isFireProtected(event.getBlock().getWorld())) {
            return;
        }
        event.setCancelled(true);
        Block fire = event.getIgnitingBlock();
        if (fire == null) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (fire.getType() == Material.FIRE
                    && !ETERNAL_FIRE_BASES.contains(fire.getRelative(BlockFace.DOWN).getType())) {
                fire.setType(Material.AIR);
            }
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        if (event.getItem().hasMetadata(EventProps.PROP_METADATA)) {
            event.setCancelled(true);
        }
    }

    static boolean stopsIgnition(BlockIgniteEvent.IgniteCause cause) {
        return cause == BlockIgniteEvent.IgniteCause.SPREAD || cause == BlockIgniteEvent.IgniteCause.LIGHTNING;
    }
}

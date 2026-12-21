package com.cobbleworks.bloodmoon.listeners;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.HitTarget;
import java.util.EnumSet;
import java.util.Set;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesLoadEvent;

/** Connects Bukkit's damage and death events to the enemies and everything they summon. */
public final class NPCListener implements Listener {

    /** The surroundings do not decide these fights. */
    private static final Set<DamageCause> IGNORED = EnumSet.of(DamageCause.SUFFOCATION, DamageCause.FALL, DamageCause.DROWNING,
        DamageCause.LIGHTNING, DamageCause.CONTACT, DamageCause.CRAMMING, DamageCause.FREEZE, DamageCause.FLY_INTO_WALL,
        DamageCause.HOT_FLOOR, DamageCause.CAMPFIRE, DamageCause.FIRE, DamageCause.LAVA, DamageCause.FALLING_BLOCK,
        DamageCause.STARVATION, DamageCause.DRYOUT);

    private final BloodMoonPlugin plugin;

    public NPCListener(BloodMoonPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        Entity victim = event.getEntity();
        Encounter enemy = plugin.getNPCManager().encounterOf(victim);
        HitTarget link = enemy == null ? plugin.getNPCManager().linkOf(victim) : null;
        if (event.getCause() == DamageCause.KILL || event.getCause() == DamageCause.VOID) {
            return;
        }
        Entity source = event instanceof EntityDamageByEntityEvent by ? by.getDamager() : null;
        Player attacker = playerBehind(source);
        if (enemy == null && link == null) {
            // Summoned creatures fight players and nobody else, so pets, villagers, and animals are safe.
            if (source != null && plugin.getEventEntities().owns(source) && !(source instanceof Tameable pet && pet.isTamed())
                    && !(victim instanceof Player)) {
                event.setCancelled(true);
            }
            return;
        }
        if (IGNORED.contains(event.getCause()) || (source != null && attacker == null)
                || (attacker != null && !Encounter.canFight(attacker) && attacker.getGameMode() != org.bukkit.GameMode.CREATIVE)) {
            event.setCancelled(true);
            return;
        }
        if (link != null) {
            event.setCancelled(true);
            if (attacker != null) {
                link.onHit(attacker, event.getDamage());
            }
            return;
        }
        double damage = enemy.takeHit(attacker, event.getDamage());
        if (damage <= 0.0D) {
            event.setCancelled(true);
        } else {
            event.setDamage(damage);
        }
    }

    /** The player responsible for a hit: directly, by arrow, trident, or potion, through a pet, or with TNT. */
    private static Player playerBehind(Entity source) {
        return switch (source) {
            case null -> null;
            case Player player -> player;
            case Projectile projectile when projectile.getShooter() instanceof Player player -> player;
            case AreaEffectCloud cloud when cloud.getSource() instanceof Player player -> player;
            case TNTPrimed tnt when tnt.getSource() instanceof Player player -> player;
            case Tameable pet when pet.getOwner() instanceof Player player -> player;
            default -> null;
        };
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(EntityDeathEvent event) {
        Encounter enemy = plugin.getNPCManager().encounterOf(event.getEntity());
        if (enemy == null && !plugin.getEventEntities().owns(event.getEntity())) {
            return;
        }
        // Copies wear equipment that only looks real, so nothing an event entity carries may ever drop.
        event.getDrops().clear();
        event.setDroppedExp(0);
        if (enemy != null) {
            enemy.die();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() == null) {
            return;
        }
        boolean spirit = event.getEntity() instanceof Tameable pet && pet.isTamed();
        if (spirit) {
            return;
        }
        boolean enemyTarget = plugin.getNPCManager().encounterOf(event.getTarget()) != null
            || plugin.getNPCManager().linkOf(event.getTarget()) != null;
        boolean strayMinion = plugin.getEventEntities().owns(event.getEntity()) && !(event.getTarget() instanceof Player);
        if (enemyTarget || strayMinion) {
            event.setCancelled(true);
        }
    }

    /** No leads, name tags, armour, or food for event creatures: whatever is put on them would vanish with them. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (plugin.getEventEntities().owns(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    /** Real rabbits nibble carrots and real zombies trample eggs. The ones of an event do not. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChangeBlock(EntityChangeBlockEvent event) {
        if (plugin.getEventEntities().owns(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** Farmland, pressure plates, and tripwires do not notice them either. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onStep(EntityInteractEvent event) {
        if (plugin.getEventEntities().owns(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** Removes what a crashed server left behind as soon as its chunk loads. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) { plugin.getEventEntities().sweep(event.getEntities()); }
}

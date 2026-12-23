package com.cobbleworks.bloodmoon.event;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

/** Decides whether a night gets a rare event, finds a place for it, and makes sure it ends. */
public final class SpecialEvents {

    private static final int EARLIEST = 60 * 20;
    private static final int LATEST = 4 * 60 * 20;
    private static final int RETRY = 5;

    private static final class Plan {
        final RareEvent event;
        int wait;

        Plan(RareEvent event, int wait) {
            this.event = event;
            this.wait = wait;
        }
    }

    private final BloodMoonPlugin plugin;
    private final Random random = new Random();
    private final Map<UUID, Plan> plans = new HashMap<>();
    private final Map<UUID, SpecialEvent> running = new HashMap<>();

    public SpecialEvents(BloodMoonPlugin plugin) { this.plugin = plugin; }

    /** Rolls for a new Blood Moon. */
    public void onNight(World world) {
        plans.remove(world.getUID());
        List<RareEvent> allowed = new ArrayList<>();
        for (RareEvent event : RareEvent.values()) {
            if (plugin.getConfigManager().isEventEnabled(event)) {
                allowed.add(event);
            }
        }
        if (!allowed.isEmpty() && random.nextDouble() < plugin.getConfigManager().getEventChance()) {
            plans.put(world.getUID(), new Plan(allowed.get(random.nextInt(allowed.size())),
                EARLIEST + random.nextInt(LATEST - EARLIEST)));
        }
    }

    public void tick() {
        for (Map.Entry<UUID, Plan> entry : List.copyOf(plans.entrySet())) {
            Plan plan = entry.getValue();
            if (--plan.wait > 0) {
                continue;
            }
            plan.wait = RETRY;
            World world = plugin.getServer().getWorld(entry.getKey());
            if (world == null) {
                plans.remove(entry.getKey());
                continue;
            }
            List<Player> players = new ArrayList<>(world.getPlayers());
            Collections.shuffle(players, random);
            for (Player player : players) {
                if (tryStart(plan.event, player)) {
                    plans.remove(entry.getKey());
                    break;
                }
            }
        }
        running.values().removeIf(event -> {
            try {
                event.tick();
            } catch (RuntimeException problem) {
                plugin.getLogger().log(Level.WARNING, "Ended a rare event after an error", problem);
                event.end();
            }
            return event.isEnded();
        });
    }

    /** Starts an event close to a player. Coven and field need open ground, so this may take several tries. */
    public boolean tryStart(RareEvent kind, Player player) {
        World world = player.getWorld();
        if (running.containsKey(world.getUID()) || !Encounter.canFight(player) || !plugin.getNPCManager().isBlockfolkReady()) {
            return false;
        }
        SpecialEvent event = switch (kind) {
            case COVEN -> {
                Location site = SiteFinder.tryNear(player.getLocation(), BloodCoven.RADIUS, random);
                yield site == null ? null : new BloodCoven(plugin, site);
            }
            case FIELD -> {
                Location site = SiteFinder.tryNear(player.getLocation(), SilentField.RADIUS, random);
                yield site == null ? null : new SilentField(plugin, site);
            }
            case HUNT -> armor(player) >= WildHunt.ARMOR_NEEDED && !WildHunt.isUnderRoof(player) ? new WildHunt(plugin, player) : null;
        };
        if (event == null) {
            return false;
        }
        running.put(world.getUID(), event);
        return true;
    }

    private static double armor(Player player) {
        var armor = player.getAttribute(Attribute.ARMOR);
        return armor == null ? 0.0D : armor.getValue();
    }

    /** Where the running event of a world is, or null. */
    public Location where(World world) {
        SpecialEvent event = running.get(world.getUID());
        return event == null ? null : event.centre();
    }

    public void stop(World world) {
        plans.remove(world.getUID());
        SpecialEvent event = running.remove(world.getUID());
        if (event != null) {
            event.end();
        }
    }

    public void stopAll() {
        plans.clear();
        List<SpecialEvent> ending = List.copyOf(running.values());
        running.clear();
        ending.forEach(SpecialEvent::end);
    }
}

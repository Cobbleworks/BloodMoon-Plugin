package com.cobbleworks.bloodmoon.commands;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.event.RareEvent;
import com.cobbleworks.bloodmoon.loot.Signature;
import com.cobbleworks.bloodmoon.utils.MessageUtils;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Executor for /bloodmoon administration.
 */
public final class BloodMoonCommand implements CommandExecutor {

    private static final String KINDS = "vampire|clown|zombie|witch|scarecrow|ghost|werewolf";
    private static final int SITE_ATTEMPTS = 60;

    private final BloodMoonPlugin plugin;

    public BloodMoonCommand(BloodMoonPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && "healthbar".equalsIgnoreCase(args[0])) {
            handleHealthBar(sender, args);
            return true;
        }

        if (args.length > 0 && "ledger".equalsIgnoreCase(args[0])) {
            handleLedger(sender);
            return true;
        }

        if (!sender.hasPermission("bloodmoon.admin")) {
            MessageUtils.send(sender, "§cYou do not have permission to use BloodMoon.");
            return true;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "start" -> handleStart(sender, args);
            case "stop" -> handleStop(sender, args);
            case "status" -> handleStatus(sender);
            case "spawn" -> handleSpawn(sender, args);
            case "event" -> handleEvent(sender, args);
            case "give" -> handleGive(sender, args);
            case "clear" -> handleClear(sender, args);
            case "reload" -> handleReload(sender);
            case "enable" -> handleEnable(sender, args);
            case "disable" -> handleDisable(sender, args);
            case "chance" -> handleChance(sender, args);
            case "difficulty" -> handleDifficulty(sender, args);
            default -> sendUsage(sender);
        }
        return true;
    }

    private void handleStart(CommandSender sender, String[] args) {
        World world = resolveWorld(sender, args.length >= 2 ? args[1] : null);
        if (world == null) {
            MessageUtils.send(sender, "§cWorld not found.");
            return;
        }
        world.setTime(13000L);
        boolean started = plugin.getBloodMoonManager().startBloodMoon(world, true);
        if (started) {
            MessageUtils.send(sender, "§aStarted a Blood Moon in §e" + world.getName() + "§a.");
        } else {
            MessageUtils.send(sender, "§eA Blood Moon is already active or could not start in that world.");
        }
    }

    private void handleStop(CommandSender sender, String[] args) {
        if (args.length >= 2) {
            World world = Bukkit.getWorld(args[1]);
            if (world == null) {
                MessageUtils.send(sender, "§cWorld not found.");
                return;
            }
            boolean ended = plugin.getBloodMoonManager().endBloodMoon(world, true);
            if (ended) {
                MessageUtils.send(sender, "§aStopped Blood Moon in §e" + world.getName() + "§a.");
            } else {
                MessageUtils.send(sender, "§eNo active Blood Moon in §e" + world.getName() + "§e.");
            }
        } else {
            int active = plugin.getBloodMoonManager().getActiveWorlds().size();
            plugin.getBloodMoonManager().forceEnd();
            MessageUtils.send(sender, "§aStopped all Blood Moon events and cleaned NPCs. §7(" + active + " world(s) ended)");
        }
    }

    private void handleStatus(CommandSender sender) {
        List<World> activeWorlds = plugin.getBloodMoonManager().getActiveWorlds();
        MessageUtils.send(sender, "§4BloodMoon status:");
        MessageUtils.send(sender, "§7Active worlds: §f" + (activeWorlds.isEmpty() ? "none" : activeWorlds.stream().map(World::getName).toList()));
        MessageUtils.send(sender, "§7Chance: §f1-in-" + plugin.getBloodMoonManager().getCurrentChance()
            + (plugin.getBloodMoonManager().hasChanceOverride() ? " §e(temporary override)" : ""));
        MessageUtils.send(sender, "§7Difficulty: §f" + plugin.getBloodMoonManager().getDifficultyToken()
            + " §8(health x" + formatMultiplier(plugin.getBloodMoonManager().getNonVampireHealthMultiplier())
            + ", rewards x" + formatMultiplier(plugin.getBloodMoonManager().getRewardMultiplier())
            + ", exp x" + formatMultiplier(plugin.getBloodMoonManager().getExpMultiplier()) + ")");
        List<Encounter> enemies = plugin.getNPCManager().active();
        for (EnemyKind kind : EnemyKind.values()) {
            long count = enemies.stream().filter(enemy -> enemy.kind() == kind).count();
            if (count > 0) {
                MessageUtils.send(sender, "§7" + kind.title() + ": §f" + count);
            }
        }
        MessageUtils.send(sender, "§7Event entities: §f" + plugin.getEventEntities().count(null));
        for (World world : plugin.getBloodMoonManager().getActiveWorlds()) {
            MessageUtils.send(sender, "§7Tonight in §e" + world.getName() + "§7: §f" + plugin.getBloodMoonManager().describeNight(world));
        }
        for (World world : Bukkit.getWorlds()) {
            if (plugin.getBloodMoonManager().isConfiguredWorld(world) || plugin.getBloodMoonManager().isActive(world)) {
                MessageUtils.send(sender, "§8- §e" + world.getName() + "§7: "
                    + (plugin.getBloodMoonManager().isActive(world) ? "§cactive" : "§anot active")
                    + "§7, next roll " + plugin.getBloodMoonManager().describeNextWindow(world));
            }
        }
    }

    private void handleSpawn(CommandSender sender, String[] args) {
        EnemyKind kind = args.length < 2 ? null : EnemyKind.byKey(args[1]).orElse(null);
        if (kind == null) {
            MessageUtils.send(sender, "§cUsage: /bloodmoon spawn <" + KINDS + "> [player] [rare]");
            return;
        }
        boolean rare = args.length > 2 && "rare".equalsIgnoreCase(args[args.length - 1]);
        String name = args.length > (rare ? 3 : 2) ? args[2] : null;
        Player target;
        Location location = null;
        if (name != null) {
            target = Bukkit.getPlayerExact(name);
            if (target == null) {
                MessageUtils.send(sender, "§cPlayer not found.");
                return;
            }
        } else if (sender instanceof Player issuer) {
            target = issuer;
            location = lookedAt(issuer);
        } else {
            MessageUtils.send(sender, "§cConsole must specify a player: /bloodmoon spawn <type> <player>");
            return;
        }
        var spawned = location != null ? plugin.getNPCManager().spawn(kind, location, target, rare)
            : plugin.getNPCManager().spawnNear(kind, target);
        MessageUtils.send(sender, spawned.isPresent() ? "§aSpawned a " + kind.title() + " near §e" + target.getName() + "§a."
            : "§cCould not spawn. There is no dark, open ground nearby, or Blockfolk is not ready.");
    }

    private static Location lookedAt(Player player) {
        Block block = player.getTargetBlockExact(50);
        if (block != null) {
            return block.getLocation().add(0.5D, 1.0D, 0.5D);
        }
        Location ahead = player.getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(5.0D));
        ahead.setY(player.getWorld().getHighestBlockYAt(ahead) + 1.0D);
        return ahead;
    }

    private void handleEvent(CommandSender sender, String[] args) {
        RareEvent event = args.length < 2 ? null : RareEvent.byKey(args[1]).orElse(null);
        Player player = args.length >= 3 ? Bukkit.getPlayerExact(args[2]) : sender instanceof Player self ? self : null;
        if (event == null || player == null) {
            MessageUtils.send(sender, "§cUsage: /bloodmoon event <coven|field|hunt> [player]");
            return;
        }
        for (int attempt = 0; attempt < SITE_ATTEMPTS; attempt++) {
            if (plugin.getSpecialEvents().tryStart(event, player)) {
                Location at = plugin.getSpecialEvents().where(player.getWorld());
                MessageUtils.send(sender, "§aStarted the §e" + event.title() + "§a at §f" + at.getBlockX() + " " + at.getBlockY() + " "
                    + at.getBlockZ() + "§a.");
                return;
            }
        }
        MessageUtils.send(sender, event == RareEvent.HUNT
            ? "§cThe Wild Hunt needs a player in survival mode under open sky with at least 10 armour points, and no other event running."
            : "§cNo open natural ground was found nearby, the player is not in survival mode, or another event is running.");
    }

    private void handleGive(CommandSender sender, String[] args) {
        Signature signature = args.length < 2 ? null : Signature.byKey(args[1]).orElse(null);
        Player player = args.length >= 3 ? Bukkit.getPlayerExact(args[2]) : sender instanceof Player self ? self : null;
        if (signature == null || player == null) {
            MessageUtils.send(sender, "§cUsage: /bloodmoon give <item> [player]");
            return;
        }
        plugin.getSignatureLoot().give(player, signature);
        MessageUtils.send(sender, "§aGave §e" + signature.title() + "§a to §e" + player.getName() + "§a.");
    }

    private void handleLedger(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            MessageUtils.send(sender, "§cOnly players have a ledger.");
        } else if (!player.hasPermission("bloodmoon.ledger")) {
            MessageUtils.send(sender, "§cYou do not have permission to read the ledger.");
        } else {
            plugin.getLedger().open(player);
        }
    }

    private void handleClear(CommandSender sender, String[] args) {
        if (args.length >= 2) {
            World world = Bukkit.getWorld(args[1]);
            if (world == null) {
                MessageUtils.send(sender, "§cWorld not found.");
                return;
            }
            if (plugin.getBloodMoonManager().isActive(world)) {
                plugin.getBloodMoonManager().endBloodMoon(world, true);
            } else {
                plugin.getSpecialEvents().stop(world);
                plugin.getNPCManager().cleanupWorld(world);
            }
            MessageUtils.send(sender, "§aCleared all Blood Moon enemies in §e" + world.getName() + "§a.");
        } else {
            plugin.getBloodMoonManager().forceEnd();
            MessageUtils.send(sender, "§aCleared all Blood Moon enemies across all worlds.");
        }
    }

    private void handleReload(CommandSender sender) {
        plugin.getConfigManager().reload();
        MessageUtils.send(sender, "§aBloodMoon config reloaded.");
    }

    private void handleEnable(CommandSender sender, String[] args) {
        World world = requireLoadedWorld(sender, args, "enable");
        if (world == null) {
            return;
        }
        if (!plugin.getConfigManager().enableWorld(world.getName())) {
            MessageUtils.send(sender, "§eBlood Moons are already enabled in §6" + world.getName() + "§e.");
            return;
        }
        MessageUtils.send(sender, "§aEnabled natural Blood Moons in §e" + world.getName() + "§a. The change was saved.");
    }

    private void handleDisable(CommandSender sender, String[] args) {
        World world = requireLoadedWorld(sender, args, "disable");
        if (world == null) {
            return;
        }
        if (!plugin.getConfigManager().disableWorld(world.getName())) {
            MessageUtils.send(sender, "§eBlood Moons are already disabled in §6" + world.getName() + "§e.");
            return;
        }
        boolean ended = plugin.getBloodMoonManager().endBloodMoon(world, true);
        MessageUtils.send(sender, "§aDisabled natural Blood Moons in §e" + world.getName() + "§a. The change was saved."
            + (ended ? " §7(The active event was stopped.)" : ""));
    }

    private World requireLoadedWorld(CommandSender sender, String[] args, String subcommand) {
        if (args.length < 2) {
            MessageUtils.send(sender, "§cUsage: /bloodmoon " + subcommand + " <world>");
            return null;
        }
        World world = Bukkit.getWorld(args[1]);
        if (world == null) {
            MessageUtils.send(sender, "§cWorld not found or not loaded: §e" + args[1]);
        }
        return world;
    }

    private void handleChance(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtils.send(sender, "§cUsage: /bloodmoon chance <1-100>");
            return;
        }
        try {
            int chance = Integer.parseInt(args[1]);
            if (chance < 1 || chance > 100) {
                MessageUtils.send(sender, "§cChance must be between 1 and 100.");
                return;
            }
            plugin.getBloodMoonManager().setChanceOverride(chance);
            MessageUtils.send(sender, "§aTemporary Blood Moon chance set to §e1-in-" + chance + "§a.");
        } catch (NumberFormatException ex) {
            MessageUtils.send(sender, "§cChance must be a number from 1 to 100.");
        }
    }

    private void handleDifficulty(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtils.send(sender, "§7Current difficulty: §f" + plugin.getBloodMoonManager().getDifficultyToken());
            MessageUtils.send(sender, "§7Usage: /bloodmoon difficulty <easy|medium|hard|nightmare>");
            return;
        }
        String token = args[1].toLowerCase();
        boolean changed = plugin.getBloodMoonManager().setDifficulty(token);
        if (!changed) {
            MessageUtils.send(sender, "§cUnknown difficulty. Use: easy, medium, hard, nightmare.");
            return;
        }
        MessageUtils.send(sender, "§aBloodMoon difficulty set to §e" + plugin.getBloodMoonManager().getDifficultyToken() + "§a.");
        MessageUtils.send(sender, "§7Non-vampire health multiplier: §f" + formatMultiplier(plugin.getBloodMoonManager().getNonVampireHealthMultiplier()));
        MessageUtils.send(sender, "§7Reward multiplier: §f" + formatMultiplier(plugin.getBloodMoonManager().getRewardMultiplier()));
        MessageUtils.send(sender, "§7Exp multiplier: §f" + formatMultiplier(plugin.getBloodMoonManager().getExpMultiplier()));
    }

    private void handleHealthBar(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtils.send(sender, "§cOnly players can view special-mob overhead health bars.");
            return;
        }
        if (!sender.hasPermission("bloodmoon.healthbar")) {
            MessageUtils.send(sender, "§cYou do not have permission to use special-mob health bar features.");
            return;
        }
        MessageUtils.send(player, "§aSpecial-mob overhead health bars are active.");
        MessageUtils.send(player, "§7Each BloodMoon NPC now shows its segmented health above its head.");
    }

    private World resolveWorld(CommandSender sender, String name) {
        if (name != null) {
            return Bukkit.getWorld(name);
        }
        if (sender instanceof Player player) {
            return player.getWorld();
        }
        List<String> configured = plugin.getConfigManager().getEnabledWorlds();
        if (!configured.isEmpty() && Bukkit.getWorld(configured.get(0)) != null) {
            return Bukkit.getWorld(configured.get(0));
        }
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
    }

    private void sendUsage(CommandSender sender) {
        MessageUtils.send(sender, "§4BloodMoon commands:");
        if (sender instanceof Player player && player.hasPermission("bloodmoon.healthbar")) {
            MessageUtils.send(sender, "§7/bloodmoon healthbar §8(view overhead-bar info)");
        }
        MessageUtils.send(sender, "§7/bloodmoon ledger §8(your kills, finds, and hints)");
        MessageUtils.send(sender, "§7/bloodmoon start [world]");
        MessageUtils.send(sender, "§7/bloodmoon stop [world]");
        MessageUtils.send(sender, "§7/bloodmoon status");
        MessageUtils.send(sender, "§7/bloodmoon spawn <" + KINDS + "> [player] [rare]");
        MessageUtils.send(sender, "§7/bloodmoon event <coven|field|hunt> [player]");
        MessageUtils.send(sender, "§7/bloodmoon give <item> [player]");
        MessageUtils.send(sender, "§7/bloodmoon clear [world]");
        MessageUtils.send(sender, "§7/bloodmoon reload");
        MessageUtils.send(sender, "§7/bloodmoon enable <world>");
        MessageUtils.send(sender, "§7/bloodmoon disable <world>");
        MessageUtils.send(sender, "§7/bloodmoon chance <1-100>");
        MessageUtils.send(sender, "§7/bloodmoon difficulty <easy|medium|hard|nightmare>");
    }

    private String formatMultiplier(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }
}


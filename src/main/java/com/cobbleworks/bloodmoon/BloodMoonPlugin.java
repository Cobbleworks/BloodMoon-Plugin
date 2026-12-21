package com.cobbleworks.bloodmoon;

import com.cobbleworks.bloodmoon.commands.BloodMoonCommand;
import com.cobbleworks.bloodmoon.commands.BloodMoonTabCompleter;
import com.cobbleworks.bloodmoon.effects.BleedEffect;
import com.cobbleworks.bloodmoon.effects.InfectionEffect;
import com.cobbleworks.bloodmoon.effects.ItemLock;
import com.cobbleworks.bloodmoon.encounter.EventEntities;
import com.cobbleworks.bloodmoon.event.SpecialEvents;
import com.cobbleworks.bloodmoon.listeners.BloodMoonListener;
import com.cobbleworks.bloodmoon.listeners.NPCListener;
import com.cobbleworks.bloodmoon.listeners.PlayerListener;
import com.cobbleworks.bloodmoon.listeners.WorldProtectionListener;
import com.cobbleworks.bloodmoon.loot.Ledger;
import com.cobbleworks.bloodmoon.loot.SignatureLoot;
import com.cobbleworks.bloodmoon.loot.SignaturePowers;
import com.cobbleworks.bloodmoon.managers.BloodMoonManager;
import com.cobbleworks.bloodmoon.managers.NPCManager;
import com.cobbleworks.bloodmoon.npc.BlockfolkBridge;
import com.cobbleworks.bloodmoon.utils.ConfigManager;
import java.util.Objects;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Main plugin entry point for BloodMoon. */
public final class BloodMoonPlugin extends JavaPlugin {

    private final EventEntities eventEntities = new EventEntities();
    private final ItemLock itemLock = new ItemLock();
    private final Ledger ledger = new Ledger();
    private ConfigManager configManager;
    private BloodMoonManager bloodMoonManager;
    private NPCManager npcManager;
    private SpecialEvents specialEvents;
    private BleedEffect bleedEffect;
    private InfectionEffect infectionEffect;
    private SignatureLoot signatureLoot;
    private SignaturePowers signaturePowers;

    @Override
    public void onEnable() {
        if (!hasRequiredDependencies()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        configManager = new ConfigManager(this);
        configManager.load();

        bleedEffect = new BleedEffect(this);
        infectionEffect = new InfectionEffect(this);
        npcManager = new NPCManager(this);
        specialEvents = new SpecialEvents(this);
        signatureLoot = new SignatureLoot(this);
        signaturePowers = new SignaturePowers(this);
        bloodMoonManager = new BloodMoonManager(this);

        registerListeners();
        registerCommand();
        sweepLeftovers();

        bloodMoonManager.start();
        getServer().getScheduler().runTask(this, npcManager::initializeBlockfolk);
        getServer().getScheduler().runTaskTimer(this, this::tick, 1L, 1L);
        getLogger().info("BloodMoon Event enabled.");
    }

    private void tick() {
        specialEvents.tick();
        npcManager.tick();
        signaturePowers.tick();
    }

    /** Chunks around the spawn may have loaded before this plugin did. */
    private void sweepLeftovers() {
        int removed = 0;
        for (World world : getServer().getWorlds()) {
            removed += eventEntities.sweep(world.getEntities());
        }
        if (removed > 0) {
            getLogger().info("Removed " + removed + " leftovers of an interrupted Blood Moon.");
        }
    }

    @Override
    public void onDisable() {
        if (bloodMoonManager != null) {
            bloodMoonManager.forceEnd();
            bloodMoonManager.stop();
            signaturePowers.stop();
            bleedEffect.cancelAll();
            infectionEffect.cancelAll();
            itemLock.releaseAll();
            npcManager.shutdown();
        }
        getServer().getScheduler().cancelTasks(this);
        getLogger().info("BloodMoon Event disabled.");
    }

    public ConfigManager getConfigManager() { return configManager; }
    public BloodMoonManager getBloodMoonManager() { return bloodMoonManager; }
    public NPCManager getNPCManager() { return npcManager; }
    public SpecialEvents getSpecialEvents() { return specialEvents; }
    public EventEntities getEventEntities() { return eventEntities; }
    public ItemLock getItemLock() { return itemLock; }
    public BleedEffect getBleedEffect() { return bleedEffect; }
    public InfectionEffect getInfectionEffect() { return infectionEffect; }
    public SignatureLoot getSignatureLoot() { return signatureLoot; }
    public SignaturePowers getSignaturePowers() { return signaturePowers; }
    public Ledger getLedger() { return ledger; }

    private boolean hasRequiredDependencies() {
        var blockfolk = getServer().getPluginManager().getPlugin("Blockfolk");
        if (blockfolk == null || !blockfolk.isEnabled()
                || !BlockfolkBridge.supportsMovementFix(blockfolk.getPluginMeta().getVersion())) {
            getLogger().severe("Blockfolk 1.4.0 or newer is required for BloodMoon Event.");
            return false;
        }
        return true;
    }

    private void registerListeners() {
        PluginManager pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(new BloodMoonListener(this), this);
        pluginManager.registerEvents(new WorldProtectionListener(this), this);
        pluginManager.registerEvents(new PlayerListener(this), this);
        pluginManager.registerEvents(new NPCListener(this), this);
        pluginManager.registerEvents(signaturePowers, this);
    }

    private void registerCommand() {
        PluginCommand command = Objects.requireNonNull(getCommand("bloodmoon"), "bloodmoon command missing from plugin.yml");
        command.setExecutor(new BloodMoonCommand(this));
        command.setTabCompleter(new BloodMoonTabCompleter());
    }
}

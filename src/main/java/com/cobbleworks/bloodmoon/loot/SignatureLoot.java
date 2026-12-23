package com.cobbleworks.bloodmoon.loot;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import java.util.Random;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Pays out kills and events. Everyone who fought gets their own chance at the signature item. */
public final class SignatureLoot {

    static final double CHANCE = 0.10D;
    /** The kill that always pays out when none before it did. */
    static final int GUARANTEED_AFTER = 10;
    private static final double REACH = 64.0D;
    private static final int EXPERIENCE = 45;

    private final BloodMoonPlugin plugin;
    private final Random random = new Random();

    public SignatureLoot(BloodMoonPlugin plugin) { this.plugin = plugin; }

    /** Whether this kill gives the signature item. {@code dry} counts earlier kills in a row without one. */
    static boolean pays(double roll, int dry, boolean variant) {
        return variant || roll < CHANCE || dry + 1 >= GUARANTEED_AFTER;
    }

    /** A regular enemy died. */
    public void reward(Encounter enemy, Location spot) {
        // Rare events pay once at their own end, and nothing is owed when no player took part.
        if (enemy.isPartOfEvent() || enemy.fighters().isEmpty()) {
            return;
        }
        double rewards = plugin.getBloodMoonManager().getRewardMultiplier();
        for (ItemStack stack : CommonLoot.roll(enemy.kind(), rewards, random)) {
            spot.getWorld().dropItemNaturally(spot, stack);
        }
        experience(spot, EXPERIENCE + random.nextInt(20));
        Signature signature = Signature.of(enemy.kind());
        Ledger ledger = plugin.getLedger();
        for (UUID id : enemy.fighters()) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || player.getWorld() != spot.getWorld()
                    || player.getLocation().distanceSquared(spot) > REACH * REACH) {
                continue;
            }
            ledger.recordKill(player, enemy.kind());
            if (pays(random.nextDouble(), ledger.dryKills(player), enemy.isVariant())) {
                ledger.recordSignature(player, signature);
                hand(player, spot, signature.create(null));
            } else {
                ledger.countDryKill(player);
            }
        }
    }

    /** The end of a rare event, for one player. */
    public void eventReward(Player player, Location spot, Signature signature, double chance, int piles) {
        for (int i = 0; i < piles; i++) {
            CommonLoot.treasure(random).forEach(stack -> hand(player, spot, stack));
        }
        experience(player.getLocation(), EXPERIENCE * piles);
        if (random.nextDouble() < chance) {
            plugin.getLedger().recordSignature(player, signature);
            hand(player, spot, signature.create(signature == Signature.GRIMOIRE ? randomSpell() : null));
        }
    }

    private void experience(Location spot, int amount) {
        int scaled = (int) Math.max(1, amount * plugin.getBloodMoonManager().getExpMultiplier());
        spot.getWorld().spawn(spot.clone().add(0, 0.3, 0), ExperienceOrb.class, orb -> orb.setExperience(scaled));
    }

    /** Drops an item that only its owner can pick up and that neither fire nor lava destroys. */
    static void hand(Player owner, Location spot, ItemStack stack) {
        spot.getWorld().dropItemNaturally(spot, stack, item -> {
            item.setOwner(owner.getUniqueId());
            item.setInvulnerable(true);
            item.setGlowing(Signature.of(stack) != null);
        });
    }

    /** For the admin command. Goes into the inventory; whatever does not fit is dropped. */
    public void give(Player player, Signature signature) {
        ItemStack stack = signature.create(signature == Signature.GRIMOIRE ? randomSpell() : null);
        player.getInventory().addItem(stack).values().forEach(rest -> hand(player, player.getLocation(), rest));
    }

    private String randomSpell() {
        GrimoireSpell[] spells = GrimoireSpell.values();
        return spells[random.nextInt(spells.length)].key();
    }
}

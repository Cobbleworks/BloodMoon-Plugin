package com.cobbleworks.bloodmoon.loot;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

/** The everyday drops of each enemy. */
final class CommonLoot {

    private record Drop(Material type, double chance, int least, int most) { }

    private CommonLoot() { }

    static List<ItemStack> roll(EnemyKind kind, double rewards, Random random) {
        List<ItemStack> loot = new ArrayList<>();
        for (Drop drop : table(kind)) {
            if (random.nextDouble() < Math.min(1.0D, drop.chance * rewards)) {
                loot.add(new ItemStack(drop.type, drop.least + random.nextInt(drop.most - drop.least + 1)));
            }
        }
        if (random.nextDouble() < 0.10D * rewards) {
            loot.add(potion(kind));
        }
        if (random.nextDouble() < 0.08D * rewards) {
            loot.add(book(random));
        }
        return loot;
    }

    /** One pile of a rare event. */
    static List<ItemStack> treasure(Random random) {
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(Material.EXPERIENCE_BOTTLE, 4 + random.nextInt(5)));
        loot.add(new ItemStack(Material.GOLD_INGOT, 3 + random.nextInt(5)));
        if (random.nextDouble() < 0.6D) {
            loot.add(new ItemStack(Material.DIAMOND, 1 + random.nextInt(2)));
        }
        if (random.nextDouble() < 0.4D) {
            loot.add(new ItemStack(Material.GOLDEN_APPLE));
        }
        loot.add(book(random));
        return loot;
    }

    static ItemStack book(Random random) {
        List<Enchantment> known = List.of(Enchantment.SHARPNESS, Enchantment.PROTECTION, Enchantment.UNBREAKING, Enchantment.POWER,
            Enchantment.LOOTING, Enchantment.FORTUNE, Enchantment.EFFICIENCY, Enchantment.FEATHER_FALLING);
        Enchantment chosen = known.get(random.nextInt(known.size()));
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
        meta.addStoredEnchant(chosen, Math.max(1, chosen.getMaxLevel() - random.nextInt(2)), false);
        book.setItemMeta(meta);
        return book;
    }

    private static ItemStack potion(EnemyKind kind) {
        PotionType type = switch (kind) {
            case VAMPIRE -> PotionType.REGENERATION;
            case CLOWN -> PotionType.LEAPING;
            case ZOMBIE -> PotionType.HEALING;
            case WITCH -> PotionType.POISON;
            case SCARECROW -> PotionType.FIRE_RESISTANCE;
            case GHOST -> PotionType.NIGHT_VISION;
            case WEREWOLF -> PotionType.STRENGTH;
        };
        ItemStack potion = new ItemStack(kind == EnemyKind.WITCH ? Material.SPLASH_POTION : Material.POTION);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        meta.setBasePotionType(type);
        potion.setItemMeta(meta);
        return potion;
    }

    private static List<Drop> table(EnemyKind kind) {
        return switch (kind) {
            case VAMPIRE -> List.of(drop(Material.REDSTONE, 0.75, 2, 5), drop(Material.BONE, 0.55, 1, 4),
                drop(Material.SPIDER_EYE, 0.45, 1, 2), drop(Material.NETHER_WART, 0.2, 1, 2), drop(Material.PHANTOM_MEMBRANE, 0.1, 1, 1),
                drop(Material.EXPERIENCE_BOTTLE, 0.1, 1, 3), drop(Material.GOLDEN_APPLE, 0.08, 1, 1), drop(Material.ENDER_PEARL, 0.08, 1, 1),
                drop(Material.GHAST_TEAR, 0.06, 1, 1), drop(Material.DRAGON_BREATH, 0.05, 1, 1));
            case CLOWN -> List.of(drop(Material.FIREWORK_ROCKET, 0.7, 2, 5), drop(Material.SUGAR, 0.6, 1, 4),
                drop(Material.COOKIE, 0.4, 1, 3), drop(Material.SLIME_BALL, 0.42, 1, 3), drop(Material.STRING, 0.4, 1, 3),
                drop(Material.RABBIT_FOOT, 0.3, 1, 1), drop(Material.GOLDEN_APPLE, 0.12, 1, 1), drop(Material.TNT, 0.09, 1, 1),
                drop(Material.NAME_TAG, 0.08, 1, 1), drop(Material.CAKE, 0.08, 1, 1), drop(Material.MUSIC_DISC_CAT, 0.08, 1, 1),
                drop(Material.NETHER_STAR, 0.04, 1, 1));
            case ZOMBIE -> List.of(drop(Material.ROTTEN_FLESH, 0.8, 2, 5), drop(Material.BONE, 0.5, 1, 3),
                drop(Material.SLIME_BALL, 0.4, 2, 4), drop(Material.IRON_NUGGET, 0.3, 2, 6), drop(Material.EXPERIENCE_BOTTLE, 0.12, 1, 2),
                drop(Material.IRON_INGOT, 0.12, 1, 3), drop(Material.GOLDEN_APPLE, 0.08, 1, 1), drop(Material.ZOMBIE_HEAD, 0.05, 1, 1));
            case WITCH -> List.of(drop(Material.REDSTONE, 0.62, 2, 4), drop(Material.GLOWSTONE_DUST, 0.52, 1, 3),
                drop(Material.GUNPOWDER, 0.48, 1, 3), drop(Material.GLASS_BOTTLE, 0.44, 1, 2), drop(Material.NETHER_WART, 0.3, 1, 2),
                drop(Material.GHAST_TEAR, 0.12, 1, 1), drop(Material.BLAZE_POWDER, 0.1, 1, 2), drop(Material.ENDER_PEARL, 0.1, 1, 1),
                drop(Material.GOLDEN_CARROT, 0.08, 1, 1), drop(Material.DRAGON_BREATH, 0.08, 1, 1));
            case SCARECROW -> List.of(drop(Material.WHEAT, 0.7, 2, 5), drop(Material.WHEAT_SEEDS, 0.7, 2, 5),
                drop(Material.PUMPKIN_SEEDS, 0.45, 1, 3), drop(Material.MELON_SEEDS, 0.45, 1, 3), drop(Material.BONE_MEAL, 0.36, 2, 4),
                drop(Material.HAY_BLOCK, 0.22, 1, 1), drop(Material.SOUL_LANTERN, 0.15, 1, 1), drop(Material.PUMPKIN_PIE, 0.1, 1, 1),
                drop(Material.JACK_O_LANTERN, 0.08, 1, 1), drop(Material.GOLDEN_APPLE, 0.05, 1, 1));
            case GHOST -> List.of(drop(Material.PAPER, 0.6, 1, 2), drop(Material.STRING, 0.6, 1, 3), drop(Material.SOUL_SAND, 0.35, 1, 2),
                drop(Material.PHANTOM_MEMBRANE, 0.25, 1, 2), drop(Material.BLUE_ICE, 0.2, 1, 1), drop(Material.ENDER_PEARL, 0.15, 1, 1),
                drop(Material.SPECTRAL_ARROW, 0.12, 2, 4), drop(Material.EXPERIENCE_BOTTLE, 0.1, 1, 2), drop(Material.GHAST_TEAR, 0.08, 1, 1),
                drop(Material.NAUTILUS_SHELL, 0.07, 1, 1), drop(Material.MUSIC_DISC_13, 0.05, 1, 1));
            case WEREWOLF -> List.of(drop(Material.BONE, 0.7, 2, 4), drop(Material.MUTTON, 0.6, 1, 3), drop(Material.BEEF, 0.55, 1, 2),
                drop(Material.LEATHER, 0.5, 2, 3), drop(Material.SPECTRAL_ARROW, 0.3, 2, 5), drop(Material.LEAD, 0.18, 1, 2),
                drop(Material.WITHER_SKELETON_SKULL, 0.08, 1, 1), drop(Material.GOLDEN_APPLE, 0.06, 1, 1));
        };
    }

    private static Drop drop(Material type, double chance, int least, int most) { return new Drop(type, chance, least, most); }
}

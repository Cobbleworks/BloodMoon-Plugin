package com.cobbleworks.bloodmoon.loot;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** Items that only exist because of a Blood Moon. Each one does something no other item does. */
public enum Signature {
    CRIMSON_FANG("Crimson Fang", EnemyKind.VAMPIRE, Material.IRON_SWORD, null, 1, 0,
        "Slaying a monster gives back one heart."),
    BUNNY_BOMB("Bunny Bomb", EnemyKind.CLOWN, Material.ECHO_SHARD, "rabbit_foot", 3, 1,
        "Throw it at monsters. Blocks and players stay whole."),
    ROTTEN_HEART("Rotten Heart", EnemyKind.ZOMBIE, Material.ECHO_SHARD, "fermented_spider_eye", 1, 1,
        "Use it to ignore poison and wither for five minutes."),
    MIRROR_SHARD("Mirror Shard", EnemyKind.WITCH, Material.ECHO_SHARD, "amethyst_shard", 1, 45,
        "Leaves a copy of you behind. Monsters fall for it."),
    HARVEST_SCYTHE("Harvest Scythe", EnemyKind.SCARECROW, Material.IRON_HOE, null, 1, 0,
        "Reaps ripe crops around you and sows them again."),
    WARDEN_LIGHT("Warden Light", EnemyKind.GHOST, Material.ECHO_SHARD, "soul_lantern", 1, 0,
        "Hold it to see what hides nearby."),
    MOONFANG("Moonfang", EnemyKind.WEREWOLF, Material.IRON_AXE, null, 1, 0,
        "Monsters keep bleeding after every hit."),
    GRIMOIRE("Alpha's Grimoire", null, Material.ECHO_SHARD, "enchanted_book", 1, 60,
        "Holds one spell of the Blood Coven."),
    EFFIGY("Effigy", null, Material.ECHO_SHARD, "carved_pumpkin", 1, 1,
        "Set it up at night. No monster dares to appear near it."),
    HUNTERS_HORN("Hunter's Horn", null, Material.ECHO_SHARD, "goat_horn", 1, 90,
        "Calls two spirit wolves to your side.");

    /** Which item a stack is. */
    static final NamespacedKey KEY = new NamespacedKey("bloodmoon", "signature");
    /** Which spell a grimoire holds. */
    static final NamespacedKey SPELL = new NamespacedKey("bloodmoon", "grimoire_spell");

    private final String title;
    private final EnemyKind source;
    private final Material material;
    private final String model;
    private final int amount;
    private final int cooldown;
    private final String lore;

    Signature(String title, EnemyKind source, Material material, String model, int amount, int cooldown, String lore) {
        this.title = title;
        this.source = source;
        this.material = material;
        this.model = model;
        this.amount = amount;
        this.cooldown = cooldown;
        this.lore = lore;
    }

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    public String title() { return title; }
    public String lore() { return lore; }
    /** The enemy that drops it, or null for the rare events. */
    public EnemyKind source() { return source; }
    int cooldownTicks() { return cooldown * 20; }

    public static Signature of(EnemyKind kind) {
        for (Signature signature : values()) {
            if (signature.source == kind) {
                return signature;
            }
        }
        throw new IllegalArgumentException("No signature item for " + kind);
    }

    public static Optional<Signature> byKey(String key) {
        for (Signature signature : values()) {
            if (signature.key().equalsIgnoreCase(key)) {
                return Optional.of(signature);
            }
        }
        return Optional.empty();
    }

    /** The signature item a stack is, or null. */
    public static Signature of(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasItemMeta()) {
            return null;
        }
        String key = stack.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        return key == null ? null : byKey(key).orElse(null);
    }

    /** Makes a new one; {@code spell} is only used by the grimoire. */
    public ItemStack create(String spell) {
        ItemStack stack = new ItemStack(material, amount);
        ItemMeta meta = stack.getItemMeta();
        meta.itemName(Component.text(title, NamedTextColor.DARK_RED));
        meta.lore(List.of(plain(lore, NamedTextColor.GRAY),
            plain(this == GRIMOIRE && spell != null ? GrimoireSpell.byKey(spell).title() : "Blood Moon", NamedTextColor.DARK_PURPLE)));
        meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, key());
        if (this == GRIMOIRE && spell != null) {
            meta.getPersistentDataContainer().set(SPELL, PersistentDataType.STRING, spell);
        }
        if (model != null) {
            meta.setItemModel(NamespacedKey.minecraft(model));
            meta.setMaxStackSize(this == BUNNY_BOMB ? 16 : 1);
            meta.setEnchantmentGlintOverride(true);
        }
        if (cooldown > 0) {
            var use = meta.getUseCooldown();
            use.setCooldownSeconds(cooldown);
            use.setCooldownGroup(new NamespacedKey("bloodmoon", key()));
            meta.setUseCooldown(use);
        }
        stack.setItemMeta(meta);
        enchantments().forEach(stack::addUnsafeEnchantment);
        return stack;
    }

    private Map<Enchantment, Integer> enchantments() {
        return switch (this) {
            case CRIMSON_FANG -> Map.of(Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3);
            case HARVEST_SCYTHE -> Map.of(Enchantment.UNBREAKING, 3, Enchantment.FORTUNE, 1);
            case MOONFANG -> Map.of(Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 3);
            default -> Map.of();
        };
    }

    private static Component plain(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}

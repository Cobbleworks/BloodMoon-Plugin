package com.cobbleworks.bloodmoon.effects;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Visual props owned by one encounter. Props never replace real blocks or items, can't be picked up,
 * are never saved to the world, and disappear with {@link #clear()}.
 */
public final class EventProps {

    /** Marks an item entity that nobody, including hoppers, may collect. */
    public static final String PROP_METADATA = "bloodmoon-prop";

    private final Plugin plugin;
    private final List<Entity> props = new ArrayList<>();

    public EventProps(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Drops a purely decorative item. The stack is copied, so the source item is untouched. */
    public Item item(Location location, ItemStack stack) {
        return location.getWorld().dropItem(location, stack.clone(), item -> {
            // The maximum delay also stops the prop from merging with a player's dropped stack.
            item.setPickupDelay(Integer.MAX_VALUE);
            item.setCanMobPickup(false);
            track(item);
        });
    }

    /** Shows a scaled copy of an item, centred on the location. */
    public ItemDisplay itemDisplay(Location location, ItemStack stack, float scale) {
        return location.getWorld().spawn(location, ItemDisplay.class, display -> {
            display.setItemStack(stack.clone());
            display.setTeleportDuration(2);
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(scale), new Quaternionf()));
            track(display);
        });
    }

    /** Shows a scaled block, centred on the location. */
    public BlockDisplay blockDisplay(Location location, BlockData data, float scale) {
        return location.getWorld().spawn(location, BlockDisplay.class, display -> {
            display.setBlock(data);
            display.setTeleportDuration(1);
            display.setTransformation(new Transformation(new Vector3f(-scale / 2.0F), new Quaternionf(),
                new Vector3f(scale), new Quaternionf()));
            track(display);
        });
    }

    private void track(Entity entity) {
        entity.setPersistent(false);
        entity.setMetadata(PROP_METADATA, new FixedMetadataValue(plugin, true));
        props.removeIf(prop -> !prop.isValid());
        props.add(entity);
    }

    /** Removes every prop that is still in the world. */
    public void clear() {
        props.forEach(Entity::remove);
        props.clear();
    }

    /** Keeps a summoned creature out of world saves and stops it from collecting player drops. */
    public static <T extends Entity> T temporary(T entity) {
        entity.setPersistent(false);
        if (entity instanceof LivingEntity living) {
            living.setCanPickupItems(false);
        }
        return entity;
    }
}

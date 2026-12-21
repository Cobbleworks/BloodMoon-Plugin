package com.cobbleworks.bloodmoon.look;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ChargedProjectiles;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Body language made from vanilla animations. The arms move because the enemy "uses" an invisible
 * item; the angles here repeat what the client draws, so add-ons on the arms stay on the arms.
 */
public enum Stance {
    IDLE(Arms.NONE, Body.STAND, Use.NONE),
    /** Both arms straight ahead. */
    BOW(new Arms(-1.57F, -0.1F, true, -1.57F, 0.5F, true), Body.STAND, Use.BOW),
    AIM(new Arms(-1.47F, -0.3F, true, -1.5F, 0.6F, true), Body.STAND, Use.CROSSBOW_AIM),
    /** Both hands gathered in front of the chest. */
    CHARGE(new Arms(-0.97F, -0.8F, false, -1.3F, 0.6F, false), Body.STAND, Use.CROSSBOW_DRAW),
    /** One arm straight up. */
    THROW(new Arms(-3.05F, 0.0F, false, 0.0F, 0.0F, false), Body.STAND, Use.TRIDENT),
    HORN(new Arms(-1.48F, -0.52F, true, 0.0F, 0.0F, false), Body.STAND, Use.HORN),
    HORN_LEFT(new Arms(0.0F, 0.0F, false, -1.48F, 0.52F, true), Body.STAND, Use.HORN_LEFT),
    BLOCK(new Arms(-0.94F, -0.52F, false, 0.0F, 0.0F, false), Body.STAND, Use.BLOCK),
    /** Hand above the eyes, looking up. */
    SPY(new Arms(-1.92F, -0.26F, true, 0.0F, 0.0F, false), Body.STAND, Use.SPYGLASS),
    CROUCH(new Arms(0.4F, 0.0F, false, 0.4F, 0.0F, false), Body.CROUCH, Use.NONE),
    CROUCH_THROW(new Arms(-2.65F, 0.0F, false, 0.4F, 0.0F, false), Body.CROUCH, Use.TRIDENT),
    SLASH(new Arms(-0.5F, 0.7F, false, 0.0F, 0.0F, false), Body.STAND, Use.SWING),
    SLASH_LEFT(new Arms(0.0F, 0.0F, false, -0.5F, -0.7F, false), Body.STAND, Use.SWING_LEFT),
    /** Flat on the stomach: crawling, or flying ahead. */
    PRONE(Arms.NONE, Body.PRONE, Use.NONE),
    /** Flat on the back. */
    LIE(Arms.NONE, Body.BACK, Use.NONE);

    public enum Body { STAND, CROUCH, PRONE, BACK }

    /** Minecraft model angles in radians; {@code aims} arms also follow the head. */
    public record Arms(float rightX, float rightY, boolean rightAims, float leftX, float leftY, boolean leftAims) {
        static final Arms NONE = new Arms(0.0F, 0.0F, false, 0.0F, 0.0F, false);
    }

    private enum Use { NONE, BOW, CROSSBOW_AIM, CROSSBOW_DRAW, TRIDENT, HORN, HORN_LEFT, BLOCK, SPYGLASS, SWING, SWING_LEFT }

    private static final int HOLD_SECONDS = 100_000;

    private final Arms arms;
    private final Body body;
    private final Use use;

    Stance(Arms arms, Body body, Use use) {
        this.arms = arms;
        this.body = body;
        this.use = use;
    }

    public Arms arms() { return arms; }
    public Body body() { return body; }
    /** Whether the client keeps this arm still while the enemy walks. */
    boolean rightSteady() { return arms.rightAims() || this == CHARGE; }
    boolean leftSteady() { return arms.leftAims() || this == CHARGE; }

    /** Puts a living mannequin into this stance. */
    public void apply(LivingEntity entity) {
        entity.clearActiveItem();
        Pose pose = switch (body) {
            case STAND -> Pose.STANDING;
            case CROUCH -> Pose.SNEAKING;
            case PRONE -> Pose.SWIMMING;
            case BACK -> Pose.SLEEPING;
        };
        if (entity.getPose() != pose || pose == Pose.STANDING) {
            entity.setPose(pose, pose != Pose.STANDING);
        }
        var equipment = entity.getEquipment();
        if (equipment == null) {
            return;
        }
        equipment.setItemInMainHand(null, true);
        equipment.setItemInOffHand(null, true);
        switch (use) {
            case NONE -> { }
            case SWING -> entity.swingMainHand();
            case SWING_LEFT -> entity.swingOffHand();
            case CROSSBOW_AIM -> equipment.setItemInMainHand(loadedCrossbow(), true);
            case HORN_LEFT -> {
                equipment.setItemInOffHand(prop(ItemUseAnimation.TOOT_HORN), true);
                entity.startUsingItem(EquipmentSlot.OFF_HAND);
            }
            default -> {
                equipment.setItemInMainHand(use == Use.CROSSBOW_DRAW ? invisible(Material.CROSSBOW) : prop(switch (use) {
                    case BOW -> ItemUseAnimation.BOW;
                    case TRIDENT -> ItemUseAnimation.TRIDENT;
                    case BLOCK -> ItemUseAnimation.BLOCK;
                    case SPYGLASS -> ItemUseAnimation.SPYGLASS;
                    default -> ItemUseAnimation.TOOT_HORN;
                }), true);
                entity.startUsingItem(EquipmentSlot.HAND);
            }
        }
    }

    private static ItemStack prop(ItemUseAnimation animation) {
        ItemStack stack = invisible(Material.STICK);
        stack.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
            .consumeSeconds(HOLD_SECONDS).animation(animation).hasConsumeParticles(false).build());
        return stack;
    }

    private static ItemStack loadedCrossbow() {
        ItemStack stack = invisible(Material.CROSSBOW);
        stack.setData(DataComponentTypes.CHARGED_PROJECTILES,
            ChargedProjectiles.chargedProjectiles(List.of(new ItemStack(Material.ARROW))));
        return stack;
    }

    private static ItemStack invisible(Material material) {
        ItemStack stack = new ItemStack(material);
        stack.setData(DataComponentTypes.ITEM_MODEL, NamespacedKey.minecraft("air"));
        return stack;
    }
}

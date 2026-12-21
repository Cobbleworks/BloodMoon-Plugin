package com.cobbleworks.bloodmoon.event;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Encounter;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.loot.Signature;
import com.cobbleworks.bloodmoon.mobs.Werewolf;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;

/** A howl marks one player. The pack is after nobody else, but everybody may stand in its way. */
final class WildHunt extends SpecialEvent {

    /** Full iron armour is worth 15 points; players below this are never picked. */
    static final double ARMOR_NEEDED = 10.0D;
    private static final int HUNT_TICKS = 2 * 60 * 20;
    private static final int HEAD_START = 7 * 20;
    private static final int SAFE_TICKS = 10 * 20;

    private final Player prey;
    private Werewolf alpha;
    private BlockDisplay mark;
    private int sheltered;
    private boolean won;

    WildHunt(BloodMoonPlugin plugin, Player prey) {
        super(plugin, prey.getLocation());
        this.prey = prey;
    }

    @Override
    protected void begin() {
        mark = prop(above(), Material.BONE_BLOCK.createBlockData(), 0.22F, 0.55F, 0.22F, true);
        mark.setTeleportDuration(2);
        mark.setGlowing(true);
        mark.setGlowColorOverride(Fx.WARNING);
        Fx.sound(prey.getLocation(), Sound.ENTITY_WOLF_AMBIENT, 2.0F, 0.35F);
        later(24, () -> Fx.sound(prey.getLocation().add(12, 0, 8), Sound.ENTITY_WOLF_AMBIENT, 2.0F, 0.5F));
        later(48, () -> Fx.sound(prey.getLocation().add(-10, 0, 10), Sound.ENTITY_WOLF_AMBIENT, 2.0F, 0.45F));
    }

    private Location above() {
        Location at = prey.getLocation().add(0, 2.3, 0);
        at.setYaw(0.0F);
        at.setPitch(0.0F);
        return at;
    }

    @Override
    protected void play() {
        if (won) {
            return;
        }
        if (!prey.isOnline() || !Encounter.canFight(prey) || prey.getWorld() != centre.getWorld()) {
            fold();
            return;
        }
        // The scene moves with the prey, so running away does not end it.
        centre.set(prey.getX(), prey.getY(), prey.getZ());
        mark.teleport(above());
        if (age == HEAD_START) {
            release();
        }
        if (age < HEAD_START) {
            return;
        }
        if (alpha == null || alpha.isClosed()) {
            fold();
            return;
        }
        sheltered = isUnderRoof(prey) ? sheltered + 1 : 0;
        if (sheltered > SAFE_TICKS || age > HEAD_START + HUNT_TICKS) {
            Fx.sound(prey.getLocation(), Sound.ENTITY_WOLF_WHINE, 1.6F, 0.5F);
            if (age > HEAD_START + HUNT_TICKS) {
                plugin.getLedger().recordEvent(prey, RareEvent.HUNT);
            }
            fold();
        }
    }

    private void release() {
        for (int attempt = 0; attempt < 24 && alpha == null; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = 18 + random.nextDouble() * 10;
            Location spot = Ground.stand(prey.getLocation().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance), 8);
            if (spot != null) {
                alpha = add(new Werewolf(plugin, spot, prey, true).hunting(prey));
                alpha.onDeathCall(this::reward);
                later(4, () -> alpha.summon(3));
            }
        }
    }

    /** Trees are no shelter. */
    static boolean isUnderRoof(Player player) {
        Location at = player.getLocation();
        return at.getWorld().getHighestBlockYAt(at, HeightMap.MOTION_BLOCKING_NO_LEAVES) > at.getBlockY() + 1;
    }

    private void reward() {
        won = true;
        Location spot = alpha.at();
        plugin.getEventEntities().remove(mark);
        for (Player player : winners(spot)) {
            plugin.getLedger().recordEvent(player, RareEvent.HUNT);
            plugin.getSignatureLoot().eventReward(player, spot, Signature.HUNTERS_HORN, 0.4D, 2);
        }
        later(60, this::fold);
    }

    @Override
    protected double watchRadius() { return 96.0D; }
}

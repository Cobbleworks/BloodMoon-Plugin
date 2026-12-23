package com.cobbleworks.bloodmoon.event;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.loot.Signature;
import com.cobbleworks.bloodmoon.mobs.Acolyte;
import com.cobbleworks.bloodmoon.mobs.AlphaWitch;
import com.cobbleworks.bloodmoon.mobs.GuardedSpell;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;

/**
 * Three acolytes feed an Alpha Witch behind a shield. Each one who falls takes a spell away from her;
 * whoever is still praying when the ritual completes makes her stronger.
 */
final class BloodCoven extends SpecialEvent {

    static final int RADIUS = 9;
    private static final int RITUAL_TICKS = 3 * 60 * 20;
    private static final double CIRCLE = 6.5D;
    private static final int RELIQUARY_TICKS = 12 * 20;

    private enum Act { RITUAL, FIGHT, REWARD }

    private final List<Acolyte> acolytes = new ArrayList<>();
    private final Location altar;
    private AlphaWitch alpha;
    private BlockDisplay beam;
    private Act act = Act.RITUAL;
    private int ritual;
    private int rewardTicks;

    BloodCoven(BloodMoonPlugin plugin, Location centre) {
        super(plugin, centre);
        altar = this.centre.clone().add(0.0D, 2.2D, 0.0D);
    }

    @Override
    protected void begin() {
        prop(centre, Material.POLISHED_BLACKSTONE, 3.4F, 0.35F, 3.4F);
        prop(centre.clone().add(0, 0.35, 0), Material.CRYING_OBSIDIAN, 2.0F, 0.9F, 2.0F);
        prop(centre.clone().add(0, 1.25, 0), Material.POLISHED_BLACKSTONE, 2.4F, 0.3F, 2.4F);
        beam = prop(centre.clone().add(0, 1.6, 0), Material.RED_STAINED_GLASS.createBlockData(), 0.5F, 46.0F, 0.5F, true);
        beam.setViewRange(4.0F);
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI * 2 / 12;
            Location foot = Ground.stand(centre.clone().add(Math.cos(angle) * CIRCLE, 0, Math.sin(angle) * CIRCLE), 3);
            if (foot != null) {
                prop(foot, Bukkit.createBlockData("minecraft:red_candle[candles=" + (1 + i % 4) + ",lit=true]"), 1, 1, 1, true);
            }
        }
        alpha = add(new AlphaWitch(plugin, altar));
        GuardedSpell[] spells = GuardedSpell.values();
        for (int i = 0; i < spells.length; i++) {
            double angle = i * Math.PI * 2 / spells.length;
            Location spot = Ground.stand(centre.clone().add(Math.cos(angle) * 4.6D, 0, Math.sin(angle) * 4.6D), 3);
            Acolyte acolyte = add(new Acolyte(plugin, spot == null ? centre : spot, altar, spells[i]));
            acolyte.onDeathCall(() -> {
                Fx.sound(centre, Sound.ENTITY_WITCH_HURT, 2.0F, 0.4F);
                acolytes.stream().filter(other -> !other.isOver()).forEach(Acolyte::rouse);
            });
            acolytes.add(acolyte);
        }
        Fx.sound(centre, Sound.ENTITY_WITHER_SPAWN, 3.0F, 0.5F);
    }

    @Override
    protected void play() {
        switch (act) {
            case RITUAL -> pray();
            case FIGHT -> {
                // Her death opens the reliquary first, so being over here means she was removed.
                if (alpha.isOver()) {
                    fold();
                }
            }
            case REWARD -> {
                if (++rewardTicks > RELIQUARY_TICKS) {
                    fold();
                }
            }
        }
    }

    private void pray() {
        if (age % 10 == 0) {
            Fx.ring(centre.clone().add(0, 0.1, 0), CIRCLE, Fx.BLOOD, 1.5F, 1.0D);
            for (int i = 0; i < acolytes.size(); i++) {
                Location from = acolytes.get(i).at().add(0, 0.15, 0);
                Location to = acolytes.get((i + 1) % acolytes.size()).at().add(0, 0.15, 0);
                Fx.line(from, to, Fx.DARK_BLOOD, 1.2F, 0.5D);
            }
        }
        if (age % 70 == 0) {
            // The choir: three low voices, heard well before the circle is seen.
            Fx.sound(centre, Sound.ENTITY_ILLUSIONER_AMBIENT, 3.0F, 0.5F);
            Fx.sound(centre, Sound.ENTITY_EVOKER_AMBIENT, 3.0F, 0.6F);
            Fx.sound(centre, Sound.BLOCK_BEACON_AMBIENT, 3.0F, 0.5F);
        }
        // The clock starts when somebody arrives, so a far away ritual never completes unseen.
        if (ritual > 0 || !playersWithin(32.0D).isEmpty()) {
            ritual++;
        }
        if (ritual % 200 == 199) {
            float share = (float) ritual / RITUAL_TICKS;
            shape(beam, new org.joml.Vector3f(0.5F + share * 1.3F, 46.0F, 0.5F + share * 1.3F), 180);
            Fx.sound(centre, Sound.ENTITY_WARDEN_HEARTBEAT, 2.0F, 0.6F + share);
        }
        List<Acolyte> praying = acolytes.stream().filter(acolyte -> !acolyte.isOver()).toList();
        boolean completed = ritual >= RITUAL_TICKS;
        if (!praying.isEmpty() && !completed) {
            return;
        }
        List<GuardedSpell> kept = praying.stream().map(Acolyte::guarded).toList();
        for (Acolyte acolyte : praying) {
            Fx.line(acolyte.at().add(0, 1, 0), alpha.at().add(0, 1, 0), Fx.BLOOD, 2.0F, 0.3D);
            acolyte.close();
        }
        Location ground = Ground.stand(centre.clone().add(2.6D, 0, 0), 3);
        alpha.unleash(kept, completed && !kept.isEmpty(), ground == null ? centre : ground);
        alpha.onDeathCall(this::openReliquary);
        shape(beam, new org.joml.Vector3f(0.0F, 46.0F, 0.0F), 20);
        act = Act.FIGHT;
    }

    private void openReliquary() {
        act = Act.REWARD;
        Location foot = centre.clone().add(0, 1.55, 0);
        prop(foot, Material.DARK_OAK_PLANKS, 1.3F, 0.6F, 0.8F);
        BlockDisplay lid = prop(foot.clone().add(0, 0.6, 0), Material.GOLD_BLOCK, 1.34F, 0.16F, 0.84F);
        Fx.sound(foot, Sound.BLOCK_ENDER_CHEST_OPEN, 1.5F, 0.6F);
        List<Player> winners = winners(centre);
        winners.forEach(player -> plugin.getLedger().recordEvent(player, RareEvent.COVEN));
        later(34, () -> {
            lid.teleport(lid.getLocation().add(0, 0.5, -0.4));
            Fx.burst(foot.clone().add(0, 0.8, 0), Particle.TOTEM_OF_UNDYING, 60, 0.3D, 0.3D);
            Fx.sound(foot, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.8F);
            for (Player player : winners) {
                plugin.getSignatureLoot().eventReward(player, foot.clone().add(0, 1, 0), Signature.GRIMOIRE,
                    alpha.ascended() ? 0.6D : 0.35D, alpha.ascended() ? 3 : 2);
            }
        });
    }
}

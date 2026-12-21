package com.cobbleworks.bloodmoon.event;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** The mood of one Blood Moon. It hints at an enemy that is certain to appear that night. */
public enum Omen {
    CRIMSON_FOG("Crimson Fog", EnemyKind.WITCH),
    SWARM("Black Wings", EnemyKind.VAMPIRE),
    HOWLING_WIND("Howling Wind", EnemyKind.WEREWOLF),
    RESTLESS_GRAVES("Restless Graves", EnemyKind.ZOMBIE),
    SILENT_NIGHT("Silent Night", EnemyKind.SCARECROW);

    private final String title;
    private final EnemyKind herald;

    Omen(String title, EnemyKind herald) {
        this.title = title;
        this.herald = herald;
    }

    public String title() { return title; }
    /** The enemy this omen announces. */
    public EnemyKind herald() { return herald; }

    /** Whether the usual moans and thunder are heard; a silent night has none. */
    public boolean isLoud() { return this != SILENT_NIGHT; }

    /** Runs every two seconds for each player. */
    public void show(Player player, Random random) {
        Location at = player.getLocation();
        switch (this) {
            case CRIMSON_FOG -> {
                for (int i = 0; i < 26; i++) {
                    Location spot = around(at, random, 14).add(0, random.nextDouble() * 1.6D, 0);
                    Fx.dust(spot, Fx.DARK_BLOOD, 3.2F, 3, 1.2D);
                }
            }
            case SWARM -> {
                Location sky = at.clone().add(0, 11, 0);
                for (int i = 0; i < 8; i++) {
                    Fx.burst(around(sky, random, 12), Particle.SMOKE, 2, 0.3D, 0.05D);
                }
                if (random.nextInt(4) == 0) {
                    Fx.sound(sky, Sound.ENTITY_BAT_TAKEOFF, 0.6F, 0.7F + random.nextFloat() * 0.4F);
                }
            }
            case HOWLING_WIND -> {
                for (int i = 0; i < 9; i++) {
                    Location spot = around(at, random, 14).add(0, 1 + random.nextDouble() * 4, 0);
                    spot.getWorld().spawnParticle(Particle.CLOUD, spot, 0, 1.0D, 0.05D, 0.35D, 0.7D);
                }
                if (random.nextInt(7) == 0) {
                    Fx.sound(around(at, random, 30), Sound.ENTITY_WOLF_AMBIENT, 2.0F, 0.4F + random.nextFloat() * 0.2F);
                }
            }
            case RESTLESS_GRAVES -> {
                Location spot = Ground.stand(around(at, random, 9), 4);
                if (spot != null) {
                    Fx.crumbs(spot.clone().add(0, 0.1, 0), spot.getBlock().getRelative(0, -1, 0).getType(), 18, 0.4D);
                    Fx.burst(spot.clone().add(0, 0.4, 0), Particle.SOUL, 2, 0.2D, 0.02D);
                    if (random.nextInt(3) == 0) {
                        Fx.sound(spot, Sound.BLOCK_ROOTED_DIRT_BREAK, 0.8F, 0.5F);
                    }
                }
            }
            case SILENT_NIGHT -> {
                for (int i = 0; i < 6; i++) {
                    Fx.burst(around(at, random, 16).add(0, 1 + random.nextDouble() * 3, 0), Particle.WHITE_ASH, 6, 1.5D, 0.0D);
                }
            }
        }
    }

    private static Location around(Location at, Random random, double radius) {
        return at.clone().add((random.nextDouble() * 2 - 1) * radius, 0, (random.nextDouble() * 2 - 1) * radius);
    }

    /** Four of the available enemies for one night, always including the one the omen announces. */
    public static List<EnemyKind> lineUp(List<EnemyKind> available, EnemyKind herald, int size, Random random) {
        List<EnemyKind> pool = new ArrayList<>(available);
        List<EnemyKind> chosen = new ArrayList<>();
        if (pool.remove(herald)) {
            chosen.add(herald);
        }
        while (chosen.size() < size && !pool.isEmpty()) {
            chosen.add(pool.remove(random.nextInt(pool.size())));
        }
        return List.copyOf(chosen);
    }
}

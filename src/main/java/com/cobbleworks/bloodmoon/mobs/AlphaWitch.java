package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Skin;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Piece;
import com.cobbleworks.bloodmoon.look.Stance;
import java.util.Collection;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Leader of the Blood Coven. Untouchable while the ritual runs, and as strong as it let her become. */
public final class AlphaWitch extends Witchcraft {

    private static final double HEALTH = 220.0D;
    private static final double ASCENDED_HEALTH = 1.4D;

    private boolean shielded = true;
    private boolean ascended;

    public AlphaWitch(BloodMoonPlugin plugin, Location home) {
        super(plugin, home, null, false);
        partOfEvent();
        lightningMark(3);
        potionVolley(4);
        voidCage();
        hexCircle();
        wisps(4);
    }

    @Override
    protected void enter() {
        if (emerge(home)) {
            self.rig().show(Looks.EYES, false);
            self.take(Stance.THROW);
            self.hold(home);
        }
    }

    @Override
    protected boolean script() {
        if (shielded) {
            self.hold(home.clone().add(0, Math.sin(age * 0.06D) * 0.25D, 0));
            if (age % 4 == 0) {
                double lift = age % 40 / 40.0D * 2.4D;
                Fx.ring(at().add(0, lift, 0), 1.5D, Fx.BLOOD, 1.2F, 1.0D);
            }
            return true;
        }
        return false;
    }

    /** Ends the ritual. She keeps the spells whose guards still live. */
    public void unleash(Collection<GuardedSpell> kept, boolean completed, Location ground) {
        if (!shielded || self == null) {
            return;
        }
        shielded = false;
        ascended = completed;
        kept.forEach(this::learn);
        self.release();
        self.place(ground);
        carry(Stance.IDLE);
        if (completed) {
            strengthen(ASCENDED_HEALTH);
            self.rig().show(Looks.EYES, true);
            Fx.sound(at(), Sound.ENTITY_WITHER_SPAWN, 1.0F, 1.2F);
        } else {
            Fx.sound(at(), Sound.BLOCK_GLASS_BREAK, 1.4F, 0.5F);
            Fx.crumbs(at().add(0, 1.2, 0), Material.RED_STAINED_GLASS, 90, 1.0D);
            stagger(50);
        }
        Fx.burst(at().add(0, 1, 0), Particle.REVERSE_PORTAL, 80, 0.6D, 0.3D);
    }

    public boolean ascended() { return ascended; }

    @Override
    protected double onIncoming(Player attacker, double damage) {
        if (!shielded) {
            return damage;
        }
        Fx.sound(at(), Sound.ITEM_SHIELD_BLOCK, 0.9F, 0.6F);
        Fx.ring(at().add(0, 1.2, 0), 1.6D, Fx.WARNING, 1.6F, 1.0D);
        return 0.0D;
    }

    @Override
    protected int phaseFor(double healthShare) { return healthShare <= 0.3D ? 3 : healthShare <= 0.65D ? 2 : 1; }

    @Override
    protected void onPhase(int entered) {
        Fx.sound(at(), Sound.ENTITY_WITCH_CELEBRATE, 1.2F, 0.4F);
        if (entered == 2) {
            self.rig().show(Looks.EYES, true);
            self.rig().shed(Looks.CAPE_HEM);
        } else {
            self.rig().shed(Looks.HALO_RING);
        }
        later(60, () -> self.rig().fade());
    }

    @Override
    protected double haste() { return (ascended ? 0.85D : 1.0D) * (phase == 3 ? 0.65D : phase == 2 ? 0.8D : 1.0D); }

    @Override
    protected List<Piece> look() { return Looks.alphaWitch(); }

    @Override
    protected Skin skin() { return plugin.getConfigManager().getAlphaWitchSkin(); }

    @Override
    protected float size() { return 1.1F; }

    @Override
    protected double startHealth() { return HEALTH * plugin.getBloodMoonManager().getNonVampireHealthMultiplier(); }

    @Override
    protected double range() { return 34.0D; }
}

package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.look.Looks;
import com.cobbleworks.bloodmoon.look.Piece;
import com.cobbleworks.bloodmoon.look.Stance;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Kneels at the ritual and guards one spell of the Alpha Witch. */
public final class Acolyte extends Witchcraft {

    private static final double HEALTH = 40.0D;
    private static final double LEASH = 14.0D;

    private final GuardedSpell guarded;
    private final Location altar;
    private boolean kneeling = true;

    public Acolyte(BloodMoonPlugin plugin, Location home, Location altar, GuardedSpell guarded) {
        super(plugin, home, null, false);
        this.guarded = guarded;
        this.altar = altar.clone();
        partOfEvent();
        potionVolley(2);
        lightningMark(1);
    }

    public GuardedSpell guarded() { return guarded; }

    @Override
    protected void enter() {
        if (emerge(home)) {
            self.take(Stance.CROUCH);
            self.hold(home);
        }
    }

    @Override
    protected boolean script() {
        if (kneeling) {
            self.face(altar);
            if (age % 4 == 0) {
                Fx.stream(at().add(0, 1.2, 0), altar, Fx.BLOOD, age);
            }
            return true;
        }
        if (at().distance(altar) > LEASH) {
            self.walkTo(altar, 1.3F);
            return true;
        }
        return false;
    }

    /** Stops praying and fights. */
    public void rouse() {
        if (kneeling && self != null) {
            kneeling = false;
            self.release();
            self.take(Stance.IDLE);
            Fx.sound(at(), Sound.ENTITY_EVOKER_AMBIENT, 1.0F, 0.7F);
        }
    }

    @Override
    protected void onHurt(Player attacker, double damage) {
        super.onHurt(attacker, damage);
        rouse();
    }

    @Override
    protected void onDeath() {
        // The guarded spell visibly breaks loose from the ritual.
        Fx.burst(at().add(0, 1, 0), Particle.SOUL, 40, 0.4D, 0.12D);
        Fx.sound(at(), Sound.BLOCK_BEACON_DEACTIVATE, 1.0F, 0.7F);
    }

    @Override
    protected List<Piece> look() { return Looks.acolyte(guarded.sign()); }

    @Override
    protected double startHealth() { return HEALTH * plugin.getBloodMoonManager().getNonVampireHealthMultiplier(); }

    @Override
    protected double range() { return 22.0D; }

    @Override
    protected double keepsDistance() { return 6.0D; }
}

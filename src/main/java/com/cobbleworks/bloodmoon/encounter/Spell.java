package com.cobbleworks.bloodmoon.encounter;

import com.cobbleworks.bloodmoon.look.Stance;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import org.bukkit.Sound;

/** One ability: when it may be used, how it is shown, and what happens on each beat. */
public final class Spell {

    final String name;
    int cooldown = 200;
    int weight = 10;
    int windUp = 20;
    int strike = 6;
    int recovery = 20;
    double minRange;
    double maxRange = 16.0D;
    boolean needsSight = true;
    boolean mobile;
    boolean tracks = true;
    double breakDamage;
    Stance windStance = Stance.THROW;
    Stance strikeStance = Stance.SLASH;
    Sound sound = Sound.ENTITY_EVOKER_PREPARE_ATTACK;
    float pitch = 1.0F;
    BooleanSupplier when = () -> true;
    Runnable onStart = () -> { };
    IntConsumer onWind = tick -> { };
    Runnable onStrike = () -> { };
    IntConsumer onHold = tick -> { };
    Runnable onEnd = () -> { };

    public Spell(String name) { this.name = name; }

    public String name() { return name; }
    public Spell cooldown(int ticks) { cooldown = ticks; return this; }
    public Spell weight(int value) { weight = value; return this; }
    public Spell range(double min, double max) { minRange = min; maxRange = max; return this; }
    /** Seconds matter here: this is the player's time to react. */
    public Spell windUp(int ticks, Stance stance) { windUp = ticks; windStance = stance; return this; }
    public Spell strike(int ticks, Stance stance) { strike = ticks; strikeStance = stance; return this; }
    public Spell recovery(int ticks) { recovery = ticks; return this; }
    public Spell sound(Sound value, float valuePitch) { sound = value; pitch = valuePitch; return this; }
    public Spell blind() { needsSight = false; return this; }
    public Spell mobile() { mobile = true; return this; }
    /** Stops turning towards the target during the strike, so the player can step aside. */
    public Spell locksAim() { tracks = false; return this; }
    /** Damage during the cast that interrupts it and leaves the caster open. */
    public Spell breaksAt(double damage) { breakDamage = damage; return this; }
    public Spell when(BooleanSupplier condition) { when = condition; return this; }
    public Spell onStart(Runnable action) { onStart = action; return this; }
    public Spell onWind(IntConsumer action) { onWind = action; return this; }
    public Spell onStrike(Runnable action) { onStrike = action; return this; }
    public Spell onHold(IntConsumer action) { onHold = action; return this; }
    /** Runs when the cast ends for any reason, including interruption and death. */
    public Spell onEnd(Runnable action) { onEnd = action; return this; }
}

package com.cobbleworks.bloodmoon.encounter;

/** The three beats every spell follows: a readable wind-up, the strike, and an opening to hit back. */
public final class CastClock {

    public enum Beat { WIND_UP, STRIKE, RECOVERY, DONE }

    /** No spell may land faster than this, so every one can be seen coming. */
    public static final int MIN_WIND_UP = 10;

    private final int windUp;
    private final int strike;
    private final int recovery;
    private int age;

    public CastClock(int windUp, int strike, int recovery) {
        this.windUp = Math.max(MIN_WIND_UP, windUp);
        this.strike = Math.max(1, strike);
        this.recovery = Math.max(0, recovery);
    }

    public Beat beat() {
        if (age < windUp) {
            return Beat.WIND_UP;
        }
        if (age < windUp + strike) {
            return Beat.STRIKE;
        }
        return age < windUp + strike + recovery ? Beat.RECOVERY : Beat.DONE;
    }

    /** Ticks since the current beat began. */
    public int tick() {
        return switch (beat()) {
            case WIND_UP -> age;
            case STRIKE -> age - windUp;
            case RECOVERY -> age - windUp - strike;
            case DONE -> age - windUp - strike - recovery;
        };
    }

    public void advance() { age++; }

    /** Ends the strike early and goes straight to the opening. */
    public void skipToRecovery() { age = Math.max(age, windUp + strike); }

    public int windUp() { return windUp; }
}

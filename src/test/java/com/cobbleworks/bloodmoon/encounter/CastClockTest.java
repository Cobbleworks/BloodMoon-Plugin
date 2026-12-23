package com.cobbleworks.bloodmoon.encounter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cobbleworks.bloodmoon.encounter.CastClock.Beat;
import org.junit.jupiter.api.Test;

class CastClockTest {

    private static int count(CastClock clock, Beat beat) {
        int ticks = 0;
        while (clock.beat() == beat) {
            clock.advance();
            ticks++;
        }
        return ticks;
    }

    @Test
    void everySpellRunsThroughAllThreeBeats() {
        CastClock clock = new CastClock(20, 5, 15);
        assertEquals(20, count(clock, Beat.WIND_UP));
        assertEquals(5, count(clock, Beat.STRIKE));
        assertEquals(15, count(clock, Beat.RECOVERY));
        assertEquals(Beat.DONE, clock.beat());
    }

    @Test
    void noSpellLandsWithoutWarning() {
        assertEquals(CastClock.MIN_WIND_UP, count(new CastClock(0, 5, 5), Beat.WIND_UP));
    }

    @Test
    void anEarlyEndStillLeavesTheOpening() {
        CastClock clock = new CastClock(20, 40, 15);
        count(clock, Beat.WIND_UP);
        clock.advance();
        clock.skipToRecovery();
        assertEquals(15, count(clock, Beat.RECOVERY));
    }
}

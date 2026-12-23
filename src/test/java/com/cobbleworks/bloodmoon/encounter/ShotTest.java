package com.cobbleworks.bloodmoon.encounter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class ShotTest {

    @Test
    void aLobbedShotComesDownOnItsTarget() {
        double gravity = 0.05D;
        Location from = new Location(null, 0, 66, 0);
        Location to = new Location(null, 9, 64, -4);
        Vector velocity = Shot.lob(from, to, 20, gravity);
        Vector at = from.toVector();
        for (int tick = 0; tick < 20; tick++) {
            // The same order as in flight: gravity first, then the step.
            velocity.setY(velocity.getY() - gravity);
            at.add(velocity);
        }
        assertEquals(0.0D, at.distance(to.toVector()), 1.0E-6);
    }

    @Test
    void fastShotsCannotSkipOverSomeoneBetweenTwoTicks() {
        assertEquals(0.5D, Shot.distance(new Vector(0, 0, 0), new Vector(10, 0, 0), new Vector(5, 0.5, 0)), 1.0E-9);
        assertEquals(1.0D, Shot.distance(new Vector(0, 0, 0), new Vector(10, 0, 0), new Vector(11, 0, 0)), 1.0E-9);
        assertEquals(2.0D, Shot.distance(new Vector(0, 0, 0), new Vector(0, 0, 0), new Vector(0, 2, 0)), 1.0E-9);
    }
}

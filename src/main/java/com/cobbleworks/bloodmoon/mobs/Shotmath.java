package com.cobbleworks.bloodmoon.mobs;

import com.cobbleworks.bloodmoon.encounter.Shot;
import org.bukkit.Location;
import org.bukkit.util.Vector;

/** One gravity for every thrown prop, so arcs look alike and can be learned. */
final class Shotmath {

    static final double GRAVITY = 0.045D;

    private Shotmath() { }

    static Vector lob(Location from, Location to, int ticks) { return Shot.lob(from, to, ticks, GRAVITY); }
}

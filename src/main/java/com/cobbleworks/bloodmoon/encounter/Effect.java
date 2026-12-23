package com.cobbleworks.bloodmoon.encounter;

/** Something an encounter keeps running. It stops with its owner, so nothing can outlive a fight. */
@FunctionalInterface
public interface Effect {

    /** Runs one tick and returns whether the effect goes on. */
    boolean tick();

    /** Called once when the effect finishes or its owner is gone. */
    default void end() { }
}

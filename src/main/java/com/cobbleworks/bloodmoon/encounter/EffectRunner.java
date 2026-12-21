package com.cobbleworks.bloodmoon.encounter;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Runs effects for one owner and ends every one of them when the owner is done. */
public final class EffectRunner {

    private final Logger logger;
    private final List<Effect> running = new ArrayList<>();
    private final List<Effect> arriving = new ArrayList<>();
    private boolean closed;

    public EffectRunner(Logger logger) { this.logger = logger; }

    public void add(Effect effect) {
        if (closed) {
            end(effect);
        } else {
            arriving.add(effect);
        }
    }

    public void tick() {
        running.addAll(arriving);
        arriving.clear();
        for (Effect effect : List.copyOf(running)) {
            // An earlier effect may have ended everything, for example by killing its owner.
            if (!running.contains(effect)) {
                continue;
            }
            boolean goesOn;
            try {
                goesOn = effect.tick();
            } catch (RuntimeException problem) {
                logger.log(Level.WARNING, "A Blood Moon effect was stopped after an error", problem);
                goesOn = false;
            }
            if (!goesOn && running.remove(effect)) {
                end(effect);
            }
        }
    }

    /** Ends everything that is running now. New effects may still be added. */
    public void endAll() {
        List<Effect> ending = new ArrayList<>(running);
        ending.addAll(arriving);
        running.clear();
        arriving.clear();
        ending.forEach(this::end);
    }

    /** One effect that fails to end must not keep the others from ending. */
    private void end(Effect effect) {
        try {
            effect.end();
        } catch (RuntimeException problem) {
            logger.log(Level.WARNING, "A Blood Moon effect did not end cleanly", problem);
        }
    }

    /** Ends everything and refuses new effects. */
    public void close() {
        closed = true;
        endAll();
    }

    public int size() { return running.size() + arriving.size(); }
}

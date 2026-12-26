package dev.zprestige.prestige.client.util.impl;

import java.util.function.LongSupplier;

/** Monotonic action timing, independent of movement-tick boundaries. */
public final class AnchorMacroPacer {
    private final LongSupplier clock;
    private long lastAction;

    public AnchorMacroPacer() {
        this(System::nanoTime);
    }

    public AnchorMacroPacer(LongSupplier clock) {
        this.clock = clock;
        reset();
    }

    public boolean ready(float milliseconds) {
        if (!Float.isFinite(milliseconds)) return false;
        long duration = Math.round(Math.max(0.0, milliseconds) * 1_000_000.0);
        return clock.getAsLong() - lastAction >= duration;
    }

    public void reset() {
        lastAction = clock.getAsLong();
    }
}

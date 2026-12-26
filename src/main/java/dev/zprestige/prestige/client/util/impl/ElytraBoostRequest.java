package dev.zprestige.prestige.client.util.impl;

import java.util.function.LongSupplier;

/** One delayed rocket per key press; holding Space cannot repeat it. */
public final class ElytraBoostRequest {
    private final LongSupplier clock;
    private boolean pending;
    private long deadline;

    public ElytraBoostRequest() { this(System::nanoTime); }
    public ElytraBoostRequest(LongSupplier clock) { this.clock = clock; }

    public void press(float delayMilliseconds) {
        if (pending || !Float.isFinite(delayMilliseconds)) return;
        deadline = clock.getAsLong() + Math.round(Math.max(0, delayMilliseconds) * 1_000_000.0);
        pending = true;
    }

    public boolean consume(boolean flying) {
        if (!pending) return false;
        long elapsed = clock.getAsLong() - deadline;
        if (elapsed > 1_000_000_000L) { reset(); return false; }
        if (elapsed < 0 || !flying) return false;
        reset();
        return true;
    }

    public void reset() { pending = false; }
}

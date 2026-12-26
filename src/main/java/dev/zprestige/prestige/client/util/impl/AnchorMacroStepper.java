package dev.zprestige.prestige.client.util.impl;

import java.util.function.LongSupplier;

/** Advances available stages without spinning on a pending delay/world update. */
public final class AnchorMacroStepper {
    private boolean running;

    public void advance(LongSupplier progress, Runnable step) {
        if (running) return;
        running = true;
        try {
            for (int count = 0; count < 12; count++) {
                long before = progress.getAsLong();
                step.run();
                if (progress.getAsLong() == before) break;
            }
        } finally {
            running = false;
        }
    }
}

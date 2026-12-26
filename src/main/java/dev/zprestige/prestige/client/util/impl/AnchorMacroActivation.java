package dev.zprestige.prestige.client.util.impl;

/** One placement sequence per explicit bind activation, including Hold mode. */
public final class AnchorMacroActivation {
    private boolean requested;
    private boolean started;
    private boolean placed;
    private boolean finished;
    private long generation;

    public void press(boolean hold) {
        if (!hold && requested && !finished) {
            requested = false;
            finished = true;
            return;
        }
        requested = true;
        generation++;
        started = true;
        placed = false;
        finished = false;
    }

    public void release(boolean hold) {
        if (hold) requested = false;
    }

    public boolean active(boolean hold, boolean down) {
        return requested && !finished && (!hold || down);
    }

    public boolean canPlace() {
        return requested && !placed && !finished;
    }

    public void placed() {
        placed = true;
    }

    public boolean hasPlaced() {
        return placed;
    }

    public void finish() {
        if (started) {
            requested = false;
            finished = true;
        }
    }

    public long generation() {
        return generation;
    }

    public void finish(long expectedGeneration) {
        if (expectedGeneration == generation) finish();
    }

    public boolean finished() {
        return finished;
    }

    public boolean started() {
        return started;
    }

    public void reset() {
        generation++;
        requested = started = placed = finished = false;
    }
}

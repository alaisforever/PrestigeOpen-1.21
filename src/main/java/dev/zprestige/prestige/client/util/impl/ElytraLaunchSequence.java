package dev.zprestige.prestige.client.util.impl;

import java.util.function.LongSupplier;

/** Ground jump, a second jump's vanilla glide request, then one boost. */
public final class ElytraLaunchSequence {
    public enum Action { NONE, JUMP, START_GLIDING, BOOST }
    private enum Stage { IDLE, READY, AIRBORNE, WAIT_GLIDE }
    private final LongSupplier clock;
    private Stage stage = Stage.IDLE;
    private long started;

    public ElytraLaunchSequence() { this(System::nanoTime); }
    public ElytraLaunchSequence(LongSupplier clock) { this.clock = clock; }
    public void start() { stage = Stage.READY; started = clock.getAsLong(); }
    public void cancel() { stage = Stage.IDLE; }

    public Action next(boolean grounded, boolean gliding, boolean falling) {
        if (stage == Stage.IDLE) return Action.NONE;
        if (clock.getAsLong() - started > 5_000_000_000L) { cancel(); return Action.NONE; }
        if (gliding) { cancel(); return Action.BOOST; }
        if (stage == Stage.READY) {
            stage = Stage.AIRBORNE;
            if (grounded) return Action.JUMP;
        }
        if (stage == Stage.AIRBORNE && !grounded && falling) {
            stage = Stage.WAIT_GLIDE;
            return Action.START_GLIDING;
        }
        return Action.NONE;
    }
}

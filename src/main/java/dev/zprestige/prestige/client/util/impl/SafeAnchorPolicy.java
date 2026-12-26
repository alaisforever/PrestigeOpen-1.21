package dev.zprestige.prestige.client.util.impl;

/** Selects the single adjacent cover position facing the player. */
public final class SafeAnchorPolicy {
    private SafeAnchorPolicy() {}

    public record FrontOffset(int x, int z) {}

    /** The single adjacent cell on the anchor's player-facing side. */
    public static FrontOffset frontOffset(double playerDeltaX, double playerDeltaZ) {
        if (!Double.isFinite(playerDeltaX) || !Double.isFinite(playerDeltaZ)
                || playerDeltaX == 0 && playerDeltaZ == 0) return null;
        if (Math.abs(playerDeltaX) >= Math.abs(playerDeltaZ)) {
            return new FrontOffset(playerDeltaX > 0 ? 1 : -1, 0);
        }
        return new FrontOffset(0, playerDeltaZ > 0 ? 1 : -1);
    }

}

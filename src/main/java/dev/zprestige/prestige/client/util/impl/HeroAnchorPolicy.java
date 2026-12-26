package dev.zprestige.prestige.client.util.impl;

/** Conditions retained from Hero's Anchor Optimizer 1.1.4 (MIT, HerobaneNair). */
public final class HeroAnchorPolicy {
    private HeroAnchorPolicy() {}

    public static boolean shouldOptimize(int charges, int latency, boolean singleplayer,
            boolean sneaking, boolean handGlowstone, boolean offhandGlowstone, boolean anchorWorks) {
        return latency > 25 && !singleplayer && !sneaking && !handGlowstone && !offhandGlowstone
                && !anchorWorks && charges >= 1 && charges <= 4;
    }
}

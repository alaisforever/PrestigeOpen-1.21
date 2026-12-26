package dev.zprestige.prestige.client.util.impl;

public final class MaceSelection {
    private MaceSelection() {}
    /** -1 marks a slot without a mace. Exact ties retain the selected slot. */
    public static int choose(int[] wind, int[] breach, boolean breachFirst, int selected) {
        if (wind.length != 9 || breach.length != 9) throw new IllegalArgumentException("Expected hotbar");
        int best = -1;
        for (int slot = 0; slot < 9; slot++) {
            if (wind[slot] < 0 || breach[slot] < 0) continue;
            int primary = breachFirst ? breach[slot] : wind[slot];
            int secondary = breachFirst ? wind[slot] : breach[slot];
            int oldPrimary = best < 0 ? -1 : breachFirst ? breach[best] : wind[best];
            int oldSecondary = best < 0 ? -1 : breachFirst ? wind[best] : breach[best];
            if (primary > oldPrimary || primary == oldPrimary && (secondary > oldSecondary
                    || secondary == oldSecondary && slot == selected)) best = slot;
        }
        return best;
    }
}

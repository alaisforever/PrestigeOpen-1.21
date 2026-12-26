package dev.zprestige.prestige.client.util.impl;

import java.util.HashSet;
import java.util.Set;

/** One attempt per target in the same continuous fall, independent of weapon cooldown. */
public final class MaceFallGate {
    private float previous;
    private final Set<Integer> attacked = new HashSet<>();
    public void update(float distance, boolean grounded) {
        if (grounded || distance <= 0 || distance + .01f < previous) attacked.clear();
        previous = distance;
    }
    public boolean ready(float distance, float minimum, int target) {
        return Float.isFinite(distance) && Float.isFinite(minimum) && distance >= minimum && !attacked.contains(target);
    }
    public void mark(int target) { attacked.add(target); }
    public void reset() { attacked.clear(); previous = 0; }
}

package dev.zprestige.prestige.client.util.impl;

public final class TotemHotbarRefill {
    private TotemHotbarRefill() {}

    public static int handSlot(boolean[] totems, int startSlot, int endSlot, int selected) {
        if (totems.length != 9) throw new IllegalArgumentException("Expected nine hotbar slots");
        int start = Math.max(1, Math.min(9, Math.min(startSlot, endSlot))) - 1;
        int end = Math.max(1, Math.min(9, Math.max(startSlot, endSlot))) - 1;
        if (selected >= start && selected <= end && totems[selected]) return selected;
        for (int slot = start; slot <= end; slot++) if (totems[slot]) return slot;
        return -1;
    }

    public static int target(boolean[] totems, boolean[] empty, int startSlot, int endSlot) {
        if (totems.length != 9 || empty.length != 9) throw new IllegalArgumentException("Expected nine hotbar slots");
        int start = Math.max(1, Math.min(9, Math.min(startSlot, endSlot))) - 1;
        int end = Math.max(1, Math.min(9, Math.max(startSlot, endSlot))) - 1;
        for (int slot = start; slot <= end; slot++) {
            if (!totems[slot] && empty[slot]) return slot;
        }
        for (int slot = start; slot <= end; slot++) {
            if (!totems[slot]) return slot;
        }
        return -1;
    }
}

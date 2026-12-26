package dev.zprestige.prestige.client.util.impl;

public final class MouseBindToggle {
    private MouseBindToggle() {}
    public static boolean pressed(boolean down, boolean previouslyDown) { return down && !previouslyDown; }
}

package dev.zprestige.prestige.client.util.impl;

import java.util.List;

public final class CombatModuleOrder {
    private CombatModuleOrder() {}
    private static final List<String> ORDER = List.of("Aim Assist", "Anchor Macro", "Anti Action", "Anti Bot",
            "Auto Crystal", "Auto Elytra", "Auto Hit Crystal", "Auto Mace", "Auto Shield Breaker", "Auto Totem",
            "Backtrack", "Cobweb Placer", "Double Anchor", "Hitboxes", "Kill Aura", "No Miss Delay",
            "Predict Double Hand", "Safe Anchor", "Silent Aim", "Totem Hit", "Triggerbot");

    public static int rank(String name) {
        int index = ORDER.indexOf(name);
        return index < 0 ? Integer.MAX_VALUE : index;
    }
}

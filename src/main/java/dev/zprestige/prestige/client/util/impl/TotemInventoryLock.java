package dev.zprestige.prestige.client.util.impl;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.module.impl.combat.AutoTotem;
import dev.zprestige.prestige.client.ui.drawables.gui.screens.impl.AutoTotemScreen;
import net.minecraft.client.MinecraftClient;

/** Locks only screen input; automated interactionManager.clickSlot calls remain available. */
public final class TotemInventoryLock {
    private TotemInventoryLock() {}

    public static boolean active() {
        if (Prestige.Companion.getSelfDestructed()
                || !(MinecraftClient.getInstance().currentScreen instanceof AutoTotemScreen)) return false;
        for (var module : Prestige.Companion.getModuleManager().getModules()) {
            if (module instanceof AutoTotem totem) return Boolean.TRUE.equals(totem.getEnabled().getObject())
                    && totem.bruh && !Boolean.TRUE.equals(totem.silentInventory.getObject());
        }
        return false;
    }
}

package dev.zprestige.prestige.client.ui.compact;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.handler.impl.KeybindHanlder;
import dev.zprestige.prestige.client.module.impl.menu.ClickGui;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

public final class ClickGuiController {
    public static final int RETRO_SCALE = 2;
    private ClickGuiController() {}

    public static ClickGui module() {
        for (var module : Prestige.Companion.getModuleManager().getModules())
            if (module instanceof ClickGui selector) return selector;
        return null;
    }
    public static boolean isClickGui(Screen screen) {
        return screen != null && (screen == Prestige.Companion.getClickGUI() || screen instanceof RetroClickGuiScreen);
    }
    public static void open() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return;
        if (!isClickGui(client.currentScreen)) KeybindHanlder.setScale(client.getWindow().getScaleFactor());
        showSelected(client);
    }
    public static void styleChanged() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && isClickGui(client.currentScreen)) showSelected(client);
    }
    private static void showSelected(MinecraftClient client) {
        ClickGui selector = module();
        if (selector != null && "Retro".equals(selector.style.getObject())) {
            client.getWindow().setScaleFactor(RETRO_SCALE);
            if (!(client.currentScreen instanceof RetroClickGuiScreen)) client.setScreen(new RetroClickGuiScreen());
        } else {
            client.getWindow().setScaleFactor(2);
            var original = Prestige.Companion.getClickGUI();
            original.setInitPos(true);
            if (client.currentScreen != original) client.setScreen(original);
        }
    }
    public static void restoreScale() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) client.getWindow().setScaleFactor(KeybindHanlder.getScale());
    }
}

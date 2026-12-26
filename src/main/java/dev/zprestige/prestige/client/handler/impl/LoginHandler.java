/*
Prestige cooked by Walmart Solutions
*/
package dev.zprestige.prestige.client.handler.impl;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.RunEvent;
import dev.zprestige.prestige.client.handler.Handler;
import dev.zprestige.prestige.client.protection.HWIDGrabber;
import dev.zprestige.prestige.client.protection.Session;
import dev.zprestige.prestige.client.protection.auth.ConfigStore;
import dev.zprestige.prestige.client.util.MC;
import net.minecraft.client.MinecraftClient;

public class LoginHandler implements MC, Handler {

    private boolean autoLoaded;

    @Override
    public void register() {
        Prestige.Companion.getEventBus().registerListener(this);
    }

    @EventListener
    public void event(RunEvent event) {
        if (Prestige.Companion.getSession() == null) {
            Prestige.Companion.setSession(new Session(1, "User", "user@local", "local", HWIDGrabber.getHWID()));
        }
        if (!autoLoaded && getMc().world != null && getMc().player != null) {
            autoLoaded = true;
            String data = ConfigStore.loadAutoSave();
            if (data != null) {
                Prestige.Companion.getConfigManager().load(data);
            }
        }
    }

    @Override
    public MinecraftClient getMc() {
        return MinecraftClient.getInstance();
    }
}

package dev.zprestige.prestige.client.module.impl.visuals;

import dev.zprestige.prestige.client.event.EventListener;
import dev.zprestige.prestige.client.event.impl.FovEvent;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.IntSetting;

public class FovModifier extends Module {
    public final IntSetting fov;

    public FovModifier() {
        super("FOV Modifier", Category.Visual, "Zooms in or widens the camera field of view");
        fov = setting("FOV", 90, 10, 170).description("Camera FOV in degrees: lower zooms in, higher widens the view");
    }

    @EventListener
    public void event(FovEvent event) {
        event.setFov(Math.max(10, Math.min(170, fov.getObject())));
    }
}

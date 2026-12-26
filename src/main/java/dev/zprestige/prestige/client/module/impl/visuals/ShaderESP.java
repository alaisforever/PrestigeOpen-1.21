package dev.zprestige.prestige.client.module.impl.visuals;

import dev.zprestige.prestige.client.Prestige;
import dev.zprestige.prestige.client.module.Category;
import dev.zprestige.prestige.client.module.Module;
import dev.zprestige.prestige.client.setting.impl.BooleanSetting;
import dev.zprestige.prestige.client.setting.impl.ColorSetting;
import dev.zprestige.prestige.client.setting.impl.FloatSetting;
import dev.zprestige.prestige.client.setting.impl.IntSetting;
import dev.zprestige.prestige.client.shader.ShaderEspRenderer;
import java.awt.Color;

public class ShaderESP extends Module {
    private static ShaderESP instance;
    public final ColorSetting color;
    public final IntSetting thickness;
    public final BooleanSetting glow;
    public final IntSetting glowRadius;
    public final FloatSetting glowStrength;
    public final ShaderEspRenderer renderer;

    public ShaderESP() {
        super("Shader ESP", Category.Visual, "Player silhouettes with a configurable outline and glow through walls");
        instance = this;
        color = setting("Color", new Color(150, 90, 255, 255)).description("Outline and glow color, including opacity");
        thickness = setting("Outline Width", 2, 1, 6).description("Outline thickness in framebuffer pixels");
        glow = setting("Glow", true).description("Adds a soft halo outside player silhouettes");
        glowRadius = setting("Glow Radius", 10, 1, 24).invokeVisibility(value -> glow.getObject()).description("Glow radius in framebuffer pixels");
        glowStrength = setting("Glow Strength", 1.5f, 0.0f, 4.0f).invokeVisibility(value -> glow.getObject()).description("Brightness of the glow");
        renderer = new ShaderEspRenderer();
    }

    public static ShaderESP active() {
        return instance != null && instance.isEnabled() && !Prestige.Companion.getSelfDestructed() ? instance : null;
    }

    public static void releaseResources() {
        if (instance != null) instance.renderer.close();
    }

    @Override
    public void onDisable() {
        renderer.close();
    }
}

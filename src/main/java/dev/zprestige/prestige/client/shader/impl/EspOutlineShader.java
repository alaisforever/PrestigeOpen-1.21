package dev.zprestige.prestige.client.shader.impl;

import dev.zprestige.prestige.client.shader.GlProgram;
import java.awt.Color;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

public class EspOutlineShader extends GlProgram {
    public EspOutlineShader() {
        super(Identifier.of("prestige", "esp_outline"), VertexFormats.POSITION_TEXTURE);
    }

    public void configure(int mask, int blur, int width, int height, int thickness, float glowStrength, Color color) {
        configure(mask,blur,width,height,thickness,glowStrength,color,0,1);
    }
    public void configure(int mask, int blur, int width, int height, int thickness, float glowStrength, Color color,float fill,float core) {
        backingProgram.addSampler("MaskSampler", mask);
        backingProgram.addSampler("GlowSampler", blur);
        findUniform("TexelSize").set(1.0f / width, 1.0f / height);
        findUniform("OutlineWidth").set((float) thickness);
        findUniform("GlowStrength").set(glowStrength);
        findUniform("FillAlpha").set(fill);
        findUniform("CoreBoost").set(core);
        findUniform("OutlineColor").set(color.getRed() / 255.0f, color.getGreen() / 255.0f,
                color.getBlue() / 255.0f, color.getAlpha() / 255.0f);
        use();
    }
}

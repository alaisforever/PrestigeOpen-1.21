package dev.zprestige.prestige.client.shader.impl;

import dev.zprestige.prestige.client.shader.GlProgram;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

public class EspBlurShader extends GlProgram {
    public EspBlurShader() {
        super(Identifier.of("prestige", "esp_blur"), VertexFormats.POSITION_TEXTURE);
    }

    public void configure(int texture, float stepX, float stepY, int radius) {
        backingProgram.addSampler("MaskSampler", texture);
        findUniform("TexelStep").set(stepX, stepY);
        findUniform("Radius").set((float) radius);
        use();
    }
}

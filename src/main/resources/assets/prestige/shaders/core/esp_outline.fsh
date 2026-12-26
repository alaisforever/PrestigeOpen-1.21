#version 150
uniform sampler2D MaskSampler;
uniform sampler2D GlowSampler;
uniform vec2 TexelSize;
uniform float OutlineWidth;
uniform float GlowStrength;
uniform float FillAlpha;
uniform float CoreBoost;
uniform vec4 OutlineColor;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    float center = texture(MaskSampler, texCoord).a;
    float dilated = center;
    for (int i = 1; i <= 6; ++i) {
        if (float(i) > OutlineWidth) break;
        vec2 d = TexelSize * float(i);
        dilated = max(dilated, texture(MaskSampler, texCoord + vec2(d.x, 0.0)).a);
        dilated = max(dilated, texture(MaskSampler, texCoord - vec2(d.x, 0.0)).a);
        dilated = max(dilated, texture(MaskSampler, texCoord + vec2(0.0, d.y)).a);
        dilated = max(dilated, texture(MaskSampler, texCoord - vec2(0.0, d.y)).a);
        vec2 diagonal = d * 0.70710678;
        dilated = max(dilated, texture(MaskSampler, texCoord + diagonal).a);
        dilated = max(dilated, texture(MaskSampler, texCoord - diagonal).a);
        dilated = max(dilated, texture(MaskSampler, texCoord + vec2(diagonal.x, -diagonal.y)).a);
        dilated = max(dilated, texture(MaskSampler, texCoord + vec2(-diagonal.x, diagonal.y)).a);
    }
    float edge = max(0.0, dilated - center);
    float halo = texture(GlowSampler, texCoord).a * GlowStrength * (1.0 - center);
    fragColor = vec4(OutlineColor.rgb, clamp(max(max(edge * CoreBoost, halo),center * FillAlpha) * OutlineColor.a, 0.0, 1.0));
}

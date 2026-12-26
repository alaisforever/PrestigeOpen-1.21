#version 150
uniform sampler2D MaskSampler;
uniform vec2 TexelStep;
uniform float Radius;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    float sum = 0.0;
    float total = 0.0;
    float sigma = max(Radius * 0.5, 0.5);
    for (int i = -24; i <= 24; ++i) {
        float offset = float(i);
        if (abs(offset) > Radius) continue;
        float weight = exp(-0.5 * offset * offset / (sigma * sigma));
        sum += texture(MaskSampler, texCoord + TexelStep * offset).a * weight;
        total += weight;
    }
    fragColor = vec4(1.0, 1.0, 1.0, sum / max(total, 0.0001));
}

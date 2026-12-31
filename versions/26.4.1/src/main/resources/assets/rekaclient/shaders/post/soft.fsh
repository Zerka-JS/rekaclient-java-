#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D World;

layout(std140) uniform Numbers {
    float StepX;
    float StepY;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// The first time, when nothing moves sideways: the mean of 4 x 4 pixels. Then a blur in one direction, with the weights of a bell.
void main() {
    vec2 pixel = 1.0 / vec2(textureSize(World, 0));
    if (StepX == 0.0 && StepY == 0.0) {
        vec3 sum = texture(World, texCoord + pixel).rgb + texture(World, texCoord - pixel).rgb;
        sum += texture(World, texCoord + vec2(pixel.x, -pixel.y)).rgb + texture(World, texCoord + vec2(-pixel.x, pixel.y)).rgb;
        fragColor = vec4(sum * 0.25, 1.0);
        return;
    }
    vec3 sum = vec3(0.0);
    float weights = 0.0;
    for (int i = -6; i <= 6; i++) {
        float away = float(i) * 0.4;
        float weight = exp(-0.5 * away * away);
        sum += texture(World, clamp(texCoord + away * vec2(StepX, StepY) * pixel, 0.5 * pixel, 1.0 - 0.5 * pixel)).rgb * weight;
        weights += weight;
    }
    fragColor = vec4(sum / weights, 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D World;
uniform sampler2D Depth;

layout(std140) uniform Numbers {
    float ScaleZ;
    float MoveZ;
    float Focus;
    float Strength;
    float Range;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float distanceAt(vec2 at) {
    float depth = texture(Depth, at).r;
    #ifndef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    depth = depth * 2.0 - 1.0;
    #endif
    return MoveZ / (depth + ScaleZ);
}

/** How blurry something is, from 0 to 1. */
float blurAt(float distance) {
    distance = min(abs(distance), 512.0);
    float sharp = Focus * 0.35 * Range;
    float away = max(abs(distance - Focus) - sharp, 0.0);
    return clamp(away / (distance + Focus) * 1.4 * Strength, 0.0, 1.0);
}

void main() {
    vec2 size = vec2(textureSize(World, 0));
    float here = distanceAt(texCoord), blur = blurAt(here);
    float most = size.y * 0.009 * min(Strength, 2.0);
    vec3 sum = texture(World, texCoord).rgb;
    float total = 1.0;
    // Points on a spiral, each at the same distance from the others
    for (int i = 1; i <= 40; i++) {
        float radius = sqrt(float(i) / 40.0), angle = float(i) * 2.39996323;
        vec2 at = texCoord + vec2(cos(angle), sin(angle)) * radius * most / size;
        float there = distanceAt(at), its = blurAt(there);
        // What is sharp and in front does not leak on what is behind
        float reach = there > here ? min(its, blur) : its;
        float weight = smoothstep(radius - 0.15, radius + 0.15, reach);
        sum += texture(World, at).rgb * weight;
        total += weight;
    }
    fragColor = vec4(sum / total, 1.0);
}

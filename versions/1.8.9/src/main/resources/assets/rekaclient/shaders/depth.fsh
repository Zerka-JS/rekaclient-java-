#version 120

uniform sampler2D World;
uniform vec2 Size;
uniform sampler2D Depth;

uniform float ScaleZ;
uniform float MoveZ;
uniform float Focus;
uniform float Strength;
uniform float Range;

varying vec2 texCoord;

float distanceAt(vec2 at) {
    float depth = texture2D(Depth, at).r;
    depth = depth * 2.0 - 1.0;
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
    vec2 size = Size;
    float here = distanceAt(texCoord), blur = blurAt(here);
    float most = size.y * 0.009 * min(Strength, 2.0);
    vec3 sum = texture2D(World, texCoord).rgb;
    float total = 1.0;
    // Points on a spiral, each at the same distance from the others
    for (int i = 1; i <= 40; i++) {
        float radius = sqrt(float(i) / 40.0), angle = float(i) * 2.39996323;
        vec2 at = texCoord + vec2(cos(angle), sin(angle)) * radius * most / size;
        float there = distanceAt(at), its = blurAt(there);
        // What is sharp and in front does not leak on what is behind
        float reach = there > here ? min(its, blur) : its;
        float weight = smoothstep(radius - 0.15, radius + 0.15, reach);
        sum += texture2D(World, at).rgb * weight;
        total += weight;
    }
    gl_FragColor = vec4(sum / total, 1.0);
}

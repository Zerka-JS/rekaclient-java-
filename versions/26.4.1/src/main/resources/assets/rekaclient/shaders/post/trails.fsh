#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D World;
uniform sampler2D Last;

layout(std140) uniform Numbers {
    float Share;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 color = texture(World, texCoord).rgb;
    vec3 trail = texture(Last, texCoord).rgb - color;
    // A trail always loses something, or the rounding of the colors would leave ghosts on the screen
    trail = sign(trail) * max(abs(trail) * Share - 0.6 / 255.0, 0.0);
    fragColor = vec4(color + trail, 1.0);
}

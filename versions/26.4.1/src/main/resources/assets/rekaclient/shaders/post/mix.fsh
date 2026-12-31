#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D World;
uniform sampler2D Soft;

layout(std140) uniform Numbers {
    float Share;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = vec4(mix(texture(World, texCoord).rgb, texture(Soft, texCoord).rgb, Share), 1.0);
}

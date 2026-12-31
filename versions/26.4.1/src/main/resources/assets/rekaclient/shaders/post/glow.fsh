#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D World;
uniform sampler2D Soft;

layout(std140) uniform Numbers {
    float Strength;
    float Inside;
    float Solid;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// World has only the shapes that shine. The light stays mostly around them: what is inside keeps its own colors, or takes the one of the light.
void main() {
    vec3 shape = texture(World, texCoord).rgb;
    float inside = step(0.02, max(shape.r, max(shape.g, shape.b)));
    fragColor = vec4(max(min(texture(Soft, texCoord).rgb * Strength, 1.0) * (1.0 - Inside * inside), shape * Solid), 1.0);
}

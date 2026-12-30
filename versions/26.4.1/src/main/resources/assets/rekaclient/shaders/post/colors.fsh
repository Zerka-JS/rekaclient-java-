#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D World;

layout(std140) uniform Numbers {
    float Saturation;
    float Contrast;
    float Steps;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 color = texture(World, texCoord).rgb;
    float gray = dot(color, vec3(0.299, 0.587, 0.114));
    color = clamp(mix(vec3(gray), color, Saturation), 0.0, 1.0);
    color = clamp((color - 0.5) * Contrast + 0.5, 0.0, 1.0);
    if (Steps > 0.0) color = floor(color * Steps + 0.5) / Steps;
    fragColor = vec4(color, 1.0);
}

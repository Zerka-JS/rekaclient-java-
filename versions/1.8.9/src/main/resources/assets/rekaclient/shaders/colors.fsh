#version 120

uniform sampler2D World;

uniform float Saturation;
uniform float Contrast;
uniform float Steps;

varying vec2 texCoord;

void main() {
    vec3 color = texture2D(World, texCoord).rgb;
    float gray = dot(color, vec3(0.299, 0.587, 0.114));
    color = clamp(mix(vec3(gray), color, Saturation), 0.0, 1.0);
    color = clamp((color - 0.5) * Contrast + 0.5, 0.0, 1.0);
    if (Steps > 0.0) color = floor(color * Steps + 0.5) / Steps;
    gl_FragColor = vec4(color, 1.0);
}

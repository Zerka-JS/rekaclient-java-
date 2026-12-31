#version 120

uniform sampler2D World;
uniform sampler2D Soft;

uniform float Strength;
uniform float Inside;
uniform float Solid;

varying vec2 texCoord;

// World has only the shapes that shine. The light stays mostly around them: what is inside keeps its own colors, or takes the one of the light.
void main() {
    vec3 shape = texture2D(World, texCoord).rgb;
    float inside = step(0.02, max(shape.r, max(shape.g, shape.b)));
    gl_FragColor = vec4(max(min(texture2D(Soft, texCoord).rgb * Strength, 1.0) * (1.0 - Inside * inside), shape * Solid), 1.0);
}

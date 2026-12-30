#version 120

uniform sampler2D World;
uniform sampler2D Last;

uniform float Share;

varying vec2 texCoord;

void main() {
    vec3 color = texture2D(World, texCoord).rgb;
    vec3 trail = texture2D(Last, texCoord).rgb - color;
    // A trail always loses something, or the rounding of the colors would leave ghosts on the screen
    trail = sign(trail) * max(abs(trail) * Share - 0.6 / 255.0, 0.0);
    gl_FragColor = vec4(color + trail, 1.0);
}

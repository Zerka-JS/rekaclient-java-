#version 120

uniform sampler2D World;
uniform vec2 Size;

uniform float StepX;
uniform float StepY;

varying vec2 texCoord;

// The first time, when nothing moves sideways: the mean of 4 x 4 pixels. Then a blur in one direction, with the weights of a bell.
void main() {
    vec2 pixel = 1.0 / Size;
    if (StepX == 0.0 && StepY == 0.0) {
        vec3 sum = texture2D(World, texCoord + pixel).rgb + texture2D(World, texCoord - pixel).rgb;
        sum += texture2D(World, texCoord + vec2(pixel.x, -pixel.y)).rgb + texture2D(World, texCoord + vec2(-pixel.x, pixel.y)).rgb;
        gl_FragColor = vec4(sum * 0.25, 1.0);
        return;
    }
    vec3 sum = vec3(0.0);
    float weights = 0.0;
    for (int i = -6; i <= 6; i++) {
        float away = float(i) * 0.4;
        float weight = exp(-0.5 * away * away);
        sum += texture2D(World, clamp(texCoord + away * vec2(StepX, StepY) * pixel, 0.5 * pixel, 1.0 - 0.5 * pixel)).rgb * weight;
        weights += weight;
    }
    gl_FragColor = vec4(sum / weights, 1.0);
}

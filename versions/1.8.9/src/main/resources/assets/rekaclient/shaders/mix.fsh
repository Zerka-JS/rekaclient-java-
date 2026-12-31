#version 120

uniform sampler2D World;
uniform sampler2D Soft;

uniform float Share;

varying vec2 texCoord;

void main() {
    gl_FragColor = vec4(mix(texture2D(World, texCoord).rgb, texture2D(Soft, texCoord).rgb, Share), 1.0);
}

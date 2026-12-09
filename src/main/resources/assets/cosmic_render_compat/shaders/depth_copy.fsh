#version 330 core
in vec2 texCoord;

// Copies the scene depth into the weather canvas, so terrain in front still hides the weather.
uniform sampler2D SceneDepth;

void main() {
    gl_FragDepth = texture(SceneDepth, texCoord).r;
}

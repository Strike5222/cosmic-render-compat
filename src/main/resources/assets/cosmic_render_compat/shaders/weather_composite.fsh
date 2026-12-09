#version 330 core
in vec2 texCoord;

// Cosmic's weather, drawn into a canvas cleared to 0 with "over" alpha: the colour is premultiplied.
uniform sampler2D Weather;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 weather = texture(Weather, texCoord);
    if (weather.a <= 0.0 && dot(weather.rgb, vec3(1.0)) <= 0.0) discard;
    fragColor = weather;
}

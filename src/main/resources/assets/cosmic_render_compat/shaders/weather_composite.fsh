#version 330 core
in vec2 texCoord;

// Cosmic's weather, drawn into a canvas cleared to 0 with "over" alpha: the colour is premultiplied.
uniform sampler2D Weather;
// The canvas depth: the weather's own depth where it was drawn (vanilla projection, -1..1 clip)
uniform sampler2D WeatherDepth;
// Cosmic's terrain fog of this frame (see TerrainFog): far weather fades into the atmosphere like the land does
uniform bool HasFog;
uniform sampler2D Atmosphere;
uniform mat4 InverseProjectionView;
uniform vec3 FogParams;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 weather = texture(Weather, texCoord);
    if (weather.a <= 0.0 && dot(weather.rgb, vec3(1.0)) <= 0.0) discard;
    if (HasFog) {
        float depth = texture(WeatherDepth, texCoord).r;
        vec4 position = InverseProjectionView * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
        vec3 cameraToFragment = position.xyz / position.w;
        float distanceSquared = max(dot(cameraToFragment.xz, cameraToFragment.xz), cameraToFragment.y * cameraToFragment.y);
        if (distanceSquared > FogParams.x) {
            float fog = clamp((sqrt(distanceSquared) - FogParams.y) * FogParams.z, 0.0, 1.0);
            fog = fog * fog * (3.0 - 2.0 * fog);
            // premultiplied: the covered part turns into fog colour, coverage stays
            weather.rgb = mix(weather.rgb, texture(Atmosphere, texCoord).rgb * weather.a, fog);
        }
    }
    fragColor = weather;
}

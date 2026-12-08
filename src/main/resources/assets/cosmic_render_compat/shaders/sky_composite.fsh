#version 330 core
in vec2 texCoord;

uniform sampler2D CosmicSky;
uniform sampler2D NearDepth;
uniform sampler2D FarDepth;
uniform bool HasFarDepth;
uniform float FarClearDepth;

layout(location = 0) out vec4 fragColor;

void main() {
    // Near terrain: anything closer than the far plane is not sky.
    if (texture(NearDepth, texCoord).r < 1.0) discard;
    // Voxy far terrain. Exact compare on purpose: with an infinite projection distant LODs can sit
    // arbitrarily close to the clear value, and Voxy may use forward or reverse Z.
    if (HasFarDepth && texture(FarDepth, texCoord).r != FarClearDepth) discard;
    fragColor = vec4(texture(CosmicSky, texCoord).rgb, 1.0);
}

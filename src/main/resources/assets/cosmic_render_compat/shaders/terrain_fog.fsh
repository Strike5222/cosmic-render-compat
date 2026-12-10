#version 330 core
in vec2 texCoord;

// Cosmic's terrain fog (same maths as cosmos:sky/fog/terrain), laid over the finished frame of a shader pack.
// Fog colour per pixel = Cosmic's atmosphere colour in that direction, so the land fades into Cosmic's sky.
uniform sampler2D Atmosphere;
uniform sampler2D SceneDepth;
// Voxy far terrain (kept out of the scene depth by packs), moved into the vanilla projection (FarToScene)
uniform sampler2D FarDepth;
uniform bool HasFarDepth;
uniform float FarClearDepth;
uniform bool ZeroToOne;
uniform mat4 FarToScene;
// ndc -> camera relative position (inverse of projection * view without translation)
uniform mat4 InverseProjectionView;
// x = fog start squared, y = fog start, z = 1 / fog range
uniform vec3 FogParams;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 ndc = texCoord * 2.0 - 1.0;
    float depth = texture(SceneDepth, texCoord).r;
    vec4 position;
    if (depth < 1.0) {
        position = InverseProjectionView * vec4(ndc, ZeroToOne ? depth : depth * 2.0 - 1.0, 1.0);
    } else {
        if (!HasFarDepth) discard;
        float far = texture(FarDepth, texCoord).r;
        // exact compare, same as the sky composite: Voxy may use forward or reverse Z
        if (far == FarClearDepth) discard;
        // no divide in between: Voxy land lies past the vanilla far plane, where the vanilla depth would flip sign.
        // InverseProjectionView * FarToScene = inverse(voxyProjection * view), straight to the camera relative spot
        position = InverseProjectionView * (FarToScene * vec4(ndc, ZeroToOne ? far : far * 2.0 - 1.0, 1.0));
    }

    vec3 cameraToFragment = position.xyz / position.w;
    // cylinder shaped distance, height does not add on top of the horizontal one
    float cylinderDistanceSquared = max(dot(cameraToFragment.xz, cameraToFragment.xz), cameraToFragment.y * cameraToFragment.y);
    if (cylinderDistanceSquared <= FogParams.x) discard;

    float fogAmount = clamp((sqrt(cylinderDistanceSquared) - FogParams.y) * FogParams.z, 0.0, 1.0);
    fragColor = vec4(texture(Atmosphere, texCoord).rgb, fogAmount * fogAmount * (3.0 - 2.0 * fogAmount));
}

#version 330 core
in vec2 texCoord;

// Copies the scene depth into the weather canvas, so terrain in front still hides the weather.
uniform sampler2D SceneDepth;
// Voxy far terrain, which shader packs keep out of the scene depth. Its depth uses Voxy's own near/far planes,
// so it is moved into the vanilla projection first (FarToScene = vanilla * inverse(voxy)).
uniform sampler2D FarDepth;
uniform bool HasFarDepth;
uniform float FarClearDepth;
uniform bool ZeroToOne;
uniform mat4 FarToScene;

void main() {
    float depth = texture(SceneDepth, texCoord).r;
    if (HasFarDepth && depth >= 1.0) {
        float far = texture(FarDepth, texCoord).r;
        // exact compare, same as the sky composite: Voxy may use forward or reverse Z
        if (far != FarClearDepth) {
            vec4 ndc = vec4(texCoord * 2.0 - 1.0, ZeroToOne ? far : far * 2.0 - 1.0, 1.0);
            vec4 clip = FarToScene * ndc;
            float z = clip.z / clip.w;
            // past the vanilla far plane the result is above 1: the funnel is clipped there anyway
            depth = clamp(ZeroToOne ? z : z * 0.5 + 0.5, 0.0, 1.0);
        }
    }
    gl_FragDepth = depth;
}

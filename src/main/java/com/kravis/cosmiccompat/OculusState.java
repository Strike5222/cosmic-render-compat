package com.kravis.cosmiccompat;

import net.irisshaders.iris.Iris;

/**
 * Shader-pack state read straight from Oculus. Only touch this class when Oculus is installed:
 * every caller is a mixin that CompatMixinPlugin applies only with Oculus present.
 */
public final class OculusState {
    private OculusState() {
    }

    /** A pack pipeline is built and drawing right now (false in space, where Oculus runs its no-shader pipeline). */
    public static boolean packInUse() {
        return Iris.isPackInUseQuick();
    }
}

package com.kravis.cosmiccompat;

/**
 * True only while Oculus builds a shader pack pipeline (the IrisRenderingPipeline constructor inside
 * Iris.createPipeline). Every pack program is compiled in that window through Minecraft's shader path.
 * Set by OculusPackCompileMixin; read by SoulShadeShaderRewriteGateMixin.
 */
public final class PackCompile {
    private static boolean active;

    private PackCompile() {
    }

    public static boolean active() {
        return active;
    }

    public static void set(boolean value) {
        active = value;
    }
}

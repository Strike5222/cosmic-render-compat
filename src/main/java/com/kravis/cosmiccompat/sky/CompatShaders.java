package com.kravis.cosmiccompat.sky;

import org.lwjgl.opengl.GL32C;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Loads this mod's own GLSL programs from assets/cosmic_render_compat/shaders. */
final class CompatShaders {
    private CompatShaders() {
    }

    /** Compiles and links one shader pair; throws with the GL log on failure. */
    static int link(String vertexName, String fragmentName) {
        int vertex = compile(GL32C.GL_VERTEX_SHADER, vertexName);
        int fragment = compile(GL32C.GL_FRAGMENT_SHADER, fragmentName);
        int linked = GL32C.glCreateProgram();
        GL32C.glAttachShader(linked, vertex);
        GL32C.glAttachShader(linked, fragment);
        GL32C.glLinkProgram(linked);
        GL32C.glDeleteShader(vertex);
        GL32C.glDeleteShader(fragment);
        if (GL32C.glGetProgrami(linked, GL32C.GL_LINK_STATUS) == 0) {
            String log = GL32C.glGetProgramInfoLog(linked);
            GL32C.glDeleteProgram(linked);
            throw new IllegalStateException(fragmentName + " link failed: " + log);
        }
        return linked;
    }

    private static int compile(int type, String name) {
        String source;
        try (InputStream input = CompatShaders.class.getResourceAsStream("/assets/cosmic_render_compat/shaders/" + name)) {
            if (input == null) throw new IllegalStateException("Missing shader " + name);
            source = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read shader " + name, error);
        }
        int shader = GL32C.glCreateShader(type);
        GL32C.glShaderSource(shader, source);
        GL32C.glCompileShader(shader);
        if (GL32C.glGetShaderi(shader, GL32C.GL_COMPILE_STATUS) == 0) {
            String log = GL32C.glGetShaderInfoLog(shader);
            GL32C.glDeleteShader(shader);
            throw new IllegalStateException(name + " failed: " + log);
        }
        return shader;
    }
}

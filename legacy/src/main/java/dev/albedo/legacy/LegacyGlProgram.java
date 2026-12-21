package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.sky.SkyLayerSteps;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.io.IOException;

class LegacyGlProgram {
    private static final int INFO_LOG_LENGTH = 32768;

    private final String vertexName;
    private final String fragmentName;
    private final String steps;
    private final ShaderSource.Dialect dialect;
    private final String what;
    private final String fallback;
    private ShaderState state = ShaderState.NOT_STARTED;
    private int id;

    LegacyGlProgram(String name, String steps, ShaderSource.Dialect dialect, String what, String fallback) {
        this(name, name, steps, dialect, what, fallback);
    }

    LegacyGlProgram(String vertexName, String fragmentName, String steps, ShaderSource.Dialect dialect, String what, String fallback) {
        this.vertexName = vertexName;
        this.fragmentName = fragmentName;
        this.steps = steps;
        this.dialect = dialect;
        this.what = what;
        this.fallback = fallback;
    }

    final boolean ready() {
        if (state == ShaderState.NOT_STARTED) compile();
        return state.usable();
    }

    final int id() {
        return id;
    }

    final int uniform(String uniform) {
        return GL20.glGetUniformLocation(id, uniform);
    }

    void linked() {}

    final void close() {
        if (state.usable()) GL20.glDeleteProgram(id);
        state = state.to(ShaderState.CLOSED);
    }

    private void compile() {
        // A throw that no catch takes leaves RUNNING, so the program never compiles again.
        state = state.to(ShaderState.RUNNING);
        if (dialect == null) {
            state = state.to(ShaderState.FAILED);
            return;
        }
        int program = GL20.glCreateProgram();
        int vertex = 0;
        int fragment = 0;
        try {
            ShaderSource.Includes includes = SkyLayerSteps.includes(steps);
            vertex = shader(GL20.GL_VERTEX_SHADER, ShaderSource.classic(vertexName, true, dialect, includes));
            fragment = shader(GL20.GL_FRAGMENT_SHADER, ShaderSource.classic(fragmentName, false, dialect, includes));
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException(GL20.glGetProgramInfoLog(program, INFO_LOG_LENGTH));
            }
        } catch (IOException | IllegalStateException e) {
            GL20.glDeleteProgram(program);
            state = state.to(ShaderState.FAILED);
            Albedo.get().platform().warn("Cannot compile the " + what + " " + fragmentName + ". " + fallback, e);
            return;
        } finally {
            if (vertex != 0) GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
        }
        id = program;
        state = state.to(ShaderState.READY);
        linked();
        Albedo.get().platform().info("Compiled the " + what + " " + fragmentName + " as " + dialect);
    }

    private static int shader(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, INFO_LOG_LENGTH);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException(log);
        }
        return shader;
    }
}

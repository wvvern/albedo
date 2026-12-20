package dev.albedo.legacy;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

final class LegacyGl {
    private static final int MANAGED_TEXTURE_UNITS = 8;

    private LegacyGl() {}

    static void resetUnpack() {
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
    }

    static void setSkyTextureParams() {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    static int currentProgram() {
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        // A deleted program is gone once another one is in use, and setting it again would be a GL error.
        return program != 0 && GL20.glGetProgrami(program, GL20.GL_DELETE_STATUS) == GL11.GL_TRUE ? 0 : program;
    }

    static void restoreProgram(int program) {
        GL20.glUseProgram(program);
    }

    static void withTexture0(int targetTextureId, Runnable action) {
        int activeBefore = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int texture0Before = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(targetTextureId);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, targetTextureId);
        try {
            action.run();
        } finally {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GlStateManager.bindTexture(texture0Before);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture0Before);
            if (activeBefore >= GL13.GL_TEXTURE0 && activeBefore < GL13.GL_TEXTURE0 + MANAGED_TEXTURE_UNITS) {
                GlStateManager.setActiveTexture(activeBefore);
            }
            GL13.glActiveTexture(activeBefore);
        }
    }
}

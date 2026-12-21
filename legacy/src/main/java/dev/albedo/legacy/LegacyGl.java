package dev.albedo.legacy;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.nio.IntBuffer;

final class LegacyGl {
    private static final int MANAGED_TEXTURE_UNITS = 8;
    private static final int MAX_GL_ERROR_DRAIN = 32;
    private static final IntBuffer COLOR_MASK = BufferUtils.createIntBuffer(16);
    private static int maxTextureSize;

    private LegacyGl() {}

    static int maxTextureSize() {
        if (maxTextureSize == 0) maxTextureSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        return maxTextureSize;
    }

    static void clearErrors() {
        for (int i = 0; i < MAX_GL_ERROR_DRAIN && GL11.glGetError() != GL11.GL_NO_ERROR; i++) {
            // drain prior GL errors before checking an allocation
        }
    }

    static void generateMipmap() {
        ContextCapabilities caps = GLContext.getCapabilities();
        if (caps.OpenGL30) GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        else if (caps.GL_ARB_framebuffer_object) ARBFramebufferObject.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        else if (caps.GL_EXT_framebuffer_object) EXTFramebufferObject.glGenerateMipmapEXT(GL11.GL_TEXTURE_2D);
    }

    static void resetUnpack() {
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
    }

    static void setSkyTextureParams(boolean mipmaps) {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, mipmaps ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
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

    static void withDrawState(int texture0, Runnable action) {
        int programBefore = currentProgram();
        boolean depthBefore = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        int depthFuncBefore = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean depthMaskBefore = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        COLOR_MASK.clear();
        GL11.glGetInteger(GL11.GL_COLOR_WRITEMASK, COLOR_MASK);
        boolean maskR = COLOR_MASK.get(0) != 0, maskG = COLOR_MASK.get(1) != 0, maskB = COLOR_MASK.get(2) != 0, maskA = COLOR_MASK.get(3) != 0;
        boolean blendBefore = GL11.glIsEnabled(GL11.GL_BLEND);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        boolean cullBefore = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        withTexture0(texture0, () -> {
            try {
                action.run();
            } finally {
                if (cullBefore) GlStateManager.enableCull();
                else GlStateManager.disableCull();
                GlStateManager.tryBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
                if (blendBefore) GlStateManager.enableBlend();
                else GlStateManager.disableBlend();
                GlStateManager.colorMask(maskR, maskG, maskB, maskA);
                GlStateManager.depthMask(depthMaskBefore);
                GlStateManager.depthFunc(depthFuncBefore);
                if (depthBefore) GlStateManager.enableDepth();
                else GlStateManager.disableDepth();
                restoreProgram(programBefore);
            }
        });
    }
}

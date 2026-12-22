package dev.albedo.modern;

//? if gl_program {
/*import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
//? if >=1.21.5 {
import com.mojang.blaze3d.opengl.GlStateManager;
//?} else {
/^import com.mojang.blaze3d.platform.GlStateManager;
^///?}

// The GL state that the raw GL work of the mod changes, read from the GL before the work and put back after it, through
// GlStateManager where the game keeps a copy of the state.
final class GlState {
    private static final boolean SAMPLERS = GL.getCapabilities().OpenGL33;
    private static final float[] WHITE = {1f, 1f, 1f, 1f};
    private static final int MAX_GL_ERROR_DRAIN = 32;
    private static int maxTextureSize;

    private final boolean targets;
    private final boolean vertexArrays;
    private final int program = program();
    private int vertexArray;
    private final int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
    private final int texture0;
    private int sampler0;
    private final boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
    private final boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final int[] colorMask = new int[4];
    private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
    private final int blendSourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int blendDestRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int blendSourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int blendDestAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private int arrayBuffer;
    private int drawFramebuffer;
    private int readFramebuffer;
    private final int[] viewport = new int[4];
    private int texture1;
    private int sampler1;
    private boolean scissor;
    private int packBuffer;
    private int unpackBuffer;

    private GlState(boolean targets, boolean vertexArrays) {
        this.targets = targets;
        this.vertexArrays = vertexArrays;
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, colorMask);
        if (vertexArrays) vertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        texture0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (SAMPLERS) {
            sampler0 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
            GL33.glBindSampler(0, 0);
        }
        if (targets) {
            // The pixel buffers stay unbound until restore, so that the pixel transfers of the work use client memory.
            packBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
            unpackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
            arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
            drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            GlStateManager._activeTexture(GL13.GL_TEXTURE1);
            texture1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            if (SAMPLERS) {
                sampler1 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
                GL33.glBindSampler(1, 0);
            }
            scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        }
        GlStateManager._activeTexture(activeTexture);
    }

    static int maxTextureSize() {
        if (maxTextureSize == 0) maxTextureSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        return maxTextureSize;
    }

    static void clearErrors() {
        for (int i = 0; i < MAX_GL_ERROR_DRAIN && GL11.glGetError() != GL11.GL_NO_ERROR; i++) {
            // drain prior GL errors before checking an allocation
        }
    }

    static void setSkyTextureParams(boolean mipmaps) {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, mipmaps ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    // Reads the state of a draw into the frame: the program, the vertex array, the texture of unit 0, the depth state, the blend state and the cull.
    static GlState ofDraw() {
        return new GlState(false, true);
    }

    // Reads the state of a draw with no vertex array, which OpenGL 2.0 of the fixed function versions may not have.
    static GlState ofFixedDraw() {
        return new GlState(false, false);
    }

    // Reads the state of a draw and also the array buffer, the framebuffers, the viewport, the texture of unit 1, the scissor test and the pixel buffers.
    static GlState ofAll() {
        return new GlState(true, true);
    }

    // Clears draw framebuffer 0 to opaque white without disturbing the game's tracked GL state.
    static void clearWhite(int framebufferId) {
        GlState saved = ofAll();
        try {
            GlStateManager._disableScissorTest();
            GlStateManager._colorMask(true, true, true, true);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebufferId);
            GL30.glClearBufferfv(GL11.GL_COLOR, 0, WHITE);
        } finally {
            saved.restore();
        }
    }

    // The program in use, or 0 if the game deleted it, as at a reload, because it is gone once another program is in use. Setting
    // it again would be a GL error, which a driver thread reports, and LWJGL then blocks the exit of the game in that thread.
    static int program() {
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        return program != 0 && GL20.glGetProgrami(program, GL20.GL_DELETE_STATUS) == GL11.GL_TRUE ? 0 : program;
    }

    // Whether the draws go to the whole of this framebuffer, which an other mod can change.
    static boolean drawsInto(int framebuffer, int width, int height) {
        if (GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != framebuffer) return false;
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        return viewport[0] == 0 && viewport[1] == 0 && viewport[2] == width && viewport[3] == height;
    }

    void restore() {
        if (targets) {
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
            GlStateManager._viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GlStateManager._activeTexture(GL13.GL_TEXTURE1);
            GlStateManager._bindTexture(texture1);
            if (SAMPLERS) GL33.glBindSampler(1, sampler1);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
            if (scissor) GlStateManager._enableScissorTest();
            else GlStateManager._disableScissorTest();
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, packBuffer);
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
        }
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(texture0);
        if (SAMPLERS) GL33.glBindSampler(0, sampler0);
        GlStateManager._activeTexture(activeTexture);
        GlStateManager._glUseProgram(program);
        //? if gl_fixed {
        /^if (vertexArrays) GL30.glBindVertexArray(vertexArray);
        ^///?} else {
        if (vertexArrays) GlStateManager._glBindVertexArray(vertexArray);
        //?}
        if (depthTest) GlStateManager._enableDepthTest();
        else GlStateManager._disableDepthTest();
        GlStateManager._depthFunc(depthFunc);
        GlStateManager._depthMask(depthMask);
        GlStateManager._colorMask(colorMask[0] != 0, colorMask[1] != 0, colorMask[2] != 0, colorMask[3] != 0);
        if (blend) GlStateManager._enableBlend();
        else GlStateManager._disableBlend();
        GlStateManager._blendFuncSeparate(blendSourceRgb, blendDestRgb, blendSourceAlpha, blendDestAlpha);
        if (cull) GlStateManager._enableCull();
        else GlStateManager._disableCull();
    }
}
*///?}

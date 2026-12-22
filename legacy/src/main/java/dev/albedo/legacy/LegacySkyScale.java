package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.DevMode;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyScale;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

// Draws the sharp sky into a target smaller than the main one and enlarges it onto the pixels that the world left empty, so
// that the outline of the world keeps the full resolution.
// Twin of modern FixedSkyScale: a fix lands in both, with the steps in the same order.
final class LegacySkyScale {
    private static final class Program extends LegacyGlProgram {
        private int scale;
        private int image;
        private final String sampler;

        Program(String fragment, String sampler) {
            super(SkyLayerSteps.SCALED, fragment, "", LegacySharpSky.dialect(), "scaled sky shader",
                    "The sky draws at full resolution.");
            this.sampler = sampler;
        }

        @Override
        void linked() {
            scale = uniform("SkyScale");
            image = uniform(sampler);
        }

        // Draws the whole target with the program in use and the texture of unit 0.
        void draw(float[] sizes) {
            GL20.glUniform4f(scale, sizes[0], sizes[1], sizes[2], sizes[3]);
            GL20.glUniform1i(image, 0);
            GL11.glBegin(GL11.GL_TRIANGLES);
            GL11.glVertex2f(-1f, -1f);
            GL11.glVertex2f(3f, -1f);
            GL11.glVertex2f(-1f, 3f);
            GL11.glEnd();
        }
    }

    private static final Program MASK = new Program(SkyLayerSteps.MASK, "AlbedoDepth");
    private static final Program ENLARGE = new Program(SkyLayerSteps.SCALED, "AlbedoScaled");
    private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);

    private static int color;
    private static int depth;
    private static int framebuffer;
    private static int targetWidth;
    private static int targetHeight;
    // The game keeps its depth in a renderbuffer or in the window, which no shader can read, so each frame that uses the mask
    // copies it here.
    private static int mainDepth;
    private static int mainWidth;
    private static int mainHeight;
    private static boolean failed;
    private static boolean drawn;

    private LegacySkyScale() {}

    // Frees the target when the last frame drew no scaled sky. A failure holds until the setting is back at 100 %.
    static void frameStart() {
        if (!drawn) release();
        drawn = false;
        if (!SkyScale.applies(percent())) failed = false;
    }

    private static int percent() {
        return Albedo.currentPolicy().skyScale();
    }

    // Draws a prepared sky at the scale of the settings into the bound main target, and returns false when it must draw at
    // full resolution.
    static boolean draw(LegacySharpSky.Prepared sky, int sphere, float brightness) {
        int percent = percent();
        if (failed || !SkyScale.applies(percent) || !OpenGlHelper.framebufferSupported || !MASK.ready() || !ENLARGE.ready()) return false;
        boolean gl30 = GLContext.getCapabilities().OpenGL30;
        VIEWPORT.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
        if (VIEWPORT.get(0) != 0 || VIEWPORT.get(1) != 0 || gl30 && !readsWhereItDraws()) return false;
        int largeWidth = VIEWPORT.get(2);
        int largeHeight = VIEWPORT.get(3);
        int width = SkyScale.size(largeWidth, percent);
        int height = SkyScale.size(largeHeight, percent);
        boolean masks = SkyScale.masks(percent);
        float[] sizes = SkyScale.block(width, height, largeWidth, largeHeight);
        if (!ensureTarget(width, height, largeWidth, largeHeight, masks, gl30)) return false;
        LegacyChromaTarget.withState(framebuffer, gl30, () -> {
            GL11.glViewport(0, 0, width, height);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glColorMask(true, true, true, true);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_ALWAYS);
            GL11.glDepthMask(true);
            GL11.glClearColor(0f, 0f, 0f, 0f);
            GL11.glClearDepth(1.0);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            if (masks) {
                GL20.glUseProgram(MASK.id());
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, mainDepth);
                MASK.draw(sizes);
            }
            LegacySharpSky.drawRaw(sky, sphere, brightness);
        });
        LegacySharpSky.addAtFarDepth(color, () -> {
            GL20.glUseProgram(ENLARGE.id());
            ENLARGE.draw(sizes);
        });
        drawn = true;
        DevMode.hookRan(LegacyHooks.SKY_SCALED);
        return true;
    }

    private static boolean readsWhereItDraws() {
        return GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) == GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
    }

    // Makes the target for these sizes when it has others, and copies the main depth of this frame for the mask.
    private static boolean ensureTarget(int width, int height, int largeWidth, int largeHeight, boolean masks, boolean gl30) {
        // The depth of a multisampled target (OptiFine antialiasing) has no single value for a pixel at an outline.
        if (GL11.glGetInteger(GL13.GL_SAMPLE_BUFFERS) != 0) return fail("the main target is multisampled");
        if (framebuffer != 0 && targetWidth == width && targetHeight == height && mainWidth == largeWidth && mainHeight == largeHeight
                && (mainDepth != 0) == masks) {
            if (masks) copyMainDepth(largeWidth, largeHeight);
            return true;
        }
        release();
        framebuffer = OpenGlHelper.glGenFramebuffers();
        int[] status = new int[1];
        LegacyGl.clearErrors();
        LegacyChromaTarget.withState(framebuffer, gl30, () -> {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            color = texture(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, GL11.GL_LINEAR, width, height);
            depth = texture(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST, width, height);
            if (masks) {
                mainDepth = texture(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST, largeWidth, largeHeight);
            }
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depth, 0);
            status[0] = OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER);
        });
        if (masks) copyMainDepth(largeWidth, largeHeight);
        int error = GL11.glGetError();
        if (status[0] != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE || error != GL11.GL_NO_ERROR) {
            return fail("status " + status[0] + ", error " + error);
        }
        targetWidth = width;
        targetHeight = height;
        mainWidth = largeWidth;
        mainHeight = largeHeight;
        return true;
    }

    private static void copyMainDepth(int width, int height) {
        LegacyGl.withTexture0(mainDepth, () -> GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height));
    }

    private static boolean fail(String reason) {
        release();
        failed = true;
        Albedo.get().platform().warn("Cannot make the target of the scaled sky (" + reason + "). The sky draws at full resolution.", null);
        return false;
    }

    private static int texture(int internalFormat, int format, int type, int filter, int width, int height) {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, type, (ByteBuffer) null);
        return texture;
    }

    private static void release() {
        if (framebuffer != 0) OpenGlHelper.glDeleteFramebuffers(framebuffer);
        if (color != 0) GlStateManager.deleteTexture(color);
        if (depth != 0) GlStateManager.deleteTexture(depth);
        if (mainDepth != 0) GlStateManager.deleteTexture(mainDepth);
        framebuffer = 0;
        color = 0;
        depth = 0;
        mainDepth = 0;
    }
}

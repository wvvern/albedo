package dev.albedo.modern;

//? if gl_fixed {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.albedo.core.Albedo;
import dev.albedo.core.DevMode;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyScale;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

// Draws the sharp sky into a target smaller than the main one and enlarges it onto the pixels that the world left empty, so
// that the outline of the world keeps the full resolution.
// Twin of legacy LegacySkyScale: a fix lands in both, with the steps in the same order.
final class FixedSkyScale {
    private static final class Program extends GlProgram {
        private int scale;
        private int image;
        private final String sampler;

        Program(String fragment, String sampler) {
            super(SkyLayerSteps.SCALED, fragment, "", FixedSharpSky.sharpDialect(), "scaled sky shader",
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
            FixedSharpSky.drawTriangles(WHOLE);
        }
    }

    // One triangle over the whole target, as x, y, z, u and v.
    private static final float[] WHOLE = {-1f, -1f, 0f, 0f, 0f, 3f, -1f, 0f, 0f, 0f, -1f, 3f, 0f, 0f, 0f};
    private static final Program MASK = new Program(SkyLayerSteps.MASK, "AlbedoDepth");
    private static final Program ENLARGE = new Program(SkyLayerSteps.SCALED, "AlbedoScaled");

    private static int color;
    private static int depth;
    private static int framebuffer;
    private static int targetWidth;
    private static int targetHeight;
    // The main depth that the target was checked with.
    private static int checkedDepth;
    private static boolean failed;
    private static boolean drawn;

    private FixedSkyScale() {}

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
    static boolean draw(FixedSharpSky.Prepared sky, int sphere, float brightness) {
        int percent = percent();
        if (failed || !SkyScale.applies(percent) || !MASK.ready() || !ENLARGE.ready()) return false;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int mainDepth = main.getDepthTextureId();
        if (mainDepth <= 0 || !GlState.drawsInto(main.frameBufferId, main.width, main.height)) return false;
        int width = SkyScale.size(main.width, percent);
        int height = SkyScale.size(main.height, percent);
        float[] sizes = SkyScale.block(width, height, main.width, main.height);
        if (!ensureTarget(width, height, mainDepth)) return false;
        FixedChromaPass.withState(framebuffer, GL.getCapabilities().OpenGL30, () -> {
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
            if (SkyScale.masks(percent)) {
                GL20.glUseProgram(MASK.id());
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, mainDepth);
                MASK.draw(sizes);
            }
            FixedSharpSky.drawRaw(sky, sphere, brightness);
        });
        GlState saved = GlState.ofFixedDraw();
        GlStateManager._glUseProgram(ENLARGE.id());
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(color);
        FixedSharpSky.addAtFarDepth();
        ENLARGE.draw(sizes);
        saved.restore();
        drawn = true;
        DevMode.hookRan(ModernHooks.SKY_SCALED);
        return true;
    }

    private static boolean ensureTarget(int width, int height, int mainDepth) {
        if (framebuffer != 0 && targetWidth == width && targetHeight == height && checkedDepth == mainDepth) return true;
        release();
        framebuffer = GlStateManager.glGenFramebuffers();
        int[] result = new int[2];
        FixedChromaPass.withState(framebuffer, GL.getCapabilities().OpenGL30, () -> {
            GlState.clearErrors();
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            // A main depth that is not a plain 2D texture makes a GL error here.
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, mainDepth);
            color = texture(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, GL11.GL_LINEAR, width, height);
            depth = texture(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST, width, height);
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depth, 0);
            result[0] = GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            result[1] = GL11.glGetError();
        });
        if (result[0] != GL30.GL_FRAMEBUFFER_COMPLETE || result[1] != GL11.GL_NO_ERROR) {
            return fail("status " + result[0] + ", error " + result[1]);
        }
        targetWidth = width;
        targetHeight = height;
        checkedDepth = mainDepth;
        return true;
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
        if (framebuffer != 0) GlStateManager._glDeleteFramebuffers(framebuffer);
        if (color != 0) GlStateManager._deleteTexture(color);
        if (depth != 0) GlStateManager._deleteTexture(depth);
        framebuffer = 0;
        color = 0;
        depth = 0;
    }
}
*///?}

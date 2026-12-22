package dev.albedo.modern;

//? if gl_sky {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.albedo.core.Albedo;
import dev.albedo.core.DevMode;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyScale;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
//? if >=1.21.5 {
import com.mojang.blaze3d.opengl.GlStateManager;
//?} else {
/^import com.mojang.blaze3d.platform.GlStateManager;
^///?}

import java.nio.ByteBuffer;

// Draws the sharp sky into a target smaller than the main one and enlarges it onto the pixels that the world left empty, so
// that the outline of the world keeps the full resolution.
final class GlSkyScale {
    private static final class Program extends GlProgram {
        int scale;
        int image;
        private final String sampler;

        Program(String fragment, String sampler) {
            super(SkyLayerSteps.SCALED, fragment, "", ShaderSource.Dialect.UNIFORMS_150, "scaled sky shader",
                    "The sky draws at full resolution.");
            this.sampler = sampler;
        }

        @Override
        void linked() {
            scale = uniform("SkyScale");
            image = uniform(sampler);
        }

        // Draws the whole target with the program and a texture on unit 0.
        void draw(GlMesh mesh, float[] sizes, int texture) {
            GlStateManager._glUseProgram(id());
            GL20.glUniform4fv(scale, sizes);
            GL20.glUniform1i(image, 0);
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(texture);
            // The shader makes its three corners from the vertex number, so any mesh serves as the vertex array.
            mesh.draw(0, 3);
        }
    }

    private static final Program MASK = new Program(SkyLayerSteps.MASK, "AlbedoDepth");
    private static final Program ENLARGE = new Program(SkyLayerSteps.SCALED, "AlbedoScaled");
    private static final float[] BLACK = {0f, 0f, 0f, 0f};
    private static final float[] FAR = {1f};

    private static int color;
    private static int depth;
    private static int framebuffer;
    private static int targetWidth;
    private static int targetHeight;
    // The main depth that the target was checked with.
    private static int checkedDepth;
    private static boolean failed;
    private static boolean drawn;

    private GlSkyScale() {}

    // Frees the target when the last frame drew no scaled sky. A failure holds until the setting is back at 100 %.
    static void frameStart() {
        if (!drawn) release();
        drawn = false;
        if (!SkyScale.applies(percent())) failed = false;
    }

    private static int percent() {
        return Albedo.currentPolicy().skyScale();
    }

    // Draws the sky of the call at the scale of the settings into the bound main target, and returns false when it must draw at
    // full resolution.
    static boolean draw(GlMesh sphere, Runnable sky) {
        int percent = percent();
        if (failed || !SkyScale.applies(percent) || !MASK.ready() || !ENLARGE.ready()) return false;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        //? if >=1.21.5 {
        if (main.getDepthTexture() == null) return false;
        int mainDepth = DeviceApi.glId(main.getDepthTexture());
        //?} else {
        /^int mainDepth = main.getDepthTextureId();
        if (mainDepth <= 0 || !GlState.drawsInto(main.frameBufferId, main.width, main.height)) return false;
        ^///?}
        int width = SkyScale.size(main.width, percent);
        int height = SkyScale.size(main.height, percent);
        float[] sizes = SkyScale.block(width, height, main.width, main.height);
        GlState saved = GlState.ofAll();
        try {
            if (!ensureTarget(width, height, mainDepth)) return false;
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
            GlStateManager._viewport(0, 0, width, height);
            GlStateManager._disableScissorTest();
            GlStateManager._disableBlend();
            GlStateManager._disableCull();
            GlStateManager._colorMask(true, true, true, true);
            GlStateManager._enableDepthTest();
            GlStateManager._depthFunc(GL11.GL_ALWAYS);
            GlStateManager._depthMask(true);
            GL30.glClearBufferfv(GL11.GL_COLOR, 0, BLACK);
            GL30.glClearBufferfv(GL11.GL_DEPTH, 0, FAR);
            if (SkyScale.masks(percent)) MASK.draw(sphere, sizes, mainDepth);
            sky.run();
        } finally {
            saved.restore();
        }
        saved = GlState.ofDraw();
        GlSharpSky.addAtFarDepth();
        ENLARGE.draw(sphere, sizes, color);
        saved.restore();
        drawn = true;
        DevMode.hookRan(ModernHooks.SKY_SCALED);
        return true;
    }

    private static boolean ensureTarget(int width, int height, int mainDepth) {
        if (framebuffer != 0 && targetWidth == width && targetHeight == height && checkedDepth == mainDepth) return true;
        release();
        GlState.clearErrors();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        // A main depth that is not a plain 2D texture makes a GL error here.
        GlStateManager._bindTexture(mainDepth);
        color = texture(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, GL11.GL_LINEAR, width, height);
        depth = texture(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, GL11.GL_NEAREST, width, height);
        framebuffer = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depth, 0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        int error = GL11.glGetError();
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE || error != GL11.GL_NO_ERROR) {
            return fail("status " + status + ", error " + error);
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
        int texture = GlStateManager._genTexture();
        GlStateManager._bindTexture(texture);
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

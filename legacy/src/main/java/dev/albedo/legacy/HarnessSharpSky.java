package dev.albedo.legacy;

import dev.albedo.core.dev.GlReadback;
import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.SkyDone;
import dev.albedo.core.sky.SkyShaderCache;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/** The harness draws of the sky shader of {@link LegacySharpSky} into an image of their own; the twin of the modern HarnessFixedSharpSky. */
final class HarnessSharpSky {
    private static final SkyShaderCache<LegacySharpSky.Program> EQUIRECT = new SkyShaderCache<LegacySharpSky.Program>(SkyShaderCache.SIZE,
            steps -> new LegacySharpSky.Program(Harness.SkyDraw.CLASSIC_SHADER, steps), LegacySharpSky.Program::close);

    private HarnessSharpSky() {}

    /** {@link dev.albedo.core.dev.HarnessHost#drawSharpSky}, which returns false when the shader cannot compile. */
    static boolean draw(Harness.SkyDraw d, SkyDone done) {
        LegacySharpSky.Program equirect = EQUIRECT.get(d.sky.program().shaderSteps());
        if (!equirect.ready() || !OpenGlHelper.framebufferSupported) return false;
        Offscreen target = new Offscreen(d.width, d.height);
        int texture = LegacySharpSky.uploadTerms(d.sky);
        GlStateManager.disableBlend();
        GlStateManager.disableDepth();
        GlStateManager.disableCull();
        GlStateManager.disableAlpha();
        equirect.use(new LegacySharpSky.Block().set(d.block), texture, 1f);
        long nanos = timedDraws(d);
        GL20.glUseProgram(0);
        IntBuffer pixels = target.readBgra();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.enableDepth();
        target.close();
        GlStateManager.deleteTexture(texture);
        int[] argb = GlReadback.argbTopDown(pixels, d.width, d.height);
        done.accept(argb, nanos);
        return true;
    }

    /** Draws the quad of a view {@code repeat} times and gives the GPU time of one draw, or -1 when the GPU has no timer query. */
    private static long timedDraws(Harness.SkyDraw d) {
        HarnessGpuTimer timer = new HarnessGpuTimer();
        timer.begin();
        for (int i = 0; i < d.repeat; i++) Game.drawTriangles(d.quad());
        timer.end();
        long nanos = HarnessGpuTimer.supported() ? timer.waitNanos() / d.repeat : -1;
        timer.close();
        return nanos;
    }

    /** A color texture and a framebuffer of this size, the twin of the target in the modern HarnessFixedSharpSky. */
    private static final class Offscreen {
        private final int width;
        private final int height;
        private final int framebufferBefore;
        private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
        private final int color;
        private final int target;

        /** Saves the bound framebuffer and the viewport, then binds a new target of this size with the full viewport. */
        Offscreen(int width, int height) {
            this.width = width;
            this.height = height;
            framebufferBefore = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
            GL11.glGetInteger(GL11.GL_VIEWPORT, viewport);
            // A framebuffer of its own, because a Framebuffer of the game binds nothing while OptiFine Fast Render is on.
            color = GlStateManager.generateTexture();
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
            GlStateManager.bindTexture(color);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            target = OpenGlHelper.glGenFramebuffers();
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target);
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
            GL11.glViewport(0, 0, width, height);
        }

        /** The pixels of the target as GL_BGRA and GL_UNSIGNED_INT_8_8_8_8_REV, from the bottom row up. */
        IntBuffer readBgra() {
            IntBuffer pixels = BufferUtils.createIntBuffer(width * height);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glReadPixels(0, 0, width, height, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
            return pixels;
        }

        /** Binds the saved framebuffer and viewport again and deletes the target. */
        void close() {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebufferBefore);
            GL11.glViewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
            OpenGlHelper.glDeleteFramebuffers(target);
            GlStateManager.deleteTexture(color);
        }
    }
}

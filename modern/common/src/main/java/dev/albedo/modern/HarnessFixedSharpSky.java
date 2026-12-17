package dev.albedo.modern;

//? if gl_fixed {
/*import com.mojang.blaze3d.platform.GlStateManager;
import dev.albedo.core.dev.GlReadback;
import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.SkyDone;
import dev.albedo.core.sky.SkyShaderCache;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

// The harness draws of the sky shader of FixedSharpSky into an image of their own; the twin of the legacy HarnessSharpSky.
final class HarnessFixedSharpSky {
    private static final SkyShaderCache<FixedSharpSky.Program> EQUIRECT = new SkyShaderCache<FixedSharpSky.Program>(SkyShaderCache.SIZE,
            steps -> new FixedSharpSky.Program(Harness.SkyDraw.CLASSIC_SHADER, steps), FixedSharpSky.Program::close);

    private HarnessFixedSharpSky() {}

    // HarnessHost.drawSharpSky, which returns false when the shader cannot compile.
    static boolean draw(Harness.SkyDraw d, SkyDone done) {
        if (!GL.getCapabilities().OpenGL30) return false;
        FixedSharpSky.Program equirect = EQUIRECT.get(d.sky.program().shaderSteps());
        if (!equirect.ready()) return false;
        GlState saved = GlState.ofFixedDraw();
        int framebufferBefore = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        IntBuffer viewport = BufferUtils.createIntBuffer(16);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        Offscreen target = new Offscreen(d.width, d.height);
        int texture = FixedSharpSky.uploadTerms(d.sky);
        GlStateManager._disableBlend();
        GlStateManager._disableDepthTest();
        GlStateManager._disableCull();
        GlStateManager._disableAlphaTest();
        equirect.use(new FixedSharpSky.Block().set(d.block), texture, 1f);
        long nanos = HarnessGlTimeQuery.timeEach(d.repeat, () -> FixedSharpSky.drawTriangles(d.quad()));
        int[] argb = readArgb(d.width, d.height);
        if (alpha) GlStateManager._enableAlphaTest();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebufferBefore);
        GL11.glViewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
        target.close();
        GlStateManager._deleteTexture(texture);
        saved.restore();
        done.accept(argb, nanos);
        return true;
    }

    // A framebuffer of its own with a color texture of this size, bound with its viewport, so that the render target of the game
    // stays as it is.
    private static final class Offscreen {
        private final int color = GlStateManager._genTexture();
        private final int framebuffer;

        Offscreen(int width, int height) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(color);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            framebuffer = GlStateManager.glGenFramebuffers();
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
            GL11.glViewport(0, 0, width, height);
        }

        void close() {
            GlStateManager._glDeleteFramebuffers(framebuffer);
            GlStateManager._deleteTexture(color);
        }
    }

    // The opaque pixels of the bound framebuffer from the top row down, as ARGB.
    private static int[] readArgb(int width, int height) {
        IntBuffer pixels = BufferUtils.createIntBuffer(width * height);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
        GL11.glReadPixels(0, 0, width, height, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        return GlReadback.argbTopDown(pixels, width, height);
    }
}
*///?}

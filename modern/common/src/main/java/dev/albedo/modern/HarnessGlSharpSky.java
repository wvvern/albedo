package dev.albedo.modern;

//? if gl_sky {
/*import dev.albedo.core.dev.GlReadback;
import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.SkyDone;
import dev.albedo.core.sky.SkyShaderCache;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
//? if >=1.21.5 {
import com.mojang.blaze3d.opengl.GlStateManager;
//?} else {
/^import com.mojang.blaze3d.platform.GlStateManager;
^///?}

import java.nio.ByteBuffer;

// The harness draws of the sky shader of GlSharpSky into an image of their own, which put back each GL state that they change.
final class HarnessGlSharpSky {
    private static final SkyShaderCache<GlSharpSky.Program> EQUIRECT = new SkyShaderCache<GlSharpSky.Program>(SkyShaderCache.SIZE,
            steps -> new GlSharpSky.Program(Harness.SkyDraw.CLASSIC_SHADER, Harness.SkyDraw.CLASSIC_SHADER, steps), GlSharpSky.Program::close);

    private HarnessGlSharpSky() {}

    // HarnessHost.drawSharpSky, which returns false when the shader cannot compile.
    static boolean draw(Harness.SkyDraw d, SkyDone done) {
        GlSharpSky.Program equirect = EQUIRECT.get(d.sky.program().shaderSteps());
        if (!equirect.ready()) return false;
        GlState saved = GlState.ofAll();
        int texture = GlSharpSky.uploadTerms(d.sky);
        GlMesh quad = new GlMesh(d.quad());
        int color = colorTexture(d.width, d.height);
        int framebuffer = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
        GlStateManager._viewport(0, 0, d.width, d.height);
        GlStateManager._disableBlend();
        GlStateManager._disableDepthTest();
        GlStateManager._disableCull();
        equirect.use(new GlSharpSky.Block().set(d.block), texture, 1f);
        long nanos = HarnessGlTimeQuery.timeEach(d.repeat, quad::draw);
        int[] argb = readPixels(d.width, d.height);
        saved.restore();
        GlStateManager._glDeleteFramebuffers(framebuffer);
        GlStateManager._deleteTexture(color);
        GlStateManager._deleteTexture(texture);
        quad.close();
        done.accept(argb, nanos);
        return true;
    }

    // A new texture on unit 0 for the color of a framebuffer of this size.
    private static int colorTexture(int width, int height) {
        int texture = GlStateManager._genTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(texture);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        return texture;
    }

    // The opaque pixels of the bound framebuffer from the top row down, as ARGB.
    private static int[] readPixels(int width, int height) {
        ByteBuffer bytes = MemoryUtil.memAlloc(width * height * 4);
        try {
            // The game can leave a row length and skips for its own reads.
            GlStateManager._pixelStore(GL11.GL_PACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_SKIP_PIXELS, 0);
            GlStateManager._pixelStore(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bytes);
            return GlReadback.argbTopDown(bytes, width, height);
        } finally {
            MemoryUtil.memFree(bytes);
        }
    }
}
*///?}

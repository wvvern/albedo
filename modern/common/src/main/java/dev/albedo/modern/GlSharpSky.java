package dev.albedo.modern;

//? if gl_sky {
/*import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.sky.SkyBakePlan;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.sky.SkyGpuBake;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyProgram;
import dev.albedo.core.sky.SkyShaderCache;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
//? if >=1.21.5 {
import com.mojang.blaze3d.opengl.GlStateManager;
//?} else {
/^import com.mojang.blaze3d.platform.GlStateManager;
^///?}

import java.nio.ByteBuffer;

// Draws the custom sky with the sky shader for each screen pixel through the raw GL, so that it is sharp at each
// resolution and field of view, and puts back each GL state that it changes.
final class GlSharpSky {
    private static final SkyProgram.Uniform[] UNIFORMS = SkyProgram.Uniform.values();

    static final class Block {
        final float[][] parts = new float[UNIFORMS.length][];

        Block() {
            for (SkyProgram.Uniform u : UNIFORMS) parts[u.ordinal()] = new float[u.length()];
        }

        Block set(float[] b) {
            for (SkyProgram.Uniform u : UNIFORMS) System.arraycopy(b, u.from(), parts[u.ordinal()], 0, u.length());
            return this;
        }
    }

    // A GL program from the classic sky shaders, and the places of its uniforms.
    static final class Program extends GlProgram {
        final int[] parts = new int[UNIFORMS.length];
        int terms;
        int modelView;
        int projection;
        int color;

        Program(String vertex, String fragment, String steps) {
            super(vertex, fragment, steps, ShaderSource.Dialect.UNIFORMS_150, "sharp sky shader", "The sky draws from the baked image.");
        }

        @Override
        void linked() {
            for (SkyProgram.Uniform u : UNIFORMS) parts[u.ordinal()] = uniform(u.glslName());
            terms = uniform("AlbedoTerms");
            modelView = uniform("ModelViewMat");
            projection = uniform("ProjMat");
            color = uniform("ColorModulator");
        }

        // Puts the program in use with the numbers of a sky, its term texture on unit 0 and a brightness.
        void use(Block block, int termTexture, float brightness) {
            GlStateManager._glUseProgram(id());
            for (int i = 0; i < parts.length; i++) GL20.glUniform4fv(parts[i], block.parts[i]);
            GL20.glUniform4f(color, brightness, brightness, brightness, 1f);
            GL20.glUniform1i(terms, 0);
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(termTexture);
        }

        // Puts the program in use with only the transforms of the sky sphere.
        void use(float[] modelViewMatrix, float[] projectionMatrix) {
            GlStateManager._glUseProgram(id());
            GL20.glUniformMatrix4fv(modelView, false, modelViewMatrix);
            GL20.glUniformMatrix4fv(projection, false, projectionMatrix);
        }
    }

    // The programs of each sky that came recently.
    private static final SkyShaderCache<Program> SHARP = new SkyShaderCache<Program>(SkyShaderCache.SIZE,
            steps -> new Program(SkyLayerSteps.SHARP, SkyLayerSteps.SHARP, steps), Program::close);
    private static final SkyShaderCache<Program> EQUIRECT = new SkyShaderCache<Program>(SkyShaderCache.SIZE,
            steps -> new Program(SkyLayerSteps.EQUIRECT, SkyLayerSteps.EQUIRECT, steps), Program::close);
    // Black on the sky sphere at the far depth.
    private static final Program BLACK = new Program(SkyLayerSteps.SHARP, SkyLayerSteps.BLACK, "");

    private static final Block BLOCK = new Block();
    private static int termTexture;
    private static long termsSerial = -1;
    // The program of the image of the last prepare, or null when the baked texture must draw it.
    private static Program ready;
    private static final SkyGpuBake BAKE = new SkyGpuBake();
    private static int bakedTexture;
    private static int bakedFbo;
    private static GlMesh tileMesh;
    private static SkyBakePlan bakedPlan;

    private GlSharpSky() {}

    static Program equirect(SkyImage img) {
        return EQUIRECT.get(img.program().shaderSteps());
    }

    static void releaseIfInactive(SkyImage img) {
        if (BAKE.releaseIfInactive(img)) releaseBaked();
    }

    static boolean pending(SkyImage img) {
        return BAKE.pendingFor(img);
    }

    // Compiles the program, sends the term images of a new image to the GPU and takes the block of this frame, and returns true when the sky shader draws this image.
    static boolean prepare(SkyImage img) {
        Program sharp = img.drawsSharp() ? SHARP.get(img.sharpSteps()) : null;
        ready = sharp != null && sharp.ready() && BLACK.ready() ? sharp : null;
        if (ready == null) return false;
        if (termsSerial != img.bakedSerial()) {
            GlState saved = GlState.ofAll();
            ensureTerms(img);
            saved.restore();
        }
        BLOCK.set(img.program().at(SkyClock.longSeconds(), ModernSky.turn(img)));
        return true;
    }

    private static void ensureTerms(SkyImage img) {
        if (termsSerial == img.bakedSerial() && termTexture != 0) return;
        if (termTexture != 0) GlStateManager._deleteTexture(termTexture);
        termTexture = 0;
        termsSerial = -1;
        termTexture = uploadTerms(img);
        termsSerial = img.bakedSerial();
    }

    static int bakeStep(SkyImage img) {
        SkyGpuBake.Step step = BAKE.sync(img, GlState.maxTextureSize());
        if (step.kind == SkyGpuBake.Step.Kind.RELEASE) {
            releaseBaked();
            return 0;
        }
        if (step.kind != SkyGpuBake.Step.Kind.BAKE) return BAKE.readyFor(img) ? bakedTexture : 0;
        Program equirect = equirect(img);
        if (!equirect.ready()) return failBaked();
        SkyBakePlan plan = step.plan;
        boolean ok = false;
        GlState saved = GlState.ofAll();
        try {
            if (ensureBakedTarget(plan)) {
                ensureTerms(img);
                GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bakedFbo);
                GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, bakedTexture, 0);
                GlStateManager._viewport(0, 0, plan.width(), plan.height());
                GlStateManager._disableScissorTest();
                GlStateManager._disableBlend();
                GlStateManager._disableDepthTest();
                GlStateManager._disableCull();
                GlStateManager._colorMask(true, true, true, true);
                equirect.use(BLOCK.set(img.program().block()), termTexture, 1f);
                tileMesh.draw(step.firstVertex(), step.vertexCount());
                if (step.last) {
                    GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                    GlStateManager._activeTexture(GL13.GL_TEXTURE0);
                    GlStateManager._bindTexture(bakedTexture);
                    GlState.setSkyTextureParams(true);
                    GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                }
                ok = true;
            }
        } finally {
            saved.restore();
        }
        if (!ok) return failBaked();
        BAKE.advance(step.endTile);
        return BAKE.readyFor(img) ? bakedTexture : 0;
    }

    private static boolean ensureBakedTarget(SkyBakePlan plan) {
        if (bakedTexture != 0 && bakedFbo != 0 && tileMesh != null && plan.equals(bakedPlan)) return true;
        releaseBaked();
        GlState.clearErrors();
        bakedTexture = GlStateManager._genTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(bakedTexture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, plan.mipLevels() - 1);
        GlState.setSkyTextureParams(false);
        for (int level = 0; level < plan.mipLevels(); level++) {
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, plan.width() >> level, plan.height() >> level, 0, GL11.GL_RGBA,
                    GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
        if (GL11.glGetError() != GL11.GL_NO_ERROR) {
            releaseBaked();
            return false;
        }
        bakedFbo = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bakedFbo);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, bakedTexture, 0);
        if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            releaseBaked();
            return false;
        }
        tileMesh = new GlMesh(plan.tileVertices());
        bakedPlan = plan;
        return true;
    }

    private static int failBaked() {
        BAKE.fail();
        releaseBaked();
        return 0;
    }

    private static void releaseBaked() {
        if (bakedFbo != 0) GlStateManager._glDeleteFramebuffers(bakedFbo);
        if (bakedTexture != 0) GlStateManager._deleteTexture(bakedTexture);
        if (tileMesh != null) tileMesh.close();
        bakedFbo = 0;
        bakedTexture = 0;
        tileMesh = null;
        bakedPlan = null;
    }

    // Adds the image of the last prepare on the sphere to a black frame, only where the depth is still the far depth of the clear; the matrices are in column order.
    static void draw(GlMesh sphere, float[] modelView, float[] projection, float brightness) {
        GlState saved = GlState.ofDraw();
        ready.use(BLOCK, termTexture, brightness);
        ready.use(modelView, projection);
        addAtFarDepth();
        sphere.draw();
        saved.restore();
    }

    // The state of a draw at the far depth that adds its color, only where the depth is still the far depth of the clear.
    static void addAtFarDepth() {
        GlStateManager._enableDepthTest();
        GlStateManager._depthFunc(GL11.GL_LEQUAL);
        GlStateManager._depthMask(false);
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._enableBlend();
        GlStateManager._blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager._disableCull();
    }

    // The sharp sky adds its color to the frame, so this draws black below it on the sphere at the far depth with no blend,
    // only on the pixels that still have the far depth of the clear.
    static void drawBlack(GlMesh sphere, float[] modelView, float[] projection) {
        GlState saved = GlState.ofDraw();
        BLACK.use(modelView, projection);
        GlStateManager._enableDepthTest();
        GlStateManager._depthFunc(GL11.GL_LEQUAL);
        GlStateManager._depthMask(false);
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._disableBlend();
        GlStateManager._disableCull();
        sphere.draw();
        saved.restore();
    }

    // A new half float texture on unit 0 with the term images of a sky one under the other, or one texel of 0 when the sky has no terms.
    static int uploadTerms(SkyImage img) {
        int texture = GlStateManager._genTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(texture);
        GlState.setSkyTextureParams(false);
        GlTerms.texImage(img);
        return texture;
    }
}
*///?}

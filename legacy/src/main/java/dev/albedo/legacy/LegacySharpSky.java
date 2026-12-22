package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.sky.SkyBakePlan;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.sky.SkyGpuBake;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyProgram;
import dev.albedo.core.sky.SkyShaderCache;
import dev.albedo.core.sky.SkyTurn;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

final class LegacySharpSky {
    private static final SkyProgram.Uniform[] UNIFORMS = SkyProgram.Uniform.values();

    static final class Block {
        final FloatBuffer[] parts = new FloatBuffer[UNIFORMS.length];

        Block() {
            for (SkyProgram.Uniform u : UNIFORMS) parts[u.ordinal()] = BufferUtils.createFloatBuffer(u.length());
        }

        Block set(float[] b) {
            for (SkyProgram.Uniform u : UNIFORMS) {
                FloatBuffer part = parts[u.ordinal()];
                part.clear();
                part.put(b, u.from(), u.length()).flip();
            }
            return this;
        }
    }

    static final class Program extends LegacyGlProgram {
        final int[] parts = new int[UNIFORMS.length];
        int terms;
        int color;

        Program(String name, String steps) {
            super(name, steps, dialect(), "sharp sky shader", "The sky draws from the baked image.");
            if (dialect() == null) Albedo.get().platform().info(ShaderSource.Dialect.NO_SHARP_DIALECT);
        }

        @Override
        void linked() {
            for (SkyProgram.Uniform u : UNIFORMS) parts[u.ordinal()] = uniform(u.glslName());
            terms = uniform("AlbedoTerms");
            color = uniform("ColorModulator");
        }

        void use(Block block, float brightness) {
            GL20.glUseProgram(id());
            for (int i = 0; i < parts.length; i++) GL20.glUniform4(parts[i], block.parts[i]);
            // GlStateManager.color has no effect on a program, so the brightness is a uniform.
            GL20.glUniform4f(color, brightness, brightness, brightness, 1f);
            GL20.glUniform1i(terms, 0);
        }
    }

    private static final SkyShaderCache<Program> SHARP = new SkyShaderCache<Program>(SkyShaderCache.SIZE,
            steps -> new Program(SkyLayerSteps.SHARP, steps), Program::close);
    private static final SkyShaderCache<Program> EQUIRECT = new SkyShaderCache<Program>(SkyShaderCache.SIZE,
            steps -> new Program(SkyLayerSteps.EQUIRECT, steps), Program::close);

    private static final int HALF_RGBA_BYTES = 8;
    private static final class TermTexture {
        private long serial = -1;
        private int id;

        int ensure(SkyImage img) {
            if (serial != img.bakedSerial()) {
                close();
                id = uploadTerms(img);
                serial = img.bakedSerial();
            }
            return id;
        }

        void close() {
            if (id != 0) GlStateManager.deleteTexture(id);
            id = 0;
            serial = -1;
        }
    }

    static final class Prepared {
        private final Program program;
        private final int terms;
        private final float[] block;

        private Prepared(Program program, int terms, float[] block) {
            this.program = program;
            this.terms = terms;
            this.block = block;
        }
    }

    private static final Block BLOCK = new Block();
    private static final TermTexture TERMS = new TermTexture();
    private static final SkyGpuBake BAKE = new SkyGpuBake();
    private static int bakedTexture;
    private static int bakedFbo;
    private static SkyBakePlan bakedPlan;

    private LegacySharpSky() {}

    static Program equirect(SkyImage img) {
        return EQUIRECT.get(img.program().shaderSteps());
    }

    static void releaseIfInactive(SkyImage img) {
        if (BAKE.releaseIfInactive(img)) releaseBaked();
    }

    static boolean pending(SkyImage img) {
        return BAKE.pendingFor(img);
    }

    static int bakeStep(SkyImage img) {
        SkyGpuBake.Step step = BAKE.sync(img, LegacyGl.maxTextureSize());
        if (step.kind == SkyGpuBake.Step.Kind.RELEASE) {
            releaseBaked();
            return 0;
        }
        if (step.kind != SkyGpuBake.Step.Kind.BAKE) return BAKE.readyFor(img) ? bakedTexture : 0;
        Program equirect = OpenGlHelper.framebufferSupported ? equirect(img) : null;
        boolean gl30 = GLContext.getCapabilities().OpenGL30;
        if (equirect == null || !equirect.ready() || !ensureBakedTarget(step.plan, gl30)) return failBaked();
        int terms = TERMS.ensure(img);
        SkyBakePlan plan = step.plan;
        LegacyChromaTarget.withState(bakedFbo, gl30, () -> {
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D,
                    bakedTexture, 0);
            GL11.glViewport(0, 0, plan.width(), plan.height());
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glColorMask(true, true, true, true);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, terms);
            equirect.use(BLOCK.set(img.program().block()), 1f);
            for (int t = step.startTile; t < step.endTile; t++) Game.drawTriangles(plan.tileQuad(t));
            if (step.last) {
                OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D,
                        0, 0);
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, bakedTexture);
                LegacyGl.setSkyTextureParams(true);
                LegacyGl.generateMipmap();
            }
        });
        BAKE.advance(step.endTile);
        return BAKE.readyFor(img) ? bakedTexture : 0;
    }

    private static boolean ensureBakedTarget(SkyBakePlan plan, boolean gl30) {
        if (bakedTexture != 0 && bakedFbo != 0 && plan.equals(bakedPlan)) return true;
        releaseBaked();
        bakedFbo = OpenGlHelper.glGenFramebuffers();
        boolean[] ok = new boolean[1];
        LegacyChromaTarget.withState(bakedFbo, gl30, () -> {
            LegacyGl.clearErrors();
            bakedTexture = GL11.glGenTextures();
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, bakedTexture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, plan.mipLevels() - 1);
            LegacyGl.setSkyTextureParams(false);
            for (int level = 0; level < plan.mipLevels(); level++) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, plan.width() >> level, plan.height() >> level, 0, GL11.GL_RGBA,
                        GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            }
            if (GL11.glGetError() != GL11.GL_NO_ERROR) return;
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D,
                    bakedTexture, 0);
            ok[0] = OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER) == OpenGlHelper.GL_FRAMEBUFFER_COMPLETE;
        });
        if (!ok[0]) {
            releaseBaked();
            return false;
        }
        bakedPlan = plan;
        return true;
    }

    private static int failBaked() {
        BAKE.fail();
        releaseBaked();
        return 0;
    }

    private static void releaseBaked() {
        if (bakedFbo != 0) OpenGlHelper.glDeleteFramebuffers(bakedFbo);
        if (bakedTexture != 0) GlStateManager.deleteTexture(bakedTexture);
        bakedFbo = 0;
        bakedTexture = 0;
        bakedPlan = null;
    }

    static ShaderSource.Dialect dialect() {
        ContextCapabilities caps = GLContext.getCapabilities();
        return ShaderSource.Dialect.sharp(caps.OpenGL30, caps.GL_EXT_gpu_shader4, caps.GL_ARB_texture_float,
                caps.GL_ARB_half_float_pixel);
    }

    static Prepared prepare(SkyImage img, SkyTurn turn) {
        Program sharp = img.drawsSharp() ? SHARP.get(img.sharpSteps()) : null;
        if (sharp == null || !sharp.ready()) return null;
        int terms = TERMS.ensure(img);
        return new Prepared(sharp, terms, img.program().at(SkyClock.longSeconds(), turn).clone());
    }

    static void draw(Prepared sky, int sphere, float brightness) {
        addAtFarDepth(sky.terms, () -> {
            sky.program.use(BLOCK.set(sky.block), brightness);
            GlStateManager.callList(sphere);
        });
    }

    // The draw into a framebuffer of the mod, where the caller keeps the state and has the depth test on with no cull.
    static void drawRaw(Prepared sky, int sphere, float brightness) {
        sky.program.use(BLOCK.set(sky.block), brightness);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, sky.terms);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GL11.glCallList(sphere);
    }

    // A draw at the far depth that adds its color, only where the depth is still the far depth of the clear.
    static void addAtFarDepth(int texture0, Runnable draw) {
        LegacyGl.withDrawState(texture0, () -> {
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(false);
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
            GlStateManager.disableCull();
            draw.run();
        });
    }

    static int uploadTerms(SkyImage img) {
        int width = img.termTextureWidth();
        int height = img.termTextureHeight();
        ByteBuffer bytes = BufferUtils.createByteBuffer(width * height * HALF_RGBA_BYTES);
        bytes.asShortBuffer().put(img.terms());
        int texture = GlStateManager.generateTexture();
        // Unit 1 holds the lightmap, so the terms go on unit 0.
        LegacyGl.withTexture0(texture, () -> {
            LegacyGl.setSkyTextureParams(false);
            LegacyGl.resetUnpack();
            // GL30 has the same numbers as ARB_texture_float and ARB_half_float_pixel.
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, width, height, 0, GL11.GL_RGBA, GL30.GL_HALF_FLOAT, bytes);
        });
        return texture;
    }
}

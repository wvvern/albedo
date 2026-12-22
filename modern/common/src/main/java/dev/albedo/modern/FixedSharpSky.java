package dev.albedo.modern;

//? if gl_fixed {
/*import com.mojang.blaze3d.platform.GlStateManager;
import dev.albedo.core.Albedo;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.sky.SkyBakePlan;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.sky.SkyGpuBake;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyProgram;
import dev.albedo.core.sky.SkyShaderCache;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLCapabilities;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

// Draws the custom sky with the sky shader for each screen pixel on the fixed function versions, so that it is sharp at each
// resolution and field of view, with a GL program of its own: GLSL 1.30 with OpenGL 3.0, else GLSL 1.20 with EXT_gpu_shader4,
// else the baked texture draws the sky; the twin of LegacySharpSky.
final class FixedSharpSky {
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

    // A GL program from the classic sky shaders, and the places of its uniforms.
    static final class Program extends GlProgram {
        final int[] parts = new int[UNIFORMS.length];
        int terms;
        int color;

        Program(String name, String steps) {
            super(name, name, steps, sharpDialect(), "sharp sky shader", "The sky draws from the baked image.");
        }

        @Override
        boolean supported() {
            if (dialect() != null) return true;
            Albedo.get().platform().info(ShaderSource.Dialect.NO_SHARP_DIALECT);
            return false;
        }

        @Override
        void linked() {
            for (SkyProgram.Uniform u : UNIFORMS) parts[u.ordinal()] = uniform(u.glslName());
            terms = uniform("AlbedoTerms");
            color = uniform("ColorModulator");
        }

        // Puts the program in use with the numbers of a sky, its term texture on unit 0 and a brightness.
        void use(Block block, int termTexture, float brightness) {
            GlStateManager._glUseProgram(id());
            bindUniforms(block, brightness);
            // Unit 1 holds the lightmap, so the terms go on unit 0.
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(termTexture);
        }

        void useRaw(Block block, int termTexture, float brightness) {
            GL20.glUseProgram(id());
            bindUniforms(block, brightness);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, termTexture);
        }

        private void bindUniforms(Block block, float brightness) {
            for (int i = 0; i < parts.length; i++) GL20.glUniform4fv(parts[i], block.parts[i]);
            // The current color has no effect on a program, so the brightness is a uniform.
            GL20.glUniform4f(color, brightness, brightness, brightness, 1f);
            GL20.glUniform1i(terms, 0);
        }
    }

    // The programs of each sky that came recently.
    private static final SkyShaderCache<Program> SHARP = new SkyShaderCache<Program>(SkyShaderCache.SIZE,
            steps -> new Program(SkyLayerSteps.SHARP, steps), Program::close);
    private static final SkyShaderCache<Program> EQUIRECT = new SkyShaderCache<Program>(SkyShaderCache.SIZE,
            steps -> new Program(SkyLayerSteps.EQUIRECT, steps), Program::close);

    // The term images of the last image on the GPU.
    private static final class TermTexture {
        private long serial = -1;
        private int id;

        // Sends the term images of a new image to the GPU, and returns the texture.
        int ensure(SkyImage img) {
            if (serial != img.bakedSerial()) {
                close();
                id = uploadTerms(img);
                serial = img.bakedSerial();
            }
            return id;
        }

        void close() {
            if (id != 0) GlStateManager._deleteTexture(id);
            id = 0;
            serial = -1;
        }
    }

    // The sky of one frame that the sky shader draws: the program, the term texture and the block.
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

    private FixedSharpSky() {}

    static Program equirect(SkyImage img) {
        return EQUIRECT.get(img.program().shaderSteps());
    }

    static boolean hasFramebuffer() {
        GLCapabilities caps = GL.getCapabilities();
        return caps.OpenGL30 || caps.GL_ARB_framebuffer_object || caps.GL_EXT_framebuffer_object;
    }

    static void releaseIfInactive(SkyImage img) {
        if (BAKE.releaseIfInactive(img)) releaseBaked();
    }

    static boolean pending(SkyImage img) {
        return BAKE.pendingFor(img);
    }

    static int bakeStep(SkyImage img) {
        SkyGpuBake.Step step = BAKE.sync(img, GlState.maxTextureSize());
        if (step.kind == SkyGpuBake.Step.Kind.RELEASE) {
            releaseBaked();
            return 0;
        }
        if (step.kind != SkyGpuBake.Step.Kind.BAKE) return BAKE.readyFor(img) ? bakedTexture : 0;
        Program equirect = hasFramebuffer() ? equirect(img) : null;
        GLCapabilities caps = GL.getCapabilities();
        if (equirect == null || !equirect.ready() || !ensureBakedTarget(step.plan, caps.OpenGL30)) return failBaked();
        int terms = TERMS.ensure(img);
        SkyBakePlan plan = step.plan;
        FixedChromaPass.withState(bakedFbo, caps.OpenGL30, () -> {
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, bakedTexture, 0);
            GL11.glViewport(0, 0, plan.width(), plan.height());
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glColorMask(true, true, true, true);
            equirect.useRaw(BLOCK.set(img.program().block()), terms, 1f);
            for (int t = step.startTile; t < step.endTile; t++) drawTriangles(plan.tileQuad(t));
            if (step.last) {
                GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, bakedTexture);
                GlState.setSkyTextureParams(true);
                generateMipmap(caps);
            }
        });
        BAKE.advance(step.endTile);
        return BAKE.readyFor(img) ? bakedTexture : 0;
    }

    private static void generateMipmap(GLCapabilities caps) {
        if (caps.OpenGL30) GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        else if (caps.GL_ARB_framebuffer_object) ARBFramebufferObject.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        else if (caps.GL_EXT_framebuffer_object) EXTFramebufferObject.glGenerateMipmapEXT(GL11.GL_TEXTURE_2D);
    }

    private static boolean ensureBakedTarget(SkyBakePlan plan, boolean gl30) {
        if (bakedTexture != 0 && bakedFbo != 0 && plan.equals(bakedPlan)) return true;
        releaseBaked();
        bakedFbo = GlStateManager.glGenFramebuffers();
        boolean[] ok = new boolean[1];
        FixedChromaPass.withState(bakedFbo, gl30, () -> {
            GlState.clearErrors();
            bakedTexture = GL11.glGenTextures();
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, bakedTexture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, plan.mipLevels() - 1);
            GlState.setSkyTextureParams(false);
            for (int level = 0; level < plan.mipLevels(); level++) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, plan.width() >> level, plan.height() >> level, 0, GL11.GL_RGBA,
                        GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            }
            if (GL11.glGetError() != GL11.GL_NO_ERROR) return;
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, bakedTexture, 0);
            ok[0] = GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE;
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
        if (bakedFbo != 0) GlStateManager._glDeleteFramebuffers(bakedFbo);
        if (bakedTexture != 0) GlStateManager._deleteTexture(bakedTexture);
        bakedFbo = 0;
        bakedTexture = 0;
        bakedPlan = null;
    }

    // The GLSL dialect that the GPU can compile, or null when it has none with unsigned integers and half float textures.
    static ShaderSource.Dialect sharpDialect() {
        GLCapabilities caps = GL.getCapabilities();
        return ShaderSource.Dialect.sharp(caps.OpenGL30, caps.GL_EXT_gpu_shader4, caps.GL_ARB_texture_float, caps.GL_ARB_half_float_pixel);
    }

    // Compiles the program, sends the term images of a new image to the GPU and takes the block of this frame, in a sky with
    // this turn, and returns the sky for draw, or null when the baked texture must draw this image.
    static Prepared prepare(SkyImage img, dev.albedo.core.sky.SkyTurn turn) {
        Program sharp = img.drawsSharp() ? SHARP.get(img.sharpSteps()) : null;
        if (sharp == null || !sharp.ready()) return null;
        int terms = TERMS.ensure(img);
        return new Prepared(sharp, terms, img.program().at(SkyClock.longSeconds(), turn).clone());
    }

    // Adds a prepared sky on the sphere display list to a black frame, only where the depth is still the far depth of the
    // clear, and puts back the state that it changed.
    static void draw(Prepared sky, int sphere, float brightness) {
        GlState saved = GlState.ofFixedDraw();
        sky.program.use(BLOCK.set(sky.block), sky.terms, brightness);
        addAtFarDepth();
        GL11.glCallList(sphere);
        saved.restore();
    }

    // The draw into a framebuffer of the mod, where the caller keeps the state and has the depth test on with no cull.
    static void drawRaw(Prepared sky, int sphere, float brightness) {
        sky.program.useRaw(BLOCK.set(sky.block), sky.terms, brightness);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GL11.glCallList(sphere);
    }

    // The state of a draw at the far depth that adds its color, only where the depth is still the far depth of the clear.
    static void addAtFarDepth() {
        GlStateManager._enableDepthTest();
        GlStateManager._depthFunc(GL11.GL_LEQUAL);
        GlStateManager._depthMask(false);
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._enableBlend();
        GlStateManager._blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager._disableCull();
    }

    // A new half float texture with the term images of a sky one under the other, or one texel of 0 when the sky has no terms.
    static int uploadTerms(SkyImage img) {
        int texture = GlStateManager._genTexture();
        // Unit 1 holds the lightmap, so the terms go on unit 0.
        int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(texture);
        GlState.setSkyTextureParams(false);
        GlTerms.texImage(img);
        GlStateManager._bindTexture(previous);
        GlStateManager._activeTexture(active);
        return texture;
    }

    // Draws triangles of 5 floats for each vertex (x, y, z, u, v) in immediate mode, which a display list can hold.
    static void drawTriangles(float[] v) {
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i = 0; i < v.length; i += 5) {
            GL11.glTexCoord2f(v[i + 3], v[i + 4]);
            GL11.glVertex3f(v[i], v[i + 1], v[i + 2]);
        }
        GL11.glEnd();
    }
}
*///?}

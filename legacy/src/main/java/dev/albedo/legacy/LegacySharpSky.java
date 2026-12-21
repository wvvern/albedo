package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyProgram;
import dev.albedo.core.sky.SkyShaderCache;
import dev.albedo.core.sky.SkyTurn;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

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

    private static final int HALF_RGBA_BYTES = 8;
    private static final class TermTexture {
        private long serial = -1;
        private int id;

        int ensure(SkyImage img) {
            if (serial != img.serial()) {
                close();
                id = uploadTerms(img);
                serial = img.serial();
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
    private static final IntBuffer COLOR_MASK = BufferUtils.createIntBuffer(16);

    private LegacySharpSky() {}

    private static ShaderSource.Dialect dialect() {
        ContextCapabilities caps = GLContext.getCapabilities();
        ShaderSource.Dialect dialect = ShaderSource.Dialect.sharp(caps.OpenGL30, caps.GL_EXT_gpu_shader4, caps.GL_ARB_texture_float,
                caps.GL_ARB_half_float_pixel);
        if (dialect == null) Albedo.get().platform().info(ShaderSource.Dialect.NO_SHARP_DIALECT);
        return dialect;
    }

    static Prepared prepare(SkyImage img, SkyTurn turn) {
        Program sharp = img.drawsSharp() ? SHARP.get(img.sharpSteps()) : null;
        if (sharp == null || !sharp.ready()) return null;
        int terms = TERMS.ensure(img);
        return new Prepared(sharp, terms, img.program().at(SkyClock.longSeconds(), turn).clone());
    }

    static void draw(Prepared sky, int sphere, float brightness) {
        int programBefore = LegacyGl.currentProgram();
        boolean depthBefore = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        int depthFuncBefore = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean depthMaskBefore = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        COLOR_MASK.clear();
        GL11.glGetInteger(GL11.GL_COLOR_WRITEMASK, COLOR_MASK);
        boolean maskR = COLOR_MASK.get(0) != 0, maskG = COLOR_MASK.get(1) != 0, maskB = COLOR_MASK.get(2) != 0, maskA = COLOR_MASK.get(3) != 0;
        boolean blendBefore = GL11.glIsEnabled(GL11.GL_BLEND);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        boolean cullBefore = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        LegacyGl.withTexture0(sky.terms, () -> {
            try {
                sky.program.use(BLOCK.set(sky.block), brightness);
                GlStateManager.enableDepth();
                GlStateManager.depthFunc(GL11.GL_LEQUAL);
                GlStateManager.depthMask(false);
                GlStateManager.colorMask(true, true, true, true);
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
                GlStateManager.disableCull();
                GlStateManager.callList(sphere);
            } finally {
                if (cullBefore) GlStateManager.enableCull();
                else GlStateManager.disableCull();
                GlStateManager.tryBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
                if (blendBefore) GlStateManager.enableBlend();
                else GlStateManager.disableBlend();
                GlStateManager.colorMask(maskR, maskG, maskB, maskA);
                GlStateManager.depthMask(depthMaskBefore);
                GlStateManager.depthFunc(depthFuncBefore);
                if (depthBefore) GlStateManager.enableDepth();
                else GlStateManager.disableDepth();
                LegacyGl.restoreProgram(programBefore);
            }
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
            LegacyGl.setSkyTextureParams();
            LegacyGl.resetUnpack();
            // GL30 has the same numbers as ARB_texture_float and ARB_half_float_pixel.
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, width, height, 0, GL11.GL_RGBA, GL30.GL_HALF_FLOAT, bytes);
        });
        return texture;
    }
}

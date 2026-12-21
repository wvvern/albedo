package dev.albedo.modern;

//? if gl_chroma {
/*import dev.albedo.core.config.Chroma;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.texture.ChromaTexels;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
//? if >=1.21.5 {
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.textures.GpuTexture;
//?} else {
/^import com.mojang.blaze3d.platform.GlStateManager;
^///?}

import java.nio.ByteBuffer;

// The Chroma pass through the raw GL: its own GL program draws into each mip level of an atlas through a framebuffer, and
// puts back each GL state that it changes; the GPU device before 1.21.11 has no render pass into a mip level above 0.
final class GlChromaPass implements ChromaBackend {
    // The program of the pass, with the pristine copy on unit 0, the Chroma texels on unit 1, two framebuffers for the
    // copies, the second also for the draws, and an empty vertex array for the triangle.
    private static final class Program extends GlProgram {
        int turns;
        int level;
        int readFbo;
        int drawFbo;
        int vertexArray;

        Program() {
            super(ShaderSource.CHROMA, ShaderSource.CHROMA, "", ShaderSource.Dialect.UNIFORMS_150, "Chroma shader", "Chroma is off.");
        }

        @Override
        void linked() {
            turns = uniform("ChromaTurns");
            level = uniform("ChromaLevel");
            int previous = GlState.program();
            GlStateManager._glUseProgram(id());
            GL20.glUniform1i(uniform("AlbedoPristine"), 0);
            GL20.glUniform1i(uniform("AlbedoTexels"), 1);
            GlStateManager._glUseProgram(previous);
            readFbo = GlStateManager.glGenFramebuffers();
            drawFbo = GlStateManager.glGenFramebuffers();
            vertexArray = GlStateManager._glGenVertexArrays();
        }
    }

    private static final Program PROGRAM = new Program();

    @Override
    public ShaderState compile() {
        return PROGRAM.ready() ? ShaderState.READY : ShaderState.FAILED;
    }

    @Override
    public ChromaFrames.Size size(TextureAtlas atlas) {
        int id = glId(atlas);
        if (id == 0) return null;
        ChromaFrames.Size size = sizeOf(id);
        return size.present() ? size : null;
    }

    // The width, height and number of mip levels of the GL texture of an atlas.
    private static ChromaFrames.Size sizeOf(int texture) {
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (previous != texture) GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        try {
            int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            int levels = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL) + 1;
            return ChromaFrames.Size.clamped(width, height, levels);
        } finally {
            if (previous != texture) GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        }
    }

    // The GL name of the texture of an atlas, or 0 while a reload has not made its GPU texture.
    private static int glId(TextureAtlas atlas) {
        //? if >=1.21.5 {
        GpuTexture texture;
        try {
            texture = atlas.getTexture();
        } catch (IllegalStateException e) {
            return 0;
        }
        return texture.isClosed() ? 0 : DeviceApi.glId(texture);
        //?} else {
        /^return atlas.getId();
        ^///?}
    }

    @Override
    public ChromaBackend.Target create(TextureAtlas atlas, ChromaFrames.Size size) {
        return new Target(glId(atlas), size);
    }

    private static final class Target implements ChromaBackend.Target {
        private final int live;
        private final ChromaFrames.Size size;
        private final int pristine;
        private final int texels;
        private final int[] widths;
        private final int[] heights;
        private final ByteBuffer turnBytes = MemoryUtil.memAlloc(Chroma.TURN_FLOATS * 4);

        Target(int live, ChromaFrames.Size size) {
            this.live = live;
            this.size = size;
            widths = new int[size.levels];
            heights = new int[size.levels];
            for (int level = 0; level < size.levels; level++) {
                widths[level] = ChromaTexels.levelSize(size.width, level);
                heights[level] = ChromaTexels.levelSize(size.height, level);
            }
            GlState saved = GlState.ofAll();
            try {
                pristine = texture();
                texels = texture();
                try {
                    withLiveMipFilter(this::verifyComplete);
                } catch (RuntimeException e) {
                    close();
                    throw e;
                }
            } finally {
                saved.restore();
            }
        }

        // A mipmap-complete texture with the mip levels of the atlas.
        private int texture() {
            int texture = GlStateManager._genTexture();
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(texture);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST_MIPMAP_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, widths.length - 1);
            for (int level = 0; level < widths.length; level++) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, widths[level], heights[level], 0, GL11.GL_RGBA,
                        GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            }
            return texture;
        }

        @Override
        public boolean sameTexture(TextureAtlas atlas) {
            // A reload or a change of the mip levels gives the atlas new storage under the same GL name.
            return glId(atlas) == live && size.equals(sizeOf(live));
        }

        @Override
        public void texels(ChromaTexels.Level[] levels) {
            GlState saved = GlState.ofAll();
            try {
                GlStateManager._activeTexture(GL13.GL_TEXTURE0);
                GlStateManager._bindTexture(texels);
                GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
                GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
                GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
                GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
                for (int level = 0; level < widths.length; level++) {
                    ByteBuffer bytes = MemoryUtil.memAlloc(widths[level] * heights[level] * 4);
                    try {
                        ChromaTexels.rgba(levels[level].texels, bytes);
                        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, level, 0, 0, widths[level], heights[level], GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bytes);
                    } finally {
                        MemoryUtil.memFree(bytes);
                    }
                }
            } finally {
                saved.restore();
            }
        }

        @Override
        public void recolor(float[] turns) {
            withLiveMips(() -> {
                GlStateManager._disableBlend();
                GlStateManager._disableDepthTest();
                GlStateManager._disableScissorTest();
                GlStateManager._disableCull();
                GlStateManager._colorMask(true, true, true, true);
                GlStateManager._glUseProgram(PROGRAM.id());
                turnBytes.clear();
                turnBytes.asFloatBuffer().put(turns);
                GL20.nglUniform4fv(PROGRAM.turns, Chroma.TURN_FLOATS / 4, MemoryUtil.memAddress(turnBytes));
                GlStateManager._glBindVertexArray(PROGRAM.vertexArray);
                GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, PROGRAM.drawFbo);
                GlStateManager._activeTexture(GL13.GL_TEXTURE0);
                GlStateManager._bindTexture(pristine);
                GlStateManager._activeTexture(GL13.GL_TEXTURE1);
                GlStateManager._bindTexture(texels);
                try {
                    for (int level = 0; level < widths.length; level++) {
                        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, live, level);
                        GlStateManager._viewport(0, 0, widths[level], heights[level]);
                        GL20.glUniform1i(PROGRAM.level, level);
                        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
                    }
                } finally {
                    GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                }
            });
        }

        private void withLiveMips(Runnable work) {
            GlState saved = GlState.ofAll();
            try {
                withLiveMipFilter(work);
            } finally {
                saved.restore();
            }
        }

        private void withLiveMipFilter(Runnable work) {
            if (widths.length <= 1) {
                work.run();
                return;
            }
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GlStateManager._bindTexture(live);
            int filter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER);
            if (filter != GL11.GL_NEAREST && filter != GL11.GL_LINEAR) {
                work.run();
                return;
            }
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST_MIPMAP_NEAREST);
            try {
                work.run();
            } finally {
                GlStateManager._activeTexture(GL13.GL_TEXTURE0);
                GlStateManager._bindTexture(live);
                GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
            }
        }

        private void verifyComplete() {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, PROGRAM.drawFbo);
            try {
                for (int texture : new int[]{live, pristine}) {
                    for (int level = 0; level < widths.length; level++) {
                        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                                GL11.GL_TEXTURE_2D, texture, level);
                        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
                        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                            throw new IllegalStateException("Chroma framebuffer incomplete at mip " + level + ": 0x"
                                    + Integer.toHexString(status));
                        }
                    }
                }
            } finally {
                GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
            }
        }

        @Override
        public void keep() {
            copyAll(live, pristine);
        }

        @Override
        public void restore() {
            copyAll(pristine, live);
        }

        private void copyAll(int from, int to) {
            withLiveMips(() -> {
                GlStateManager._disableScissorTest();
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, PROGRAM.readFbo);
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, PROGRAM.drawFbo);
                try {
                    for (int level = 0; level < widths.length; level++) {
                        int w = widths[level], h = heights[level];
                        GlStateManager._glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                                GL11.GL_TEXTURE_2D, from, level);
                        GlStateManager._glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                                GL11.GL_TEXTURE_2D, to, level);
                        GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
                    }
                } finally {
                    GlStateManager._glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                    GlStateManager._glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                }
            });
        }

        @Override
        public long bytes() {
            long out = 0;
            for (int level = 0; level < widths.length; level++) out += ChromaTexels.levelBytes(widths[level], heights[level]);
            return out;
        }

        @Override
        public void close() {
            GlStateManager._deleteTexture(pristine);
            GlStateManager._deleteTexture(texels);
            MemoryUtil.memFree(turnBytes);
        }
    }
}
*///?}

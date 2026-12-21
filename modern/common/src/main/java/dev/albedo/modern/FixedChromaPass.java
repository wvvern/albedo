package dev.albedo.modern;

//? if gl_fixed {
/*import com.mojang.blaze3d.platform.GlStateManager;
import dev.albedo.core.Albedo;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.texture.ChromaTexels;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLCapabilities;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

// Fixed-function twin of LegacyChromaTarget: keep withState, sizeOf, copyAll, and verifyComplete in sync.
final class FixedChromaPass implements ChromaBackend {
    private static final class Program extends GlProgram {
        int turns;
        int size;
        int level;

        Program() {
            super(ShaderSource.CHROMA, ShaderSource.CHROMA, "", ShaderSource.Dialect.chroma(GL.getCapabilities().OpenGL30),
                    "Chroma shader", "Disabling GPU chroma.");
        }

        @Override
        boolean supported() {
            GLCapabilities caps = GL.getCapabilities();
            if (caps.OpenGL20 && (caps.OpenGL30 || caps.GL_ARB_framebuffer_object || caps.GL_EXT_framebuffer_object)) return true;
            Albedo.get().platform().warn("OpenGL 2.0 or framebuffers unavailable; disabling GPU chroma", null);
            return false;
        }

        @Override
        void linked() {
            gl30 = GL.getCapabilities().OpenGL30;
            drawFramebuffer = GlStateManager.glGenFramebuffers();
            turns = uniform("ChromaTurns");
            size = uniform("ChromaSize");
            level = uniform("ChromaLevel");
            int pristineUniform = uniform("AlbedoPristine");
            int texelsUniform = uniform("AlbedoTexels");
            withState(() -> {
                GL20.glUseProgram(id());
                GL20.glUniform1i(pristineUniform, 0);
                GL20.glUniform1i(texelsUniform, 1);
            });
        }
    }

    private static final class CopyProgram extends GlProgram {
        int size;
        int level;

        CopyProgram() {
            super(ShaderSource.CHROMA, ShaderSource.CHROMA_COPY, "", ShaderSource.Dialect.chroma(GL.getCapabilities().OpenGL30),
                    "Chroma copy shader", "Disabling GPU chroma.");
        }

        @Override
        void linked() {
            size = uniform("ChromaSize");
            level = uniform("ChromaLevel");
            int sourceUniform = uniform("AlbedoSource");
            withState(() -> {
                GL20.glUseProgram(id());
                GL20.glUniform1i(sourceUniform, 0);
            });
        }
    }

    private static Program program;
    private static CopyProgram copy;
    private static boolean gl30;
    private static int drawFramebuffer;
    private static final FloatBuffer TURNS = BufferUtils.createFloatBuffer(Chroma.TURN_FLOATS);

    @Override
    public ShaderState compile() {
        if (program == null) program = new Program();
        if (!program.ready()) return ShaderState.FAILED;
        if (copy == null) copy = new CopyProgram();
        return copy.ready() ? ShaderState.READY : ShaderState.FAILED;
    }

    // Restores units 0 and 1, active unit, framebuffers, and program explicitly because some drivers pop only the active unit.
    private static void withState(Runnable work) {
        withState(drawFramebuffer, gl30, work);
    }

    static void withState(int framebuffer, boolean useGl30, Runnable work) {
        int drawBefore = GL11.glGetInteger(useGl30 ? GL30.GL_DRAW_FRAMEBUFFER_BINDING : GL30.GL_FRAMEBUFFER_BINDING);
        int readBefore = useGl30 ? GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) : drawBefore;
        int programBefore = GlState.program();
        int unitBefore = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int texture0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int texture1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(unitBefore);
        // The attribute stack keeps the draw and read buffers of the bound framebuffer, and GL_BACK of the window is not valid
        // for the framebuffer of the pass, so the push and the pop use it.
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            work.run();
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
            GL11.glPopAttrib();
            if (useGl30 && readBefore != drawBefore) {
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawBefore);
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readBefore);
            } else {
                GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, drawBefore);
            }
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture1);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture0);
            GL13.glActiveTexture(unitBefore);
            GL20.glUseProgram(programBefore);
        }
    }

    @Override
    public ChromaFrames.Size size(TextureAtlas atlas) {
        ChromaFrames.Size size = sizeOf(atlas.getId());
        return size.present() ? size : null;
    }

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

    @Override
    public ChromaBackend.Target create(TextureAtlas atlas, ChromaFrames.Size size) {
        return new Target(atlas.getId(), size);
    }

    private static final class Target implements ChromaBackend.Target {
        private final int live;
        private final ChromaFrames.Size size;
        private final int[] widths;
        private final int[] heights;
        private final int pristine;
        private final int texels;

        Target(int live, ChromaFrames.Size size) {
            this.live = live;
            this.size = size;
            widths = new int[size.levels];
            heights = new int[size.levels];
            for (int level = 0; level < size.levels; level++) {
                widths[level] = ChromaTexels.levelSize(size.width, level);
                heights[level] = ChromaTexels.levelSize(size.height, level);
            }
            pristine = texture();
            texels = texture();
            try {
                verifyComplete();
            } catch (RuntimeException e) {
                close();
                throw e;
            }
        }

        private int texture() {
            int[] out = new int[1];
            withState(() -> {
                out[0] = GL11.glGenTextures();
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, out[0]);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST_MIPMAP_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, widths.length - 1);
                for (int level = 0; level < widths.length; level++) {
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, widths[level], heights[level], 0, GL11.GL_RGBA,
                            GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
                }
            });
            return out[0];
        }

        @Override
        public boolean sameTexture(TextureAtlas atlas) {
            // A reload or a change of the mip levels gives the atlas new storage under the same GL name.
            return atlas.getId() == live && size.equals(sizeOf(live));
        }

        @Override
        public void texels(ChromaTexels.Level[] levels) {
            withState(() -> {
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texels);
                GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
                for (int level = 0; level < widths.length; level++) {
                    ByteBuffer bytes = BufferUtils.createByteBuffer(levels[level].texels.length * 4);
                    ChromaTexels.rgba(levels[level].texels, bytes);
                    GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, level, 0, 0, widths[level], heights[level], GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bytes);
                }
            });
        }

        @Override
        public void keep() {
            copyAll(live, pristine);
        }

        @Override
        public void recolor(float[] turns) {
            withLiveMips(() -> {
                preparePass();
                GL20.glUseProgram(program.id());
                TURNS.clear();
                TURNS.put(turns).flip();
                GL20.glUniform4fv(program.turns, TURNS);
                GL13.glActiveTexture(GL13.GL_TEXTURE1);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texels);
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, pristine);
                drawLevels(live, program.level, program.size, true);
            });
        }

        private static void levelRange(int unit, int base, int max) {
            GL13.glActiveTexture(unit);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, base);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, max);
        }

        private void withLiveMips(Runnable work) {
            withState(() -> {
                if (widths.length <= 1) {
                    work.run();
                    return;
                }
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, live);
                int filter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER);
                if (filter != GL11.GL_NEAREST && filter != GL11.GL_LINEAR) {
                    work.run();
                    return;
                }
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST_MIPMAP_NEAREST);
                try {
                    work.run();
                } finally {
                    GL13.glActiveTexture(GL13.GL_TEXTURE0);
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, live);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
                }
            });
        }

        private void verifyComplete() {
            withLiveMips(() -> {
                try {
                    for (int texture : new int[]{live, pristine}) {
                        for (int level = 0; level < widths.length; level++) {
                            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                                    GL11.GL_TEXTURE_2D, texture, level);
                            int status = GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
                            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                                throw new IllegalStateException("Chroma framebuffer incomplete at mip " + level + ": 0x"
                                        + Integer.toHexString(status));
                            }
                        }
                    }
                } finally {
                    GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                }
            });
        }

        @Override
        public void restore() {
            copyAll(pristine, live);
        }

        // Samples through a fragment shader because Intel Windows OpenGL drivers return zero on non-sampling copies of mip > 0.
        private void copyAll(int from, int to) {
            withLiveMips(() -> {
                preparePass();
                GL20.glUseProgram(copy.id());
                GL13.glActiveTexture(GL13.GL_TEXTURE0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, from);
                drawLevels(to, copy.level, copy.size, false);
            });
        }

        private void drawLevels(int target, int levelUniform, int sizeUniform, boolean twoUnits) {
            boolean byLevel = levelUniform >= 0;
            int baseBefore = 0;
            int maxBefore = 0;
            if (!byLevel && widths.length > 1) {
                baseBefore = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL);
                maxBefore = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL);
            }
            try {
                for (int level = 0; level < widths.length; level++) {
                    GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, target, level);
                    GL11.glViewport(0, 0, widths[level], heights[level]);
                    if (byLevel) {
                        GL20.glUniform1i(levelUniform, level);
                    } else {
                        GL20.glUniform2f(sizeUniform, widths[level], heights[level]);
                        if (widths.length > 1) {
                            if (twoUnits) levelRange(GL13.GL_TEXTURE1, level, level);
                            levelRange(GL13.GL_TEXTURE0, level, level);
                        }
                    }
                    fullscreenTriangle();
                }
            } finally {
                GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                if (!byLevel && widths.length > 1) {
                    if (twoUnits) levelRange(GL13.GL_TEXTURE1, 0, widths.length - 1);
                    levelRange(GL13.GL_TEXTURE0, baseBefore, maxBefore);
                }
            }
        }

        private static void preparePass() {
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glColorMask(true, true, true, true);
        }

        private static void fullscreenTriangle() {
            GL11.glBegin(GL11.GL_TRIANGLES);
            GL11.glVertex2f(-1, -1);
            GL11.glVertex2f(3, -1);
            GL11.glVertex2f(-1, 3);
            GL11.glEnd();
        }

        @Override
        public long bytes() {
            long out = 0;
            for (int level = 0; level < widths.length; level++) out += ChromaTexels.levelBytes(widths[level], heights[level]);
            return out;
        }

        @Override
        public void close() {
            GL11.glDeleteTextures(pristine);
            GL11.glDeleteTextures(texels);
        }
    }
}
*///?}

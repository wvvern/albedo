package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.texture.ChromaTexels;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureMap;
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

final class LegacyChromaTarget implements ChromaFrames.Target<AbstractTexture> {
    static final class Program extends LegacyGlProgram {
        private int turnsUniform;
        private int sizeUniform;
        private int levelUniform;
        private int drawFramebuffer;
        private int readFramebuffer;
        private boolean gl30;

        Program() {
            super(ShaderSource.CHROMA, "", dialect(), "Chroma shader", "Disabling GPU chroma.");
        }

        @Override
        void linked() {
            gl30 = GLContext.getCapabilities().OpenGL30;
            drawFramebuffer = OpenGlHelper.glGenFramebuffers();
            readFramebuffer = gl30 ? OpenGlHelper.glGenFramebuffers() : 0;
            turnsUniform = uniform("ChromaTurns");
            sizeUniform = uniform("ChromaSize");
            levelUniform = uniform("ChromaLevel");
            int pristineUniform = uniform("AlbedoPristine");
            int texelsUniform = uniform("AlbedoTexels");
            withState(drawFramebuffer, gl30, () -> {
                GL20.glUseProgram(id());
                GL20.glUniform1i(pristineUniform, 0);
                GL20.glUniform1i(texelsUniform, 1);
            });
        }

        private static ShaderSource.Dialect dialect() {
            ContextCapabilities caps = GLContext.getCapabilities();
            if (!caps.OpenGL20 || !OpenGlHelper.framebufferSupported) {
                Albedo.get().platform().warn("OpenGL 2.0 or framebuffers unavailable; disabling GPU chroma", null);
                return null;
            }
            return ShaderSource.Dialect.chroma(caps.OpenGL30);
        }
    }

    private static final FloatBuffer TURNS = BufferUtils.createFloatBuffer(Chroma.TURN_FLOATS);

    private final int live;
    private final ChromaFrames.Size size;
    private final Program program;
    private final int pristine;
    private final int texels;

    LegacyChromaTarget(Program program, int live, ChromaFrames.Size size) {
        this.program = program;
        this.live = live;
        this.size = size;
        this.pristine = texture();
        this.texels = texture();
        try {
            verifyComplete();
        } catch (RuntimeException e) {
            close();
            throw e;
        }
    }

    @Override
    public boolean sameTexture(AbstractTexture texture) {
        return texture.getGlTextureId() == live && size.equals(sizeOf(texture));
    }

    @Override
    public void texels(ChromaTexels.Level[] levels) {
        withState(() -> {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texels);
            LegacyGl.resetUnpack();
            for (int level = 0; level < size.levels; level++) {
                ByteBuffer bytes = BufferUtils.createByteBuffer(levels[level].texels.length * 4);
                ChromaTexels.rgba(levels[level].texels, bytes);
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, level, 0, 0, width(level), height(level), GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bytes);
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
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glColorMask(true, true, true, true);
            GL20.glUseProgram(program.id());
            TURNS.clear();
            TURNS.put(turns).flip();
            GL20.glUniform4(program.turnsUniform, TURNS);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texels);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, pristine);
            boolean byLevel = program.levelUniform >= 0;
            try {
                for (int level = 0; level < size.levels; level++) {
                    OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                            GL11.GL_TEXTURE_2D, live, level);
                    GL11.glViewport(0, 0, width(level), height(level));
                    if (byLevel) {
                        GL20.glUniform1i(program.levelUniform, level);
                    } else {
                        GL20.glUniform2f(program.sizeUniform, width(level), height(level));
                        if (size.levels > 1) {
                            levelRange(GL13.GL_TEXTURE1, level, level);
                            levelRange(GL13.GL_TEXTURE0, level, level);
                        }
                    }
                    GL11.glBegin(GL11.GL_TRIANGLES);
                    GL11.glVertex2f(-1, -1);
                    GL11.glVertex2f(3, -1);
                    GL11.glVertex2f(-1, 3);
                    GL11.glEnd();
                }
            } finally {
                OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                        GL11.GL_TEXTURE_2D, 0, 0);
                if (!byLevel && size.levels > 1) {
                    levelRange(GL13.GL_TEXTURE1, 0, size.levels - 1);
                    levelRange(GL13.GL_TEXTURE0, 0, size.levels - 1);
                }
            }
        });
    }

    @Override
    public void restore() {
        copyAll(pristine, live);
    }

    private void copyAll(int from, int to) {
        withLiveMips(() -> {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (program.gl30) {
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, program.readFramebuffer);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, program.drawFramebuffer);
                try {
                    for (int level = 0; level < size.levels; level++) {
                        int w = width(level), h = height(level);
                        GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, from, level);
                        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, to, level);
                        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
                    }
                } finally {
                    GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                    GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
                }
                return;
            }
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, to);
            try {
                for (int level = 0; level < size.levels; level++) {
                    OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                            GL11.GL_TEXTURE_2D, from, level);
                    GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, level, 0, 0, 0, 0, width(level), height(level));
                }
            } finally {
                OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                        GL11.GL_TEXTURE_2D, 0, 0);
            }
        });
    }

    @Override
    public long bytes() {
        long out = 0;
        for (int level = 0; level < size.levels; level++) out += ChromaTexels.levelBytes(width(level), height(level));
        return out;
    }

    @Override
    public void close() {
        GL11.glDeleteTextures(pristine);
        GL11.glDeleteTextures(texels);
    }

    private static void levelRange(int unit, int base, int max) {
        GL13.glActiveTexture(unit);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, base);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, max);
    }

    private void withState(Runnable work) {
        withState(program.drawFramebuffer, program.gl30, work);
    }

    private void withLiveMips(Runnable work) {
        withState(() -> {
            if (size.levels <= 1) {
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
                    for (int level = 0; level < size.levels; level++) {
                        OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                                GL11.GL_TEXTURE_2D, texture, level);
                        int status = OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER);
                        if (status != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE) {
                            throw new IllegalStateException("Chroma framebuffer incomplete at mip " + level + ": 0x" + Integer.toHexString(status));
                        }
                    }
                }
            } finally {
                OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                        GL11.GL_TEXTURE_2D, 0, 0);
            }
        });
    }

    private int texture() {
        int[] out = new int[1];
        withState(() -> {
            int id = GL11.glGenTextures();
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST_MIPMAP_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, size.levels - 1);
            for (int level = 0; level < size.levels; level++) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, width(level), height(level), 0, GL11.GL_RGBA,
                        GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            }
            out[0] = id;
        });
        return out[0];
    }

    private int width(int level) {
        return ChromaTexels.levelSize(size.width, level);
    }

    private int height(int level) {
        return ChromaTexels.levelSize(size.height, level);
    }

    static void withState(int framebuffer, boolean gl30, Runnable work) {
        int drawBefore = GL11.glGetInteger(gl30 ? GL30.GL_DRAW_FRAMEBUFFER_BINDING : GL30.GL_FRAMEBUFFER_BINDING);
        int readBefore = gl30 ? GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) : drawBefore;
        int programBefore = LegacyGl.currentProgram();
        int unitBefore = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int texture0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int texture1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(unitBefore);
        // The attribute stack keeps the draw and read buffers of the bound framebuffer, and GL_BACK of the window (OptiFine
        // Fast Render draws with no framebuffer) is not valid for the framebuffer of the pass, so the push and the pop use it.
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            work.run();
        } finally {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
            GL11.glPopAttrib();
            if (gl30 && readBefore != drawBefore) {
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawBefore);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readBefore);
            } else {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, drawBefore);
            }
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture1);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture0);
            GL13.glActiveTexture(unitBefore);
            LegacyGl.restoreProgram(programBefore);
        }
    }

    static ChromaFrames.Size sizeOf(AbstractTexture texture) {
        int id = texture.getGlTextureId();
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (previous != id) GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        try {
            int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            int levels = texture instanceof TextureMap ? GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL) + 1 : 1;
            return ChromaFrames.Size.clamped(width, height, levels);
        } finally {
            if (previous != id) GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        }
    }
}

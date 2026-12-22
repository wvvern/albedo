package dev.albedo.modern;

//? if device_sky {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyProgram;
import dev.albedo.core.sky.SkyTurn;
import org.lwjgl.system.MemoryUtil;
//? if device_chroma {
import dev.albedo.core.shader.ShaderSource;
//?}
//? if >=26.2 {
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.systems.CommandEncoder;
//?} else {
/^import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.textures.TextureFormat;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
^///?}

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

// Draws the custom sky with the sky shader for each screen pixel from 1.21.6 to 26.2, so that it is sharp at each resolution and
// field of view, from pipelines that the game compiles from the complete shader text of the mod.
final class PrecompiledSharpSky {
    // The term images of a sky as one half float texture with the images one under the other.
    static final class Terms implements AutoCloseable {
        final GpuTexture texture;
        final GpuTextureView view;

        private Terms(GpuTexture texture, GpuTextureView view) {
            this.texture = texture;
            this.view = view;
        }

        // Sends the term images of a sky to a new texture, which has one texel of 0 when the sky has no terms.
        static Terms upload(SkyImage img, String label) {
            int width = img.termTextureWidth(), height = img.termTextureHeight();
            //? if >=26.2 {
            GpuTexture texture = RenderSystem.getDevice().createTexture(() -> label,
                    GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST, GpuFormat.RGBA16_FLOAT, width, height, 1, 1);
            ByteBuffer bytes = MemoryUtil.memCalloc(width * height * HALF_RGBA_BYTES);
            try {
                bytes.asShortBuffer().put(img.terms());
                CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
                GpuBufferSlice staging = encoder.transientMemory().uploadStaging(bytes, 1L, GpuBuffer.USAGE_COPY_SRC);
                encoder.copyBufferToTexture(staging, 0, 0, width, height, texture, 0, 0, width, height, 0, 0);
            } finally {
                MemoryUtil.memFree(bytes);
            }
            //?} else {
            /^GpuTexture texture = RenderSystem.getDevice().createTexture(() -> label,
                    GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST, TextureFormat.RGBA8, width, height, 1, 1);
            // The game before 26.2 has no half float format, so the GL uploads the level directly in half floats.
            int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
            int unpackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
            int rowLength = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
            int skipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
            int skipPixels = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
            int alignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            try {
                GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
                GlStateManager._bindTexture(DeviceApi.glId(texture));
                GlTerms.texImage(img);
            } finally {
                GlStateManager._bindTexture(previous);
                GlStateManager._activeTexture(active);
                GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
                GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, rowLength);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, skipRows);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, skipPixels);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, alignment);
            }
            ^///?}
            return new Terms(texture, RenderSystem.getDevice().createTextureView(texture));
        }

        // Binds the texture to the sampler of the sky shader, with linear filters, and with wrap only around the sky.
        void bind(RenderPass pass) {
            DeviceApi.bindSky(pass, "AlbedoTerms", view);
        }

        @Override
        public void close() {
            view.close();
            texture.close();
        }
    }

    // The number of pipelines, which gives each pipeline its own name.
    static int pipelines;

    // The pipeline of each sky by its layer steps, which keeps its id and its compiled program, because the device frees a compiled
    // pipeline only when a resource reload empties its whole cache, so a sky that comes back compiles nothing.
    private static final Map<String, Precompiled> SHARP = new HashMap<String, Precompiled>();
    private static final Map<String, Precompiled> EQUIRECT = new HashMap<String, Precompiled>();

    // Black on the sphere with no blend where the depth is still the far depth of the clear, which resets only the sky of this level view.
    private static final Precompiled BLACK = pipeline(pipelines++, SkyLayerSteps.BLACK, "");
    //? if device_chroma {
    private static final Precompiled MIP = new Precompiled(DeviceApi.triangles(DeviceApi.sampler(
            DeviceApi.colorOnly(RenderPipeline.builder()), "AlbedoSource")
            .withLocation(ModIds.id("pipeline/sky_mip"))
            .withVertexShader(ModIds.id(ShaderSource.CHROMA))
            .withFragmentShader(ModIds.id(SkyLayerSteps.MIP))
            .withCull(false), null).build(), ShaderSource.CHROMA, SkyLayerSteps.MIP, "", "sky mip shader",
            "The sky draws from the baked image.");
    //?}

    static final DeviceSkyScale SCALE = new DeviceSkyScale(new DeviceSkyScale.Backend() {
        private final Precompiled mask = fullPipeline("pipeline/sky_mask", SkyLayerSteps.MASK, "AlbedoDepth", false, true);
        private final Precompiled enlarge = fullPipeline("pipeline/sky_scaled", SkyLayerSteps.SCALED, "AlbedoScaled", true, false);

        @Override
        public boolean ready() {
            return mask.ready() && enlarge.ready();
        }

        @Override
        public void mask(RenderPass pass) {
            pass.setPipeline(mask.pipeline);
        }

        @Override
        public void enlarge(RenderPass pass) {
            pass.setPipeline(enlarge.pipeline);
        }
    });

    // The bytes of the block of a frame for writeFrame, which the write copies at once, so one buffer serves all frames.
    private static final ByteBuffer FRAME_BYTES = MemoryUtil.memAlloc(SkyProgram.FLOATS * 4);
    //? if >=26.2 {
    // The bytes of one RGBA texel of half floats.
    private static final int HALF_RGBA_BYTES = 8;
    //?}
    private static GpuBuffer block;
    private static Terms terms;
    private static long blockSerial = -1;
    private static long termsSerial = -1;
    // The pipeline of the image of the last prepare, or null when the baked texture must draw it.
    private static Precompiled ready;
    private static final DeviceSkyBake BAKE = new DeviceSkyBake(new DeviceSkyBake.Backend() {
        @Override
        public ShaderState ready(SkyImage img) {
            return equirect(img).ready() && mipsReady() ? ShaderState.READY : ShaderState.FAILED;
        }

        @Override
        public void ensureTerms(SkyImage img) {
            PrecompiledSharpSky.ensureTerms(img);
        }

        @Override
        public void bindPass(RenderPass pass, SkyImage img) {
            pass.setPipeline(equirect(img).pipeline);
            terms.bind(pass);
        }

        //? if device_chroma {
        @Override
        public void mip(RenderPass pass) {
            pass.setPipeline(MIP.pipeline);
        }

        @Override
        public void copy(RenderPass pass) {
            pass.setPipeline(PrecompiledChromaPass.COPY_SHADER.pipeline);
        }
        //?}
    });

    private PrecompiledSharpSky() {}

    static Precompiled equirect(SkyImage img) {
        return EQUIRECT.computeIfAbsent(img.program().shaderSteps(),
                steps -> pipeline(DeviceApi.colorOnly(RenderPipeline.builder()), pipelines++,
                        SkyLayerSteps.EQUIRECT, SkyLayerSteps.EQUIRECT, steps));
    }

    static void releaseIfInactive(SkyImage img) {
        BAKE.releaseIfInactive(img);
    }

    static boolean pending(SkyImage img) {
        return BAKE.pending(img);
    }

    static GpuTextureView bakeStep(SkyImage img) {
        return BAKE.step(img);
    }

    private static boolean mipsReady() {
        //? if device_chroma {
        return MIP.ready() && PrecompiledChromaPass.COPY_SHADER.ready();
        //?} else {
        /^return true;
        ^///?}
    }

    // The pipeline number n of the sky sphere with a fragment shader file, with the transform blocks, which adds its color to a black
    // frame only where the depth is still the far depth of the clear.
    private static Precompiled pipeline(int n, String fragment, String steps) {
        boolean black = fragment.equals(SkyLayerSteps.BLACK);
        RenderPipeline.Builder b = DeviceApi.transformBlocks(DeviceApi.state(RenderPipeline.builder(), !black, true));
        return pipeline(b, n, SkyLayerSteps.SHARP, fragment, steps);
    }

    // The pipeline number n of a sky shader file and its fragment shader file from a builder with its state, with the term sampler
    // when the shader reads it; the game keeps a compiled shader by its id, so the fragment shader of each sky gets its own id: the
    // name of its file and n.
    static Precompiled pipeline(RenderPipeline.Builder state, int n, String name, String fragment, String steps) {
        boolean black = fragment.equals(SkyLayerSteps.BLACK);
        RenderPipeline.Builder b = state;
        // The GL game warns about a sampler that the program does not use, but Vulkan needs each sampler that the shader text declares.
        if (!black && (SkyLayerSteps.readsTerms(steps) || !DeviceApi.isGl())) b = DeviceApi.sampler(b, "AlbedoTerms");
        if (!black) b = DeviceApi.uniformBlock(b, "AlbedoSky");
        RenderPipeline pipeline = DeviceApi.triangles(b.withLocation(ModIds.id("pipeline/" + fragment.replace('/', '_') + "_" + n))
                .withVertexShader(ModIds.id(name))
                .withFragmentShader(ModIds.id(fragment + "/" + n))
                .withCull(false), DefaultVertexFormat.POSITION_TEX).build();
        return new Precompiled(pipeline, name, fragment, steps, "sharp sky shader", "The sky draws from the baked image.");
    }

    // A pipeline that fills the whole target from one texture, where the far depth of the target passes.
    private static Precompiled fullPipeline(String location, String fragment, String sampler, boolean additive, boolean writesDepth) {
        RenderPipeline.Builder b = DeviceApi.state(RenderPipeline.builder(), additive, true, writesDepth);
        return new Precompiled(DeviceApi.triangles(DeviceApi.uniformBlock(DeviceApi.sampler(b, sampler), "AlbedoScale")
                .withLocation(ModIds.id(location))
                .withVertexShader(ModIds.id(SkyLayerSteps.SCALED))
                .withFragmentShader(ModIds.id(fragment))
                .withCull(false), null).build(), SkyLayerSteps.SCALED, fragment, "", "scaled sky shader",
                "The sky draws at full resolution.");
    }

    // Compiles the pipeline and sends the numbers and the term images of a new image to the GPU, before the sky pass opens, and returns true when the sky shader draws this image.
    static boolean prepare(SkyImage img) {
        Precompiled sharp = img.drawsSharp() ? SHARP.computeIfAbsent(img.sharpSteps(),
                steps -> pipeline(pipelines++, SkyLayerSteps.SHARP, steps)) : null;
        ready = sharp != null && sharp.ready() && BLACK.ready() ? sharp : null;
        if (ready == null) return false;
        ensureTerms(img);
        if (blockSerial != img.serial()) {
            if (block != null) block.close();
            block = null;
            blockSerial = -1;
            block = DeviceApi.uniformBuffer("Albedo sky block", img.program().block());
            blockSerial = img.serial();
        }
        SkyTurn turn = ModernSky.turn(img);
        if (img.program().moves() || !turn.still()) writeFrame(block, img.program().at(SkyClock.longSeconds(), turn));
        return true;
    }

    private static void ensureTerms(SkyImage img) {
        if (termsSerial == img.bakedSerial() && terms != null) return;
        if (terms != null) terms.close();
        terms = null;
        termsSerial = -1;
        terms = Terms.upload(img, "Albedo sky terms");
        termsSerial = img.bakedSerial();
    }

    // Writes the block of a frame, with the time of the layers that move and the turn of the sky, outside a render pass.
    private static void writeFrame(GpuBuffer target, float[] values) {
        FRAME_BYTES.asFloatBuffer().put(values);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(target.slice(0, SkyProgram.FLOATS * 4), FRAME_BYTES);
    }

    // Draws the image of the last prepare sharp in a pass that has the depth of the frame.
    static void draw(RenderPass pass, GpuBufferSlice transforms, GpuBuffer sphere, int vertexCount) {
        pass.setPipeline(ready.pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setUniform("AlbedoSky", block);
        terms.bind(pass);
        DeviceApi.draw(pass, sphere, vertexCount);
    }

    // Draws black where the frame has the far depth, so that the sharp sky can add its color there.
    static void drawBlack(RenderPass pass, GpuBufferSlice transforms, GpuBuffer sphere, int vertexCount) {
        pass.setPipeline(BLACK.pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        DeviceApi.draw(pass, sphere, vertexCount);
    }
}
*///?}

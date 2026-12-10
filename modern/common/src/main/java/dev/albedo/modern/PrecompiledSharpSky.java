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
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyProgram;
import dev.albedo.core.sky.SkyTurn;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
//? if >=26.2 {
import com.mojang.blaze3d.GpuFormat;
//?} else {
/^import com.mojang.blaze3d.textures.TextureFormat;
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
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, bytes, 0, 0, 0, 0, width, height);
                // The GL device sends the bytes of a write as unsigned bytes, so the GL sends them again as half floats to the texture that it binds; Vulkan copies the bytes as they are.
                if (DeviceApi.isGl()) GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, width, height, GL11.GL_RGBA, GL30.GL_HALF_FLOAT, bytes);
            } finally {
                MemoryUtil.memFree(bytes);
            }
            //?} else {
            /^GpuTexture texture = RenderSystem.getDevice().createTexture(() -> label,
                    GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST, TextureFormat.RGBA8, width, height, 1, 1);
            // The game has no half float format, so the GL gets the level again in half floats on the texture that this write binds.
            DeviceApi.write(RenderSystem.getDevice().createCommandEncoder(), texture, ONE_TEXEL, 0, 1, 1);
            GlTerms.texImage(img);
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

    // Black on the sphere with no blend where the depth is still the far depth of the clear, which resets only the sky of this level view.
    private static final Precompiled BLACK = pipeline(pipelines++, SkyLayerSteps.BLACK, "");

    // The bytes of the block of a frame for writeFrame, which the write copies at once, so one buffer serves all frames.
    private static final ByteBuffer FRAME_BYTES = MemoryUtil.memAlloc(SkyProgram.FLOATS * 4);
    // One texel of 0 for the write that binds a new term texture.
    private static final ByteBuffer ONE_TEXEL = MemoryUtil.memCalloc(4);
    // The bytes of one RGBA texel of half floats.
    private static final int HALF_RGBA_BYTES = 8;
    private static GpuBuffer block;
    private static Terms terms;
    private static long blockSerial = -1;
    // The pipeline of the image of the last prepare, or null when the baked texture must draw it.
    private static Precompiled ready;

    private PrecompiledSharpSky() {}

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

    // Compiles the pipeline and sends the numbers and the term images of a new image to the GPU, before the sky pass opens, and returns true when the sky shader draws this image.
    static boolean prepare(SkyImage img) {
        Precompiled sharp = ModernSky.wantsSharp(img) ? SHARP.computeIfAbsent(img.sharpSteps(),
                steps -> pipeline(pipelines++, SkyLayerSteps.SHARP, steps)) : null;
        ready = sharp != null && sharp.ready() && BLACK.ready() ? sharp : null;
        if (ready == null) return false;
        if (blockSerial != img.serial()) {
            if (block != null) block.close();
            if (terms != null) terms.close();
            block = upload(img.program().block(), "Albedo sky block");
            terms = Terms.upload(img, "Albedo sky terms");
            blockSerial = img.serial();
        }
        SkyTurn turn = ModernSky.turn(img);
        if (img.program().moves() || !turn.still()) writeFrame(block, img.program().at(SkyClock.longSeconds(), turn));
        return true;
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

    // A uniform buffer with a block of a program, which writeFrame can change.
    static GpuBuffer upload(float[] values, String label) {
        ByteBuffer bytes = MemoryUtil.memAlloc(values.length * 4);
        try {
            bytes.asFloatBuffer().put(values);
            return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, bytes);
        } finally {
            MemoryUtil.memFree(bytes);
        }
    }
}
*///?}

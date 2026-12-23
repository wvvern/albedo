package dev.albedo.modern;

//? if renderpearl {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
//? if >=26.4 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPassLayouts;
//?} else {
/*import com.mojang.renderpearl.api.pipeline.RenderPipeline;
*///?}
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.sky.SkyClock;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyLayerSteps;
import dev.albedo.core.sky.SkyProgram;
import dev.albedo.core.sky.SkyShaderCache;
import dev.albedo.core.sky.SkyTurn;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.util.Util;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

final class SharpSky {
    static final class Terms implements AutoCloseable {
        final GpuTexture texture;
        final GpuTextureView view;

        private Terms(GpuTexture texture, GpuTextureView view) {
            this.texture = texture;
            this.view = view;
        }

        static Terms upload(SkyImage img, String label) {
            int width = img.termTextureWidth(), height = img.termTextureHeight();
            GpuTexture texture = RenderSystem.getDevice().createTexture(() -> label, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    GpuFormat.RGBA16_FLOAT, width, height, 1, 1);
            // The write copies the bytes at once, so they can go free after it.
            ByteBuffer bytes = MemoryUtil.memCalloc(width * height * 8);
            try {
                bytes.asShortBuffer().put(img.terms());
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, bytes, 0, 0, 0, 0, width, height);
            } finally {
                MemoryUtil.memFree(bytes);
            }
            return new Terms(texture, RenderSystem.getDevice().createTextureView(texture));
        }

        void bind(RenderPass pass) {
            DeviceApi.bindSky(pass, "AlbedoTerms", view);
        }

        @Override
        public void close() {
            view.close();
            texture.close();
        }
    }

    static final BindGroupLayout SKY_BLOCK = BindGroupLayout.builder()
            .withUniform("AlbedoSky", UniformType.UNIFORM_BUFFER)
            .withUniform("AlbedoTerms", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    static int pipelines;

    // The sky on the sphere, added to a black frame only where the depth is still the far depth of the clear, with no cull.
    private static final SkyShaderCache<PearlPipeline> SHARP = new SkyShaderCache<PearlPipeline>(SkyShaderCache.SIZE,
            //? if >=26.4 {
            steps -> new PearlPipeline(spherePipeline("pipeline/sky_sharp_" + pipelines++, "core/sky_sharp",
                    new ColorTargetState(BlendFunction.ADDITIVE), true, true), RenderPassLayouts.COLOR_DEPTH.subpass(0), Util.backgroundExecutor(), steps),
            //?} else {
            /*steps -> new PearlPipeline(spherePipeline("pipeline/sky_sharp_" + pipelines++, "core/sky_sharp",
                    new ColorTargetState(BlendFunction.ADDITIVE), true, true), Util.backgroundExecutor(), steps),
            *///?}
            PearlPipeline::close);

    //? if >=26.4 {
    // Improved fog renders the sky into a color-only target before terrain, so full-resolution sharp sky uses a depthless pipeline there.
    private static final SkyShaderCache<PearlPipeline> SHARP_COLOR_ONLY = new SkyShaderCache<PearlPipeline>(SkyShaderCache.SIZE,
            steps -> new PearlPipeline(spherePipeline("pipeline/sky_sharp_color_" + pipelines++, "core/sky_sharp",
                    new ColorTargetState(BlendFunction.ADDITIVE), true, false), RenderPassLayouts.COLOR_ONLY.subpass(0), Util.backgroundExecutor(), steps),
            PearlPipeline::close);

    private static final PearlPipeline BLACK_COLOR_ONLY = new PearlPipeline(
            spherePipeline("pipeline/sky_black_color", "core/sky_black", ColorTargetState.DEFAULT, false, false),
            RenderPassLayouts.COLOR_ONLY.subpass(0), Runnable::run, "black sky shader", "The sky draws from the baked image.");
    //?}

    private static final SkyShaderCache<PearlPipeline> EQUIRECT = new SkyShaderCache<PearlPipeline>(SkyShaderCache.SIZE,
            steps -> new PearlPipeline(RenderPipeline.builder()
                    .withBindGroupLayout(SKY_BLOCK)
                    .withLocation(ModIds.id("pipeline/sky_equirect_" + pipelines++))
                    .withVertexShader(ModIds.id(SkyLayerSteps.EQUIRECT_PEARL))
                    .withFragmentShader(ModIds.id(SkyLayerSteps.EQUIRECT_PEARL))
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
                    .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                    .build(), Util.backgroundExecutor(), steps), PearlPipeline::close);

    private static final PearlPipeline MIP = new PearlPipeline(RenderPipeline.builder()
            .withBindGroupLayout(ChromaPass.COPY_LAYOUT)
            .withLocation(ModIds.id("pipeline/sky_mip"))
            .withVertexShader(ModIds.id("core/chroma"))
            .withFragmentShader(ModIds.id(SkyLayerSteps.MIP_PEARL))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build(), Runnable::run, "sky mip shader", "The sky draws from the baked image.");

    // Black on the sphere with no blend where the depth is still the far depth of the clear, which resets only the sky of this
    // level view, compiled on the render thread at its first use.
    private static final PearlPipeline BLACK = new PearlPipeline(
            spherePipeline("pipeline/sky_black", "core/sky_black", ColorTargetState.DEFAULT, false, true),
            //? if >=26.4
            RenderPassLayouts.COLOR_DEPTH.subpass(0),
            Runnable::run, "black sky shader", "The sky draws from the baked image.");

    static final DeviceSkyScale SCALE = new DeviceSkyScale(new DeviceSkyScale.Backend() {
        private final PearlPipeline mask = fullPipeline("pipeline/sky_mask", SkyLayerSteps.MASK_PEARL, "AlbedoDepth",
                ColorTargetState.DEFAULT, true);
        private final PearlPipeline enlarge = fullPipeline("pipeline/sky_scaled", SkyLayerSteps.SCALED_PEARL, "AlbedoScaled",
                new ColorTargetState(BlendFunction.ADDITIVE), false);

        @Override
        public boolean ready() {
            return mask.get() != null && enlarge.get() != null;
        }

        @Override
        public void mask(RenderPass pass) {
            pass.setPipeline(mask.get());
        }

        @Override
        public void enlarge(RenderPass pass) {
            pass.setPipeline(enlarge.get());
        }
    });

    private static PearlPipeline fullPipeline(String location, String fragment, String sampler, ColorTargetState color, boolean writesDepth) {
        return new PearlPipeline(RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayout.builder()
                        .withUniform("AlbedoScale", UniformType.UNIFORM_BUFFER)
                        .withUniform(sampler, UniformType.COMBINED_IMAGE_SAMPLER)
                        .build())
                .withLocation(ModIds.id(location))
                .withVertexShader(ModIds.id(SkyLayerSteps.SCALED_PEARL))
                .withFragmentShader(ModIds.id(fragment))
                .withColorTargetState(color)
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, writesDepth))
                .withCull(false)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .build(),
                //? if >=26.4
                RenderPassLayouts.COLOR_DEPTH.subpass(0),
                Runnable::run, "scaled sky shader", "The sky draws at full resolution.");
    }

    private static RenderPipeline spherePipeline(String location, String fragment, ColorTargetState color, boolean skyBlock, boolean depth) {
        RenderPipeline.Builder b = RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS);
        if (skyBlock) b = b.withBindGroupLayout(SKY_BLOCK);
        b = b.withLocation(ModIds.id(location))
                .withVertexShader(ModIds.id("core/sky_sharp"))
                .withFragmentShader(ModIds.id(fragment))
                .withColorTargetState(color);
        if (depth) b = b.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false));
        return b.withCull(false)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .build();
    }

    private static final ByteBuffer FRAME_BYTES = MemoryUtil.memAlloc(SkyProgram.FLOATS * 4);
    private static GpuBuffer block;
    private static Terms terms;
    private static long blockSerial = -1;
    private static long termsSerial = -1;
    private static CompiledRenderPipeline ready;
    private static final DeviceSkyBake BAKE = new DeviceSkyBake(new DeviceSkyBake.Backend() {
        @Override
        public ShaderState ready(SkyImage img) {
            PearlPipeline equirect = equirectPipeline(img);
            ShaderState state = equirect.compile();
            if (state == ShaderState.RUNNING) return ShaderState.RUNNING;
            return equirect.get() != null && MIP.get() != null && ChromaPass.COPY.get() != null ? ShaderState.READY : ShaderState.FAILED;
        }

        @Override
        public void ensureTerms(SkyImage img) {
            SharpSky.ensureTerms(img);
        }

        @Override
        public void bindPass(RenderPass pass, SkyImage img) {
            pass.setPipeline(equirectPipeline(img).get());
            terms.bind(pass);
        }

        @Override
        public void mip(RenderPass pass) {
            pass.setPipeline(MIP.get());
        }

        @Override
        public void copy(RenderPass pass) {
            pass.setPipeline(ChromaPass.COPY.get());
        }
    });

    private SharpSky() {}

    static PearlPipeline equirectPipeline(SkyImage img) {
        return EQUIRECT.get(img.program().shaderSteps());
    }

    static void releaseIfInactive(SkyImage img) {
        BAKE.releaseIfInactive(img);
    }

    static boolean pending(SkyImage img) {
        return BAKE.pending(img);
    }

    static GpuTextureView bakedView(SkyImage img) {
        return BAKE.view(img);
    }

    static GpuTextureView bakeStep(SkyImage img) {
        return BAKE.step(img);
    }

    //? if >=26.4 {
    static boolean prepare(SkyImage img, boolean colorOnly) {
        boolean useColorOnly = colorOnly && !SCALE.wanted();
        ready = img.drawsSharp() ? (useColorOnly ? SHARP_COLOR_ONLY : SHARP).get(img.sharpSteps()).get() : null;
        if (ready != null && (useColorOnly ? BLACK_COLOR_ONLY : BLACK).get() == null) ready = null;
        if (ready == null) return false;
        return finishPrepare(img);
    }
    //?} else {
    /*static boolean prepare(SkyImage img) {
        ready = img.drawsSharp() ? SHARP.get(img.sharpSteps()).get() : null;
        if (ready != null && BLACK.get() == null) ready = null;
        if (ready == null) return false;
        return finishPrepare(img);
    }
    *///?}

    private static boolean finishPrepare(SkyImage img) {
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

    static boolean compiling(SkyImage img) {
        //? if >=26.4 {
        return img.drawsSharp() && (SHARP.get(img.sharpSteps()).compile() == ShaderState.RUNNING
                || SHARP_COLOR_ONLY.get(img.sharpSteps()).compile() == ShaderState.RUNNING);
        //?} else {
        /*return img.drawsSharp() && SHARP.get(img.sharpSteps()).compile() == ShaderState.RUNNING;
        *///?}
    }

    static boolean ready() {
        return ready != null;
    }

    private static void writeFrame(GpuBuffer target, float[] values) {
        FRAME_BYTES.asFloatBuffer().put(values);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(target.slice(), FRAME_BYTES);
    }

    static void draw(RenderPass pass, GpuBufferSlice transforms, GpuBuffer sphere, int vertexCount) {
        pass.pushDebugGroup(() -> "Albedo sharp sky");
        pass.setPipeline(ready);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setUniform("AlbedoSky", block);
        terms.bind(pass);
        pass.setVertexBuffer(0, sphere.slice());
        pass.draw(vertexCount, 1, 0, 0);
        pass.popDebugGroup();
    }

    static void drawBlack(RenderPass pass, GpuBufferSlice transforms, GpuBuffer sphere, int vertexCount) {
        //? if >=26.4 {
        CompiledRenderPipeline pipeline = PearlSky.isColorOnly(pass) ? BLACK_COLOR_ONLY.get() : BLACK.get();
        //?} else {
        /*CompiledRenderPipeline pipeline = BLACK.get();
        *///?}
        pass.pushDebugGroup(() -> "Albedo black sky");
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setVertexBuffer(0, sphere.slice());
        pass.draw(vertexCount, 1, 0, 0);
        pass.popDebugGroup();
    }
}
//?}

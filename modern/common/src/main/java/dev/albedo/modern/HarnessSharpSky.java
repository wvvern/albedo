package dev.albedo.modern;

//? if renderpearl {
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.SkyDone;
import dev.albedo.core.sky.SkyShaderCache;
import dev.albedo.modern.harness.HarnessShots;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Util;

import java.util.Optional;
import java.util.OptionalLong;

/** The harness draws of the sky shader of {@link SharpSky} into an image of their own. */
final class HarnessSharpSky {
    /** The sky into the equirectangular image of the CPU bake or a camera view, with no depth texture. */
    private static final SkyShaderCache<PearlPipeline> EQUIRECT = new SkyShaderCache<PearlPipeline>(SkyShaderCache.SIZE, steps -> new PearlPipeline(RenderPipeline.builder()
            .withBindGroupLayout(SharpSky.SKY_BLOCK)
            .withLocation(ModIds.id("pipeline/sky_equirect_" + SharpSky.pipelines++))
            .withVertexShader(ModIds.id("core/sky_equirect"))
            .withFragmentShader(ModIds.id("core/sky_equirect"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build(), Util.backgroundExecutor(), steps), PearlPipeline::close);

    /** How many frames may pass until the GPU gives its time. */
    private static final int TIME_FRAMES = 60;

    private HarnessSharpSky() {}

    /** {@link dev.albedo.core.dev.HarnessHost#drawSharpSky}, which returns false while the shader compiles or when it cannot compile. */
    static boolean draw(Harness.SkyDraw d, SkyDone done) {
        CompiledRenderPipeline pipeline = EQUIRECT.get(d.sky.program().shaderSteps()).get();
        if (pipeline == null) return false;
        Resources res = new Resources(d);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try {
            res.timer = HarnessDeviceTimer.begin();
            for (int i = 0; i < d.repeat; i++) {
                try (RenderPass pass = encoder.createRenderPass(() -> "Albedo sky compare", res.target.getColorTextureView(), Optional.empty())) {
                    pass.setPipeline(pipeline);
                    pass.setUniform("AlbedoSky", res.uniforms);
                    res.terms.bind(pass);
                    pass.setVertexBuffer(0, res.quad.slice());
                    pass.draw(6, 1, 0, 0);
                }
            }
            res.timer.end();
        } catch (RuntimeException e) {
            res.close();
            throw e;
        }
        Screenshot.takeScreenshot(res.target, image -> {
            int[] argb = HarnessShots.argb(image);
            image.close();
            finish(res, d.repeat, argb, done, TIME_FRAMES);
        });
        return true;
    }

    /** The image can come back before the GPU has the time, which then comes in one of the next frames. */
    private static void finish(Resources res, int repeat, int[] argb, SkyDone done, int frames) {
        OptionalLong t = res.timer.value();
        if (!t.isPresent() && frames > 0) {
            RenderSystem.queueFencedTask(() -> finish(res, repeat, argb, done, frames - 1));
            return;
        }
        res.close();
        done.accept(argb, t.isPresent() ? t.getAsLong() / repeat : -1);
    }

    /** The GPU objects of one {@link #draw}, which the error path or the screenshot callback frees. */
    private static final class Resources implements AutoCloseable {
        final TextureTarget target;
        final GpuBuffer uniforms;
        final SharpSky.Terms terms;
        final GpuBuffer quad;
        /** The GPU time of the draws, which starts after the uploads. */
        HarnessDeviceTimer timer;

        Resources(Harness.SkyDraw d) {
            target = new TextureTarget("Albedo sky compare", d.width, d.height, GpuFormat.RGBA8_UNORM, null);
            uniforms = SharpSky.upload(d.block, "Albedo sky compare block");
            terms = SharpSky.Terms.upload(d.sky, "Albedo sky compare terms");
            quad = PearlPipeline.vertexBuffer("Albedo sky compare quad", d.quad());
        }

        @Override
        public void close() {
            if (timer != null) timer.close();
            target.destroyBuffers();
            uniforms.close();
            terms.close();
            quad.close();
        }
    }
}
//?}

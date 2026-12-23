package dev.albedo.modern;

//? if renderpearl {
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.SkyDone;
import dev.albedo.modern.harness.HarnessShots;
import net.minecraft.client.Screenshot;

import java.util.Optional;
import java.util.OptionalLong;

final class HarnessSharpSky {
    private static final int TIME_FRAMES = 60;

    private HarnessSharpSky() {}

    static boolean draw(Harness.SkyDraw d, SkyDone done) {
        CompiledRenderPipeline pipeline = SharpSky.equirectPipeline(d.sky).get();
        if (pipeline == null) return false;
        Resources res = new Resources(d);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try {
            res.timer = HarnessDeviceTimer.begin();
            for (int i = 0; i < d.repeat; i++) {
                //? if >=26.4 {
                try (RenderPass pass = encoder.createRenderPass(() -> "Albedo sky compare",
                        net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY, res.target.getColorTextureView(), Optional.empty())) {
                //?} else {
                /*try (RenderPass pass = encoder.createRenderPass(() -> "Albedo sky compare", res.target.getColorTextureView(), Optional.empty())) {
                *///?}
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
            int[] argb = HarnessShots.argbFlipped(image);
            image.close();
            finish(res, d.repeat, argb, done, TIME_FRAMES);
        });
        return true;
    }

    private static void finish(Resources res, int repeat, int[] argb, SkyDone done, int frames) {
        OptionalLong t = res.timer.value();
        if (!t.isPresent() && frames > 0) {
            RenderSystem.queueFencedTask(() -> finish(res, repeat, argb, done, frames - 1));
            return;
        }
        res.close();
        done.accept(argb, t.isPresent() ? t.getAsLong() / repeat : -1);
    }

    private static final class Resources implements AutoCloseable {
        final TextureTarget target;
        final GpuBuffer uniforms;
        final SharpSky.Terms terms;
        final GpuBuffer quad;
        HarnessDeviceTimer timer;

        Resources(Harness.SkyDraw d) {
            target = new TextureTarget("Albedo sky compare", d.width, d.height, GpuFormat.RGBA8_UNORM, null);
            uniforms = DeviceApi.uniformBuffer("Albedo sky compare block", d.block);
            terms = SharpSky.Terms.upload(d.sky, "Albedo sky compare terms");
            quad = DeviceApi.vertexBuffer("Albedo sky compare quad", d.quad());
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

package dev.albedo.modern;

//? if device_sky {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderPass;
import dev.albedo.core.dev.Harness;
import dev.albedo.core.dev.SkyDone;
import dev.albedo.modern.harness.HarnessShots;
import net.minecraft.client.Screenshot;
import org.lwjgl.opengl.GL11;
//? if >=26.2 {
import com.mojang.blaze3d.GpuFormat;
//?}

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;

// The harness draws of the sky shader of PrecompiledSharpSky into an image of their own.
final class HarnessPrecompiledSharpSky {
    // The pipeline of each sky by its layer steps, which the device keeps as PrecompiledSharpSky says.
    private static final Map<String, Precompiled> EQUIRECT = new HashMap<String, Precompiled>();

    private HarnessPrecompiledSharpSky() {}

    // HarnessHost.drawSharpSky, which returns false when the shader cannot compile.
    static boolean draw(Harness.SkyDraw d, SkyDone done) {
        // The image has no depth.
        Precompiled equirect = EQUIRECT.computeIfAbsent(d.sky.program().shaderSteps(),
                steps -> PrecompiledSharpSky.pipeline(DeviceApi.colorOnly(RenderPipeline.builder()), PrecompiledSharpSky.pipelines++,
                        Harness.SkyDraw.CLASSIC_SHADER, Harness.SkyDraw.CLASSIC_SHADER, steps));
        if (!equirect.ready()) return false;
        Resources res = new Resources(d);
        try {
            try {
                res.timer = HarnessDeviceTimer.begin();
            } catch (IllegalStateException e) {
                done.fail("the GPU timer is in use: " + e.getMessage());
            }
            for (int i = 0; i < d.repeat; i++) {
                try (RenderPass pass = DeviceApi.pass("Albedo sky compare", res.target.getColorTextureView())) {
                    pass.setPipeline(equirect.pipeline);
                    pass.setUniform("AlbedoSky", res.uniforms);
                    res.terms.bind(pass);
                    DeviceApi.draw(pass, res.quad, 6);
                }
            }
            if (res.timer != null) res.timer.end();
        } catch (RuntimeException e) {
            res.close();
            throw e;
        }
        HarnessDeviceTimer query = res.timer;
        Screenshot.takeScreenshot(res.target, image -> {
            int[] argb = HarnessShots.argb(image);
            image.close();
            OptionalLong t = query == null ? OptionalLong.empty() : query.value();
            // The screenshot can come back before the GPU has the time, as on NeoForge, so the GL then waits for the draws to end.
            if (query != null && !t.isPresent() && DeviceApi.isGl()) {
                GL11.glFinish();
                t = query.value();
            }
            long nanos = t.isPresent() ? t.getAsLong() / d.repeat : -1;
            res.close();
            done.accept(argb, nanos);
        });
        return true;
    }

    // A render target of 8 bits for each channel with no depth.
    private static TextureTarget target(String label, int width, int height) {
        //? if >=26.2 {
        return new TextureTarget(label, width, height, false, GpuFormat.RGBA8_UNORM);
        //?} else {
        /^return new TextureTarget(label, width, height, false);
        ^///?}
    }

    // The GPU objects of one draw, which the error path or the screenshot callback frees.
    private static final class Resources implements AutoCloseable {
        final TextureTarget target;
        final GpuBuffer uniforms;
        final PrecompiledSharpSky.Terms terms;
        final GpuBuffer quad;
        // Null when the GPU timer is in use.
        HarnessDeviceTimer timer;

        Resources(Harness.SkyDraw d) {
            target = target("Albedo sky compare", d.width, d.height);
            uniforms = PrecompiledSharpSky.upload(d.block, "Albedo sky compare block");
            terms = PrecompiledSharpSky.Terms.upload(d.sky, "Albedo sky compare terms");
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
*///?}

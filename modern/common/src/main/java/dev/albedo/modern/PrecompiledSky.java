package dev.albedo.modern;

//? if device_sky {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.albedo.core.DevMode;
import dev.albedo.core.sky.SkyDefer;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyMesh;
import org.joml.Vector4f;

// The custom sky of the versions with a GPU device and a render pass for each draw: the sky shader of PrecompiledSharpSky
// when it can draw, else the baked image on the sphere.
public final class PrecompiledSky {
    private static GpuBuffer sphere;
    private static int vertexCount;
    // The transforms of the sharp sky of the sky pass, which waits for the solid world.
    private static final SkyDefer<GpuBufferSlice> DEFER = new SkyDefer<>();
    // The texture with no blend, no depth test or write and no cull: the sky is the first thing in the frame.
    private static final RenderPipeline PIPELINE = DeviceApi.triangles(
            DeviceApi.sampler(DeviceApi.transformBlocks(DeviceApi.state(RenderPipeline.builder(), false, false)), "Sampler0")
                    .withLocation(ModIds.id("pipeline/sky_layers"))
                    .withVertexShader("core/position_tex")
                    .withFragmentShader("core/position_tex")
                    .withCull(false), DefaultVertexFormat.POSITION_TEX)
            .build();

    private PrecompiledSky() {}

    static void frameStart() {
        DEFER.frameStart();
        PrecompiledSharpSky.SCALE.frameStart();
        PrecompiledSharpSky.releaseIfInactive(ModernSky.image());
    }

    private static GpuBuffer buildSphere() {
        float[] v = SkyMesh.sphere(ModernSky.RADIUS);
        vertexCount = v.length / 5;
        return DeviceApi.vertexBuffer("Albedo sky sphere", v);
    }

    // A render pass that draws into the color and the depth of the frame.
    private static RenderPass pass() {
        RenderTarget target = DeviceApi.mainTarget();
        return DeviceApi.pass("Albedo sky", target.getColorTextureView(), target.getDepthTextureView(), false);
    }

    // Draws the sky in its own render pass in place of the vanilla disc, and returns false when there is no custom sky.
    public static boolean draw() {
        boolean drawn = drawSphere();
        ModernSky.discDrawn(drawn);
        return drawn;
    }

    private static boolean drawSphere() {
        SkyImage img = ModernSky.image();
        if (img == null || ModernFog.skySkipped(ModernSky.mainCamera())) return false;
        if (sphere == null) sphere = buildSphere();
        boolean sharp = PrecompiledSharpSky.prepare(img);
        GpuTextureView baked8k = sharp ? null : PrecompiledSharpSky.bakeStep(img);
        GpuTextureView skyView = sharp ? null : baked8k != null ? baked8k : BakedSkyTexture.upload(img).getTextureView();
        float k = ModernSky.brightness(img);
        GpuBufferSlice transforms = DeviceApi.transforms(ModernSky.turned(DeviceApi.modelView(), img), new Vector4f(k, k, k, 1f));
        try (RenderPass pass = pass()) {
            if (sharp) {
                PrecompiledSharpSky.drawBlack(pass, transforms, sphere, vertexCount);
                if (!DEFER.defer(transforms)) PrecompiledSharpSky.draw(pass, transforms, sphere, vertexCount);
                return true;
            }
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            DeviceApi.bindSky(pass, "Sampler0", skyView, baked8k != null);
            DeviceApi.draw(pass, sphere, vertexCount);
        }
        return true;
    }

    // Draws the sharp sky that waits, after the solid world, only on the pixels that the world left empty.
    public static void afterSolid() {
        DevMode.hookRan(ModernHooks.AFTER_SOLID);
        GpuBufferSlice waiting = DEFER.take();
        if (waiting == null) return;
        boolean scaled = PrecompiledSharpSky.SCALE.draw(DeviceApi.mainTarget(), sphere,
                small -> PrecompiledSharpSky.draw(small, waiting, sphere, vertexCount));
        try (RenderPass pass = pass()) {
            if (scaled) PrecompiledSharpSky.SCALE.enlarge(pass, sphere);
            else PrecompiledSharpSky.draw(pass, waiting, sphere, vertexCount);
        }
    }
}
*///?}

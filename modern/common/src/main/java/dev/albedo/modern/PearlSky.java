package dev.albedo.modern;

//? if renderpearl {
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
//? if >=26.4 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.renderer.RenderPassLayouts;
//?} else {
/*import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.albedo.core.Albedo;
import dev.albedo.core.DevMode;
import dev.albedo.core.sky.SkyDefer;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyMesh;
import net.minecraft.client.renderer.BindGroupLayouts;
import org.joml.Vector4f;

public final class PearlSky {
    private static GpuBuffer sphere;
    private static int vertexCount;
    private static SkyImage shown;
    private static final SkyDefer<GpuBufferSlice> DEFER = new SkyDefer<>();
    // The scaled sky needs passes of its own, so it waits on for the end of the solid part of the main pass.
    private static final SkyDefer<GpuBufferSlice> SPLIT = new SkyDefer<>();
    //? if >=26.4 {
    private static boolean deferredFromSkyPass;
    private static boolean skipBlitSky;
    private static final PearlPipeline PIPELINE_COLOR_ONLY = new PearlPipeline(bakedPipeline("pipeline/sky_layers_color", false),
            RenderPassLayouts.COLOR_ONLY.subpass(0), Runnable::run, "sky texture shader", "The game draws its own sky.");
    //?}
    private static final PearlPipeline PIPELINE = new PearlPipeline(bakedPipeline("pipeline/sky_layers", true),
            //? if >=26.4
            RenderPassLayouts.COLOR_DEPTH.subpass(0),
            Runnable::run, "sky texture shader", "The game draws its own sky.");

    private static RenderPipeline bakedPipeline(String location, boolean depth) {
        RenderPipeline.Builder b = RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                .withLocation(ModIds.id(location))
                .withVertexShader("core/position_tex")
                .withFragmentShader("core/position_tex")
                .withColorTargetState(ColorTargetState.DEFAULT);
        if (depth) b = b.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false));
        return b.withCull(false)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .build();
    }

    private PearlSky() {}

    static void frameStart() {
        DEFER.frameStart();
        SPLIT.frameStart();
        //? if >=26.4 {
        deferredFromSkyPass = false;
        skipBlitSky = false;
        //?}
        SharpSky.SCALE.frameStart();
        if (ModernSky.shaderPackInUse()) {
            shown = null;
        } else {
            SkyImage next = Albedo.skyImage();
            if (next == null || shown == null || !SharpSky.compiling(next)) shown = next;
        }
        SharpSky.releaseIfInactive(shown);
    }

    static SkyImage image() {
        return shown;
    }

    private static GpuBuffer buildSphere() {
        float[] v = SkyMesh.sphere(ModernSky.RADIUS);
        vertexCount = v.length / 5;
        return DeviceApi.vertexBuffer("Albedo sky sphere", v);
    }

    //? if >=26.4 {
    static boolean isColorOnly(RenderPass pass) {
        return pass.activeSubpass().equals(RenderPassLayouts.COLOR_ONLY.subpass(0));
    }

    public static void beforePass(boolean overworldSkybox, boolean colorOnly) {
        SkyImage img = ModernSky.image();
        if (img == null || !overworldSkybox) return;
        if (sphere == null) sphere = buildSphere();
        if (!SharpSky.prepare(img, colorOnly) && SharpSky.bakeStep(img) == null) BakedSkyTexture.upload(img);
    }

    public static boolean cancelsBlitSky() {
        return skipBlitSky;
    }

    public static void afterSolid(RenderPass pass) {
        DevMode.hookRan(ModernHooks.AFTER_SOLID);
        GpuBufferSlice waiting = DEFER.take();
        if (waiting == null) return;
        if (deferredFromSkyPass) {
            deferredFromSkyPass = false;
            SharpSky.drawBlack(pass, waiting, sphere, vertexCount);
            skipBlitSky = true;
        }
        if (SharpSky.SCALE.wanted() && SPLIT.defer(waiting)) return;
        SharpSky.draw(pass, waiting, sphere, vertexCount);
    }

    /** Ends the main pass for a scaled sky and gives the pass that the frame goes on with, or the same pass when none waits. */
    public static RenderPass splitPass(RenderPass pass, RenderTarget main, RenderTarget waterMask, GpuSampler nearest) {
        GpuBufferSlice waiting = SPLIT.take();
        if (waiting == null) return pass;
        pass.close();
        boolean scaled = SharpSky.SCALE.draw(main, sphere, small -> SharpSky.draw(small, waiting, sphere, vertexCount));
        RenderPass next = DeviceApi.pass("Albedo main", main.getColorTextureView(), main.getDepthTextureView(), false);
        RenderSystem.bindDefaultUniforms(next);
        if (waterMask != null) next.setUniform("WaterMaskSampler", waterMask.getColorTextureView(), nearest);
        if (scaled) SharpSky.SCALE.enlarge(next, sphere);
        else SharpSky.draw(next, waiting, sphere, vertexCount);
        return next;
    }
    //?} else {
    /*public static void beforePass(boolean overworldSkybox) {
        SkyImage img = ModernSky.image();
        if (img == null || !overworldSkybox) return;
        if (sphere == null) sphere = buildSphere();
        if (!SharpSky.prepare(img) && SharpSky.bakeStep(img) == null) BakedSkyTexture.upload(img);
    }

    public static void afterSolid(RenderPass pass) {
        DevMode.hookRan(ModernHooks.AFTER_SOLID);
        GpuBufferSlice waiting = DEFER.take();
        if (waiting == null || SharpSky.SCALE.wanted() && SPLIT.defer(waiting)) return;
        SharpSky.draw(pass, waiting, sphere, vertexCount);
    }

    /^* Ends the main pass for a scaled sky and gives the pass that the frame goes on with, or the same pass when none waits. ^/
    public static RenderPass splitPass(RenderPass pass, RenderTarget main) {
        GpuBufferSlice waiting = SPLIT.take();
        if (waiting == null) return pass;
        pass.close();
        boolean scaled = SharpSky.SCALE.draw(main, sphere, small -> SharpSky.draw(small, waiting, sphere, vertexCount));
        RenderPass next = DeviceApi.pass("Albedo main", main.getColorTextureView(), main.getDepthTextureView(), false);
        RenderSystem.bindDefaultUniforms(next);
        if (scaled) SharpSky.SCALE.enlarge(next, sphere);
        else SharpSky.draw(next, waiting, sphere, vertexCount);
        return next;
    }
    *///?}

    public static boolean draw(RenderPass pass) {
        boolean drawn = drawSphere(pass);
        ModernSky.discDrawn(drawn);
        return drawn;
    }

    private static boolean drawSphere(RenderPass pass) {
        SkyImage img = ModernSky.image();
        if (img == null || sphere == null || ModernFog.skySkipped(ModernSky.mainCamera())) return false;
        float k = ModernSky.brightness(img);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(ModernSky.turned(RenderSystem.getModelViewMatrixCopy(), img), new Vector4f(k, k, k, 1f));
        if (SharpSky.ready()) {
            //? if >=26.4 {
            if (isColorOnly(pass)) {
                if (SharpSky.SCALE.wanted() && DEFER.defer(transforms)) {
                    deferredFromSkyPass = true;
                } else {
                    SharpSky.drawBlack(pass, transforms, sphere, vertexCount);
                    SharpSky.draw(pass, transforms, sphere, vertexCount);
                }
                return true;
            }
            //?}
            SharpSky.drawBlack(pass, transforms, sphere, vertexCount);
            if (!DEFER.defer(transforms)) SharpSky.draw(pass, transforms, sphere, vertexCount);
            return true;
        }
        GpuTextureView baked8k = SharpSky.bakedView(img);
        GpuTextureView skyView = baked8k;
        if (skyView == null) {
            //? if >=26.4 {
            skyView = BakedSkyTexture.currentView();
            if (skyView == null) return false;
            //?} else {
            /*DynamicTexture texture = BakedSkyTexture.current();
            if (texture == null) return false;
            skyView = texture.getTextureView();
            *///?}
        }
        //? if >=26.4 {
        CompiledRenderPipeline baked = (isColorOnly(pass) ? PIPELINE_COLOR_ONLY : PIPELINE).get();
        //?} else {
        /*CompiledRenderPipeline baked = PIPELINE.get();
        *///?}
        if (baked == null) return false;
        pass.pushDebugGroup(() -> "Albedo sky");
        pass.setPipeline(baked);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        DeviceApi.bindSky(pass, "Sampler0", skyView, baked8k != null);
        pass.setVertexBuffer(0, sphere.slice());
        pass.draw(vertexCount, 1, 0, 0);
        pass.popDebugGroup();
        return true;
    }
}
//?}

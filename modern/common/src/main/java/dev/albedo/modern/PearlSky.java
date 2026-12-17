package dev.albedo.modern;

//? if renderpearl {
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
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.albedo.core.Albedo;
import dev.albedo.core.DevMode;
import dev.albedo.core.sky.SkyDefer;
import dev.albedo.core.sky.SkyImage;
import dev.albedo.core.sky.SkyMesh;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.joml.Vector4f;

public final class PearlSky {
    private static GpuBuffer sphere;
    private static int vertexCount;
    private static SkyImage shown;
    private static final SkyDefer<GpuBufferSlice> DEFER = new SkyDefer<>();
    private static final PearlPipeline PIPELINE = new PearlPipeline(RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withLocation(ModIds.id("pipeline/sky_layers"))
            .withVertexShader("core/position_tex")
            .withFragmentShader("core/position_tex")
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build(), Runnable::run, "sky texture shader", "The game draws its own sky.");

    private PearlSky() {}

    static void frameStart() {
        DEFER.frameStart();
        SkyImage next = Albedo.skyImage();
        if (next == null || shown == null || !SharpSky.compiling(next)) shown = next;
    }

    static SkyImage image() {
        return shown;
    }

    private static GpuBuffer buildSphere() {
        float[] v = SkyMesh.sphere(ModernSky.RADIUS);
        vertexCount = v.length / 5;
        return PearlPipeline.vertexBuffer("Albedo sky sphere", v);
    }

    public static void beforePass(boolean overworldSkybox) {
        SkyImage img = shown;
        if (img == null || !overworldSkybox) return;
        BakedSkyTexture.upload(img);
        if (sphere == null) sphere = buildSphere();
        SharpSky.prepare(img);
    }

    public static void afterSolid(RenderPass pass) {
        DevMode.hookRan(ModernHooks.AFTER_SOLID);
        GpuBufferSlice waiting = DEFER.take();
        if (waiting == null) return;
        SharpSky.draw(pass, waiting, sphere, vertexCount);
    }

    public static boolean draw(RenderPass pass) {
        SkyImage img = shown;
        DynamicTexture texture = BakedSkyTexture.current();
        if (img == null || texture == null || sphere == null) return false;
        float k = ModernSky.brightness(img);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(ModernSky.turned(RenderSystem.getModelViewMatrixCopy(), img), new Vector4f(k, k, k, 1f));
        if (SharpSky.ready()) {
            SharpSky.drawBlack(pass, transforms, sphere, vertexCount);
            if (!DEFER.defer(transforms)) SharpSky.draw(pass, transforms, sphere, vertexCount);
            return true;
        }
        CompiledRenderPipeline baked = PIPELINE.get();
        if (baked == null) return false;
        pass.pushDebugGroup(() -> "Albedo sky");
        pass.setPipeline(baked);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setUniform("Sampler0", texture.getTextureView(), RenderSystem.getSamplerCache().getSampler(
                AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
        pass.setVertexBuffer(0, sphere.slice());
        pass.draw(vertexCount, 1, 0, 0);
        pass.popDebugGroup();
        return true;
    }
}
//?}

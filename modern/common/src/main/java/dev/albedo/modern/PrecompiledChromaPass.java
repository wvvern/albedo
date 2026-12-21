package dev.albedo.modern;

//? if device_chroma && !renderpearl {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.albedo.core.shader.ShaderSource;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.texture.ChromaFrames;
import net.minecraft.client.renderer.texture.TextureAtlas;

// The Chroma pass from 1.21.11 to 26.2: a render pass of its own into each mip level of an atlas, with a pipeline that the game
// compiles from the complete shader text of the mod.
final class PrecompiledChromaPass implements ChromaBackend, DeviceChromaTarget.Pipelines {
    // Two triangles for each moving sprite in each mip level with no blend and no depth, so that each texel of the pass replaces the atlas texel.
    private static final RenderPipeline PIPELINE = pipeline("pipeline/chroma", ShaderSource.CHROMA_SPRITES, ShaderSource.CHROMA,
            DefaultVertexFormat.POSITION_TEX, "AlbedoChroma", "AlbedoPristine", "AlbedoTexels");

    // Copies mip levels above 0; see DeviceChromaTarget.copy().
    private static final RenderPipeline COPY = pipeline("pipeline/chroma_copy", ShaderSource.CHROMA, ShaderSource.CHROMA_COPY,
            null, null, "AlbedoSource");

    private static RenderPipeline pipeline(String location, String vertex, String fragment, VertexFormat format,
                                           String uniformBlock, String... samplers) {
        RenderPipeline.Builder b = DeviceApi.colorOnly(RenderPipeline.builder());
        if (uniformBlock != null) b = DeviceApi.uniformBlock(b, uniformBlock);
        for (String sampler : samplers) b = DeviceApi.sampler(b, sampler);
        return DeviceApi.triangles(b.withLocation(ModIds.id(location))
                .withVertexShader(ModIds.id(vertex))
                .withFragmentShader(ModIds.id(fragment))
                .withCull(false), format).build();
    }

    private static final Precompiled PIPELINE_SHADER = new Precompiled(PIPELINE, ShaderSource.CHROMA_SPRITES, ShaderSource.CHROMA, "",
            "Chroma shader", "Chroma is off.");
    private static final Precompiled COPY_SHADER = new Precompiled(COPY, ShaderSource.CHROMA, ShaderSource.CHROMA_COPY, "",
            "Chroma copy shader", "Chroma is off.");

    @Override
    public ShaderState compile() {
        ShaderState chroma = PIPELINE_SHADER.compile();
        return chroma.usable() ? COPY_SHADER.compile() : chroma;
    }

    @Override
    public ChromaFrames.Size size(TextureAtlas atlas) {
        return DeviceChromaTarget.size(atlas);
    }

    @Override
    public ChromaBackend.Target create(TextureAtlas atlas, ChromaFrames.Size size) {
        return new DeviceChromaTarget(atlas.getTexture(), size.levels, this);
    }

    @Override
    public void chroma(RenderPass pass) {
        pass.setPipeline(PIPELINE);
    }

    @Override
    public void copy(RenderPass pass) {
        pass.setPipeline(COPY);
    }
}
*///?}

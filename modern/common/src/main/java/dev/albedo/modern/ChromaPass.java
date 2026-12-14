package dev.albedo.modern;

//? if renderpearl {
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.texture.ChromaFrames;
import net.minecraft.client.renderer.texture.TextureAtlas;

/**
 * RenderPearl Chroma pass (26.3+): renders into each mip level of an atlas using pipelines compiled on the render thread.
 */
final class ChromaPass implements ChromaBackend, DeviceChromaTarget.Pipelines {
    private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
            .withUniform("AlbedoChroma", UniformType.UNIFORM_BUFFER)
            .withUniform("AlbedoPristine", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("AlbedoTexels", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    // Two triangles for each moving sprite in each mip level with no blend or depth. Compiled on the render thread because worker-thread
    // compilation can crash the JVM on Windows (see ShaderSource.inline).
    private static final PearlPipeline PIPELINE = new PearlPipeline(RenderPipeline.builder()
            .withBindGroupLayout(LAYOUT)
            .withLocation(ModIds.id("pipeline/chroma"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withVertexShader(ModIds.id("core/chroma_sprites"))
            .withFragmentShader(ModIds.id("core/chroma"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build(), Runnable::run, "Chroma shader", "Chroma is off.");

    private static final BindGroupLayout COPY_LAYOUT = BindGroupLayout.builder()
            .withUniform("AlbedoSource", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    // Copies mip levels above 0; see DeviceChromaTarget.copy().
    private static final PearlPipeline COPY = new PearlPipeline(RenderPipeline.builder()
            .withBindGroupLayout(COPY_LAYOUT)
            .withLocation(ModIds.id("pipeline/chroma_copy"))
            .withVertexShader(ModIds.id("core/chroma"))
            .withFragmentShader(ModIds.id("core/chroma_copy"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .build(), Runnable::run, "Chroma copy shader", "Chroma is off.");

    @Override
    public ShaderState compile() {
        ShaderState chroma = PIPELINE.compile(), copy = COPY.compile();
        if (chroma.usable() && copy.usable()) return ShaderState.READY;
        return chroma.dead() || copy.dead() ? ShaderState.FAILED : ShaderState.RUNNING;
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
        pass.setPipeline(compiled(PIPELINE, "the Chroma shader is not compiled"));
    }

    @Override
    public void copy(RenderPass pass) {
        pass.setPipeline(compiled(COPY, "the Chroma copy shader is not compiled"));
    }

    private static CompiledRenderPipeline compiled(PearlPipeline pipeline, String missing) {
        CompiledRenderPipeline compiled = pipeline.get();
        if (compiled == null) throw new IllegalStateException(missing);
        return compiled;
    }
}
//?}

package dev.albedo.modern;

//? if renderpearl {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
//? if >=26.4 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import net.minecraft.client.renderer.RenderPassLayouts;
//?} else {
/*import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
*///?}
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.albedo.core.Albedo;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.sky.SkyLayerSteps;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

final class PearlPipeline {
    private final RenderPipeline pipeline;
    //? if >=26.4
    private final RenderPassLayout.Subpass subpass;
    private final Executor executor;
    private final String steps;
    private final String name, fallback;
    private ShaderState state = ShaderState.NOT_STARTED;
    private CompletableFuture<CompiledRenderPipeline.Pending> pending;
    private CompiledRenderPipeline compiled;

    //? if >=26.4 {
    PearlPipeline(RenderPipeline pipeline, RenderPassLayout.Subpass subpass, Executor executor, String steps) {
        this(pipeline, subpass, executor, steps, "sharp sky shader", "The sky draws from the baked image.");
    }

    PearlPipeline(RenderPipeline pipeline, RenderPassLayout.Subpass subpass, Executor executor, String name, String fallback) {
        this(pipeline, subpass, executor, "", name, fallback);
    }

    PearlPipeline(RenderPipeline pipeline, Executor executor, String steps) {
        this(pipeline, RenderPassLayouts.COLOR_ONLY.subpass(0), executor, steps);
    }

    PearlPipeline(RenderPipeline pipeline, Executor executor, String name, String fallback) {
        this(pipeline, RenderPassLayouts.COLOR_ONLY.subpass(0), executor, name, fallback);
    }

    private PearlPipeline(RenderPipeline pipeline, RenderPassLayout.Subpass subpass, Executor executor, String steps, String name, String fallback) {
        this.pipeline = pipeline;
        this.subpass = subpass;
        this.executor = executor;
        this.steps = steps;
        this.name = name;
        this.fallback = fallback;
    }
    //?} else {
    /*PearlPipeline(RenderPipeline pipeline, Executor executor, String steps) {
        this(pipeline, executor, steps, "sharp sky shader", "The sky draws from the baked image.");
    }

    PearlPipeline(RenderPipeline pipeline, Executor executor, String name, String fallback) {
        this(pipeline, executor, "", name, fallback);
    }

    private PearlPipeline(RenderPipeline pipeline, Executor executor, String steps, String name, String fallback) {
        this.pipeline = pipeline;
        this.executor = executor;
        this.steps = steps;
        this.name = name;
        this.fallback = fallback;
    }
    *///?}

    void close() {
        if (compiled != null) compiled.close();
        if (state == ShaderState.RUNNING) pending.thenAcceptAsync(PearlPipeline::closeLate, Minecraft.getInstance());
        compiled = null;
        pending = null;
        state = state.to(ShaderState.CLOSED);
    }

    ShaderState compile() {
        if (state == ShaderState.NOT_STARTED) start();
        if (state == ShaderState.RUNNING && pending.isDone()) finish();
        return state;
    }

    CompiledRenderPipeline get() {
        return compile().usable() ? compiled : null;
    }

    private void start() {
        state = state.to(ShaderState.RUNNING);
        try {
            //? if >=26.4 {
            pending = RenderSystem.getPipelineBuilder().compilePipeline(pipeline, subpass, new Source(pipeline, steps), executor);
            //?} else {
            /*pending = RenderSystem.getDevice().compilePipeline(pipeline, new Source(pipeline, steps), executor);
            *///?}
        } catch (IOException | RuntimeException e) {
            fail(e);
        }
    }

    private void finish() {
        CompletableFuture<CompiledRenderPipeline.Pending> done = pending;
        pending = null;
        try {
            compiled = done.join().finishCompile();
        } catch (RuntimeException e) {
            fail(e);
            return;
        }
        if (compiled == null) {
            fail(null);
        } else {
            state = state.to(ShaderState.READY);
            Albedo.get().platform().info("Compiled the " + name + " " + pipeline.getLocation());
        }
    }

    private void fail(Throwable e) {
        state = state.to(ShaderState.FAILED);
        compiled = null;
        Albedo.get().platform().warn("Cannot compile the " + name + " " + pipeline.getLocation() + ". " + fallback, e);
    }

    private static void closeLate(CompiledRenderPipeline.Pending pending) {
        try {
            CompiledRenderPipeline late = pending.finishCompile();
            if (late != null) late.close();
        } catch (RuntimeException ignored) {
            // The failed compile has nothing to free.
        }
    }

    private static final class Source implements ShaderSource {
        private final Map<ShaderType, String> shaders = new EnumMap<ShaderType, String>(ShaderType.class);

        Source(RenderPipeline pipeline, String steps) throws IOException {
            for (Map.Entry<ShaderType, Identifier> e : pipeline.getShaders().entrySet()) {
                Identifier id = e.getValue();
                // Fabric without Fabric API loads no mod assets, so the shaders of the mod come from its jar.
                String text = id.getNamespace().equals(Albedo.MOD_ID)
                        ? dev.albedo.core.shader.ShaderSource.read(id.getPath() + (e.getKey() == ShaderType.VERTEX ? ".vsh" : ".fsh"))
                        //? if >=26.4 {
                        : resource(id.withPrefix("shaders/").withSuffix(e.getKey().getExtension()));
                        //?} else {
                        /*: resource(e.getKey().idConverter().idToFile(id));
                        *///?}
                dev.albedo.core.shader.ShaderSource.Includes mod = SkyLayerSteps.includes(steps);
                shaders.put(e.getKey(), dev.albedo.core.shader.ShaderSource.inline(text, include -> include(include, mod)));
            }
        }

        private static String include(String id, dev.albedo.core.shader.ShaderSource.Includes mod) throws IOException {
            Identifier parsed = Identifier.parse(id);
            return parsed.getNamespace().equals(Albedo.MOD_ID) ? mod.read(parsed.toString()) : resource(parsed.withPrefix("shaders/include/"));
        }

        private static String resource(Identifier file) throws IOException {
            return Minecraft.getInstance().getResourceManager().getResourceOrThrow(file).readAllAsString();
        }

        @Override
        public String getShader(Identifier id, ShaderType type) {
            return shaders.get(type);
        }

        @Override
        public CachedIncludeSource getInclude(Identifier id) {
            return null;
        }

        @Override
        public void close() {}
    }
}
//?}

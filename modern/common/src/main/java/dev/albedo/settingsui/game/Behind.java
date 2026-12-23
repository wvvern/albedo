// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import com.mojang.blaze3d.pipeline.RenderTarget;
//? if >=1.17 {
import com.mojang.blaze3d.pipeline.TextureTarget;
//?}
import com.mojang.blaze3d.systems.RenderSystem;
import dev.albedo.settingsui.internal.port.Blur;
import dev.albedo.settingsui.internal.port.Surface;
import net.minecraft.client.Minecraft;
//? if >=26.4 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
//?} elif >=26.3 {
/*import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
*///?} elif >=1.21.5 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.FilterMode;
*///?} else {
/*import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
*///?}

final class Behind extends Blur<RenderTarget> {
    private final String name;
    private final Minecraft mc = Minecraft.getInstance();
    private boolean isDone;
    private boolean isImpossible;

    Behind(String namespace) {
        name = namespace + " settings";
    }

    boolean prepare(int width, int height, float deviation, boolean isSharp) {
        if (isImpossible) {
            free();
            return false;
        }
        isDone = false;
        attempt(() -> {
            use(width, height, deviation);
            keep(isSharp);
        });
        return !isImpossible;
    }

    void draw() {
        if (isDone || isImpossible) return;
        isDone = true;
        attempt(this::blur);
    }

    private void attempt(Runnable step) {
        try {
            step.run();
        } catch (RuntimeException | LinkageError problem) {
            isImpossible = true;
            org.apache.logging.log4j.LogManager.getLogger(name).warn("Blur backdrop unavailable; falling back to opaque window", problem);
        }
    }

    private RenderTarget picture(String texture) { return texture.equals(Surface.SHARP) ? sharp() : result(); }

    private RenderTarget game() {
        //? if >=26.2 {
        return mc.gameRenderer.mainRenderTarget();
        //?} else {
        /*return mc.getMainRenderTarget();
        *///?}
    }

    @Override protected void free(RenderTarget picture) { picture.destroyBuffers(); }

    //? if >=1.21.11 {
    net.minecraft.client.gui.render.TextureSetup texture(String name) {
        return net.minecraft.client.gui.render.TextureSetup.singleTexture(picture(name).getColorTextureView(),
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
    }
    //?} elif >=1.21.6 {
    /*net.minecraft.client.gui.render.TextureSetup texture(String name) {
        return net.minecraft.client.gui.render.TextureSetup.singleTexture(picture(name).getColorTextureView());
    }
    *///?} else {
    /*private final java.util.Map<String, Shown> shown = new java.util.HashMap<>();

    /^* For the list of textures of the game, which does not own it. ^/
    private static final class Shown extends net.minecraft.client.renderer.texture.AbstractTexture {
        final RenderTarget picture;

        Shown(RenderTarget picture) {
            this.picture = picture;
            //? if >=1.21.5
            texture = picture.getColorTexture();
        }

        @Override public void close() {}

        //? if >=1.21.2
        @Override public void setFilter(boolean blur, boolean mipmap) { super.setFilter(true, false); }

        //? if <1.21.5 {
        @Override public int getId() { return picture.getColorTextureId(); }

        @Override public void releaseId() {}
        //?}
        // Only some versions ask for this.
        public void load(net.minecraft.server.packs.resources.ResourceManager resources) {}
    }

    /^* Null when it is the same as before. ^/
    Shown newTexture(String name) {
        RenderTarget picture = picture(name);
        Shown known = shown.get(name);
        if (picture == null || known != null && known.picture == picture) return null;
        known = new Shown(picture);
        shown.put(name, known);
        return known;
    }
    *///?}

    //? if >=1.21.5 {
    private RenderPipeline pipeline;

    private RenderPipeline pipeline() {
        // Output opaque alpha regardless of main render target alpha.
        RenderPipeline.Builder copy = RenderPipeline.builder().withLocation("pipeline/" + name.replace(' ', '_')).withFragmentShader("core/blit_screen");
        //? if >=26.2 {
        return copy.withVertexShader("core/screenquad").withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.IN_SAMPLER)
            //? if >=26.4 {
            .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(java.util.Optional.empty(),
                com.mojang.renderpearl.api.pipeline.ColorTargetState.WRITE_COLOR)).build();
            //?} elif >=26.3 {
            /*.withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(java.util.Optional.empty(),
                com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, com.mojang.renderpearl.api.pipeline.ColorTargetState.WRITE_COLOR)).build();
            *///?} else {
            /*.withPrimitiveTopology(com.mojang.blaze3d.PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new com.mojang.blaze3d.pipeline.ColorTargetState(java.util.Optional.empty(), com.mojang.blaze3d.GpuFormat.RGBA8_UNORM,
                com.mojang.blaze3d.pipeline.ColorTargetState.WRITE_COLOR)).build();
            *///?}
        //?} elif >=26.1 {
        /*return copy.withVertexShader("core/screenquad").withSampler("InSampler")
            .withVertexFormat(com.mojang.blaze3d.vertex.DefaultVertexFormat.EMPTY, com.mojang.blaze3d.vertex.VertexFormat.Mode.TRIANGLES)
            .withColorTargetState(new com.mojang.blaze3d.pipeline.ColorTargetState(java.util.Optional.empty(),
                com.mojang.blaze3d.pipeline.ColorTargetState.WRITE_COLOR)).build();
        *///?} else {
        /*copy = copy.withSampler("InSampler").withoutBlend().withColorWrite(true, false).withDepthWrite(false)
            .withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST);
        //? if >=1.21.9 {
        return copy.withVertexShader("core/screenquad")
            .withVertexFormat(com.mojang.blaze3d.vertex.DefaultVertexFormat.EMPTY, com.mojang.blaze3d.vertex.VertexFormat.Mode.TRIANGLES).build();
        //?} else {
        /^return copy.withVertexShader("core/blit_screen")
            .withVertexFormat(com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS).build();
        ^///?}
        *///?}
    }

    @Override
    protected RenderTarget make(int width, int height) {
        //? if >=26.3 {
        RenderTarget made = new TextureTarget(name, width, height, com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, null);
        //?} elif >=26.2 {
        /*RenderTarget made = new TextureTarget(name, width, height, false, com.mojang.blaze3d.GpuFormat.RGBA8_UNORM);
        *///?} else {
        /*RenderTarget made = new TextureTarget(name, width, height, false);
        *///?}
        //? if >=26.2 {
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(made.getColorTexture(), new org.joml.Vector4f(0, 0, 0, 1));
        //?} else {
        /*RenderSystem.getDevice().createCommandEncoder().clearColorTexture(made.getColorTexture(), 0xFF000000);
        *///?}
        //? if <1.21.11
        /*made.setFilterMode(FilterMode.LINEAR);*/
        return made;
    }

    private void blur() {
        if (pipeline == null) pipeline = pipeline();
        //? if >=1.21.11 {
        run();
        //?} else {
        /*RenderTarget game = game();
        FilterMode before = game.filterMode;
        game.setFilterMode(FilterMode.LINEAR);
        try {
            run();
        } finally {
            game.setFilterMode(before);
        }
        *///?}
    }

    @Override
    protected void copy(RenderTarget from, RenderTarget to) {
        RenderTarget source = from == null ? game() : from;
        //? if >=26.4 {
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name,
            net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY, to.getColorTextureView(), java.util.Optional.empty())) {
            var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
            pass.setUniform("InSampler", source.getColorTextureView(), sampler);
            pass.draw(3, 1, 0, 0);
        }
        //?} elif >=26.2 {
        /*try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name, to.getColorTextureView(), java.util.Optional.empty())) {
            var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            //? if >=26.3 {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            pass.setUniform("InSampler", source.getColorTextureView(), sampler);
            //?} else {
            /^pass.setPipeline(pipeline);
            pass.bindTexture("InSampler", source.getColorTextureView(), sampler);
            ^///?}
            pass.draw(3, 1, 0, 0);
        }
        *///?} elif >=1.21.9 {
        /*try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name, to.getColorTextureView(),
            java.util.OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            //? if >=1.21.11 {
            pass.bindTexture("InSampler", source.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            //?} else {
            /^pass.bindSampler("InSampler", source.getColorTextureView());
            ^///?}
            pass.draw(0, 3);
        }
        *///?} else {
        /*var corners = RenderSystem.getSequentialBuffer(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
        var indices = corners.getBuffer(6);
        //? if >=1.21.6 {
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> name, to.getColorTextureView(),
            java.util.OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.bindSampler("InSampler", source.getColorTextureView());
        //?} else {
        /^try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(to.getColorTexture(), java.util.OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.bindSampler("InSampler", source.getColorTexture());
        ^///?}
            pass.setVertexBuffer(0, RenderSystem.getQuadVertexBuffer());
            pass.setIndexBuffer(indices, corners.type());
            //? if >=1.21.6 {
            pass.drawIndexed(0, 0, 6, 1);
            //?} else {
            /^pass.drawIndexed(0, 6);
            ^///?}
        }
        *///?}
    }
    //?} else {
    /*@Override
    protected RenderTarget make(int width, int height) {
        //? if >=1.21.2 {
        RenderTarget made = new TextureTarget(width, height, false);
        //?} elif >=1.17 {
        /^RenderTarget made = new TextureTarget(width, height, false, Minecraft.ON_OSX);
        ^///?} else {
        /^RenderTarget made = new RenderTarget(width, height, false, Minecraft.ON_OSX);
        ^///?}
        made.setFilterMode(GL11.GL_LINEAR);
        return made;
    }

    private static void fill(RenderTarget picture) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, picture.frameBufferId);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
    }

    private void blur() {
        try {
            run();
            // The pictures are not see-through, whatever the game left in its own.
            RenderSystem.colorMask(false, false, false, true);
            RenderSystem.clearColor(0, 0, 0, 1);
            fill(result());
            if (sharp() != null) fill(sharp());
            RenderSystem.colorMask(true, true, true, true);
        } finally {
            game().bindWrite(true);
        }
    }

    @Override
    protected void copy(RenderTarget from, RenderTarget to) {
        RenderTarget source = from == null ? game() : from;
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, source.width, source.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
    }
    *///?}
}

package dev.albedo.modern;

//? if device_sky || renderpearl {
//? if renderpearl {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//?} else {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
//? if device_chroma {
import com.mojang.blaze3d.textures.GpuSampler;
//?} else {
/^import com.mojang.blaze3d.opengl.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
^///?}
*///?}
import com.mojang.blaze3d.systems.RenderSystem;
import dev.albedo.core.Albedo;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.sky.SkyBakePlan;
import dev.albedo.core.sky.SkyGpuBake;
import dev.albedo.core.sky.SkyImage;

import java.util.function.Consumer;

final class DeviceSkyBake {
    interface Backend {
        ShaderState ready(SkyImage img);

        void ensureTerms(SkyImage img);

        void bindPass(RenderPass pass, SkyImage img);

        //? if device_chroma {
        void mip(RenderPass pass);

        void copy(RenderPass pass);
        //?}
    }

    private final Backend backend;
    private final SkyGpuBake bake = new SkyGpuBake();
    private GpuTexture bakedTexture;
    private GpuTextureView bakedFullView;
    private GpuTextureView[] bakedMipViews;
    private GpuBuffer bakeBlock;
    private long bakeBlockSerial = -1;
    private GpuBuffer tileBuffer;
    private SkyBakePlan bakedPlan;

    DeviceSkyBake(Backend backend) {
        this.backend = backend;
    }

    void releaseIfInactive(SkyImage img) {
        if (bake.releaseIfInactive(img)) release();
    }

    boolean pending(SkyImage img) {
        return bake.pendingFor(img);
    }

    GpuTextureView view(SkyImage img) {
        return bake.readyFor(img) ? bakedFullView : null;
    }

    GpuTextureView step(SkyImage img) {
        SkyGpuBake.Step step = bake.sync(img, DeviceApi.maxTextureSize());
        if (step.kind == SkyGpuBake.Step.Kind.RELEASE) {
            release();
            return null;
        }
        if (step.kind != SkyGpuBake.Step.Kind.BAKE) return view(img);
        ShaderState state = backend.ready(img);
        if (state == ShaderState.RUNNING) return null;
        if (state == ShaderState.FAILED) {
            fail();
            return null;
        }
        try {
            ensureTarget(step.plan);
            backend.ensureTerms(img);
            if (bakeBlockSerial != img.bakedSerial() || bakeBlock == null) {
                if (bakeBlock != null) bakeBlock.close();
                bakeBlock = null;
                bakeBlockSerial = -1;
                bakeBlock = DeviceApi.uniformBuffer("Albedo sky 8K block", img.program().block());
                bakeBlockSerial = img.bakedSerial();
            }
            GpuTextureView level0 = bakedMipViews != null ? bakedMipViews[0] : bakedFullView;
            try (RenderPass pass = DeviceApi.pass("Albedo sky 8K", level0, step.first)) {
                backend.bindPass(pass, img);
                pass.setUniform("AlbedoSky", bakeBlock);
                DeviceApi.draw(pass, tileBuffer, step.firstVertex(), step.vertexCount());
            }
            if (step.last) generateMips(step.plan);
            bake.advance(step.endTile);
        } catch (RuntimeException e) {
            Albedo.get().platform().warn("Cannot bake 8K sky; falling back to baked sky texture.", e);
            fail();
            return null;
        }
        return view(img);
    }

    private void ensureTarget(SkyBakePlan plan) {
        if (plan.equals(bakedPlan) && bakedTexture != null) return;
        release();
        var device = RenderSystem.getDevice();
        bakedTexture = DeviceApi.texture("Albedo sky 8K",
                GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                plan.width(), plan.height(), plan.mipLevels());
        bakedFullView = device.createTextureView(bakedTexture);
        //? if device_chroma {
        bakedMipViews = new GpuTextureView[plan.mipLevels()];
        for (int level = 0; level < plan.mipLevels(); level++) bakedMipViews[level] = device.createTextureView(bakedTexture, level, 1);
        //?}
        tileBuffer = DeviceApi.vertexBuffer("Albedo sky tiles", plan.tileVertices());
        bakedPlan = plan;
    }

    private void generateMips(SkyBakePlan plan) {
        //? if device_chroma {
        int levels = bakedMipViews.length;
        if (levels <= 1) return;
        var device = RenderSystem.getDevice();
        GpuSampler nearest = DeviceApi.nearest();
        // Start from bakedFullView so GlCommandEncoder keeps GL_TEXTURE_MAX_LEVEL = levels - 1 on mutable GL textures.
        GpuTexture prevTex = null;
        GpuTextureView prevView = bakedFullView;
        try {
            for (int level = 1; level < levels; level++) {
                if (level == levels - 1 && prevTex != null) {
                    blit("Albedo sky mip", prevView, bakedMipViews[level], nearest, backend::mip);
                    break;
                }
                GpuTexture nextTex = DeviceApi.texture("Albedo sky mip",
                        GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                        bakedTexture.getWidth(level), bakedTexture.getHeight(level), 1);
                GpuTextureView nextView = null;
                try {
                    nextView = device.createTextureView(nextTex);
                    blit("Albedo sky mip", prevView, nextView, nearest, backend::mip);
                } finally {
                    GpuTexture oldTex = prevTex;
                    GpuTextureView oldView = prevView;
                    prevTex = nextTex;
                    prevView = nextView;
                    closeScratch(oldView, oldTex);
                }
                blit("Albedo sky mip copy", prevView, bakedMipViews[level], nearest, backend::copy);
            }
        } finally {
            closeScratch(prevView, prevTex);
        }
        //?} else {
        /*int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GlStateManager._bindTexture(DeviceApi.glId(bakedTexture));
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, plan.mipLevels() - 1);
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        } finally {
            GlStateManager._bindTexture(previous);
            GlStateManager._activeTexture(active);
        }
        *///?}
    }

    //? if device_chroma {
    private static void blit(String label, GpuTextureView source, GpuTextureView target, GpuSampler nearest,
                             Consumer<RenderPass> setPipeline) {
        try (RenderPass pass = DeviceApi.pass(label, target, true)) {
            setPipeline.accept(pass);
            DeviceApi.bindTexture(pass, "AlbedoSource", source, nearest);
            DeviceApi.draw(pass, 3);
        }
    }

    private static void closeScratch(GpuTextureView view, GpuTexture tex) {
        if (tex == null) return;
        if (view != null) view.close();
        tex.close();
    }
    //?}

    private void fail() {
        bake.fail();
        release();
    }

    private void release() {
        if (bakedMipViews != null) {
            for (GpuTextureView v : bakedMipViews) if (v != null) v.close();
            bakedMipViews = null;
        }
        if (bakedFullView != null) bakedFullView.close();
        if (bakedTexture != null) bakedTexture.close();
        if (bakeBlock != null) bakeBlock.close();
        if (tileBuffer != null) tileBuffer.close();
        bakedFullView = null;
        bakedTexture = null;
        bakeBlock = null;
        bakeBlockSerial = -1;
        tileBuffer = null;
        bakedPlan = null;
    }
}
//?}

package dev.albedo.modern;

//? if device_sky || renderpearl {
//? if renderpearl {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//?} else {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
*///?}
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.albedo.core.Albedo;
import dev.albedo.core.DevMode;
import dev.albedo.core.sky.SkyScale;

import java.util.function.Consumer;

// Draws the sharp sky into a target smaller than the main one and enlarges it onto the pixels that the world left empty, so
// that the outline of the world keeps the full resolution.
final class DeviceSkyScale {
    interface Backend {
        boolean ready();

        void mask(RenderPass pass);

        void enlarge(RenderPass pass);
    }

    private final Backend backend;
    private GpuTexture color;
    private GpuTexture depth;
    private GpuTextureView colorView;
    private GpuTextureView depthView;
    private GpuBuffer block;
    private int targetWidth, targetHeight, mainWidth, mainHeight;
    private boolean failed;
    private boolean drawn;

    DeviceSkyScale(Backend backend) {
        this.backend = backend;
    }

    // Frees the target when the last frame drew no scaled sky. A failure holds until the setting is back at 100 %.
    void frameStart() {
        if (!drawn) release();
        drawn = false;
        if (!SkyScale.applies(percent())) failed = false;
    }

    boolean wanted() {
        return !failed && SkyScale.applies(percent());
    }

    private static int percent() {
        return Albedo.currentPolicy().skyScale();
    }

    // Draws the sky into the small target while no pass is open, and returns false when the sky must draw at full resolution.
    boolean draw(RenderTarget main, GpuBuffer vertices, Consumer<RenderPass> sky) {
        if (!wanted()) return false;
        try {
            if (!backend.ready()) {
                failed = true;
                return false;
            }
            ensureTarget(main);
            try (RenderPass pass = DeviceApi.pass("Albedo scaled sky", colorView, depthView, true)) {
                if (SkyScale.masks(percent())) {
                    backend.mask(pass);
                    pass.setUniform("AlbedoScale", block);
                    DeviceApi.bindClamped(pass, "AlbedoDepth", main.getDepthTextureView(), FilterMode.NEAREST);
                    DeviceApi.drawFull(pass, vertices);
                }
                sky.accept(pass);
            }
        } catch (RuntimeException e) {
            Albedo.get().platform().warn("Cannot draw the scaled sky. The sky draws at full resolution.", e);
            failed = true;
            release();
            return false;
        }
        drawn = true;
        DevMode.hookRan(ModernHooks.SKY_SCALED);
        return true;
    }

    // Adds the small image to the frame, in a pass on the main target, after draw returned true.
    void enlarge(RenderPass pass, GpuBuffer vertices) {
        backend.enlarge(pass);
        pass.setUniform("AlbedoScale", block);
        DeviceApi.bindClamped(pass, "AlbedoScaled", colorView, FilterMode.LINEAR);
        DeviceApi.drawFull(pass, vertices);
    }

    private void ensureTarget(RenderTarget main) {
        int width = SkyScale.size(main.width, percent());
        int height = SkyScale.size(main.height, percent());
        if (block != null && targetWidth == width && targetHeight == height && mainWidth == main.width && mainHeight == main.height) return;
        release();
        var device = RenderSystem.getDevice();
        color = DeviceApi.texture("Albedo scaled sky", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, width, height, 1);
        colorView = device.createTextureView(color);
        // The pipelines of the sky are built for the depth format of the main target.
        depth = device.createTexture(() -> "Albedo scaled sky depth", GpuTexture.USAGE_RENDER_ATTACHMENT,
                main.getDepthTexture().getFormat(), width, height, 1, 1);
        depthView = device.createTextureView(depth);
        targetWidth = width;
        targetHeight = height;
        mainWidth = main.width;
        mainHeight = main.height;
        block = DeviceApi.uniformBuffer("Albedo sky scale block", SkyScale.block(width, height, mainWidth, mainHeight));
    }

    private void release() {
        if (colorView != null) colorView.close();
        if (color != null) color.close();
        if (depthView != null) depthView.close();
        if (depth != null) depth.close();
        if (block != null) block.close();
        colorView = null;
        color = null;
        depthView = null;
        depth = null;
        block = null;
    }
}
//?}

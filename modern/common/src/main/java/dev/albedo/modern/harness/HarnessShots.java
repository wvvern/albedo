package dev.albedo.modern.harness;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import dev.albedo.core.dev.Harness;
import dev.albedo.modern.NativeImagePixels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** Reads the frame of the game for the test harness. */
public final class HarnessShots {
    private HarnessShots() {}

    /** Gives the pixels of the frame to {@code done}, on the thread that reads the frame. */
    public static void pixels(Harness.FramePixels done) {
        frame(image -> pixels(image, done));
    }

    /** Reads the frame into an image, which {@code use} must close. */
    private static void frame(java.util.function.Consumer<NativeImage> use) {
        Minecraft mc = Minecraft.getInstance();
        //? if >=26.2 {
        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        //?} else {
        /*RenderTarget target = mc.getMainRenderTarget();
        *///?}
        //? if >=1.21.5 {
        Screenshot.takeScreenshot(target, use);
        //?} elif >=1.17 {
        /*use.accept(Screenshot.takeScreenshot(target));
        *///?} else {
        /*use.accept(Screenshot.takeScreenshot(mc.getWindow().getWidth(), mc.getWindow().getHeight(), target));
        *///?}
    }

    private static void pixels(NativeImage image, Harness.FramePixels done) {
        try (NativeImage owned = image) {
            done.accept(owned.getWidth(), owned.getHeight(), argb(owned));
        }
    }

    /** All pixels of an image as ARGB, row by row from the top. */
    public static int[] argb(NativeImage image) {
        NativeImagePixels pixels = new NativeImagePixels(image);
        int w = pixels.width(), h = pixels.height();
        int[] argb = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) argb[y * w + x] = pixels.getArgb(x, y);
        }
        return argb;
    }
}

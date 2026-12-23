package dev.albedo.modern;

//? if >=1.21.6 {
import com.mojang.blaze3d.platform.NativeImage;
import dev.albedo.core.sky.SkyImage;
//? if >=26.4 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.TextureResources;
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}

final class BakedSkyTexture {
    //? if >=26.4 {
    private static TextureResources texture;
    //?} else {
    /*private static DynamicTexture texture;
    *///?}
    private static long uploaded = -1;

    private BakedSkyTexture() {}

    //? if >=26.4 {
    static GpuTextureView currentView() {
        return texture == null ? null : texture.textureView();
    }

    static TextureResources upload(SkyImage img) {
        boolean recreate = texture == null || texture.texture().getWidth(0) != img.width() || texture.texture().getHeight(0) != img.height();
        if (!recreate && uploaded == img.bakedSerial()) return texture;
        try (NativeImage image = new NativeImage(img.width(), img.height(), false)) {
            new NativeImagePixels(image).setAll(img.argb());
            if (recreate) {
                if (texture != null) texture.close();
                texture = TextureResources.from2dImage(() -> "Albedo sky", image);
            } else {
                image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
            }
        }
        uploaded = img.bakedSerial();
        return texture;
    }
    //?} else {
    /*//? if renderpearl {
    static com.mojang.renderpearl.api.textures.GpuTextureView currentView() {
        return texture == null ? null : texture.getTextureView();
    }
    //?}

    static DynamicTexture upload(SkyImage img) {
        if (texture == null || texture.getPixels().getWidth() != img.width() || texture.getPixels().getHeight() != img.height()) {
            if (texture != null) texture.close();
            texture = new DynamicTexture(() -> "Albedo sky", new NativeImage(img.width(), img.height(), false));
            uploaded = -1;
        }
        if (uploaded != img.bakedSerial()) {
            new NativeImagePixels(texture.getPixels()).setAll(img.argb());
            texture.upload();
            uploaded = img.bakedSerial();
        }
        return texture;
    }
    *///?}
}
//?}

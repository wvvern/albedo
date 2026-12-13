package dev.albedo.modern;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.ui.CanvasImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The textures of the images that the editor draws, one for each id and size, which stay until the screen closes because
 * the game draws the GUI after this frame's calls.
 */
final class CanvasImages {
    /** The serial of the image in each registered texture. */
    private final Map<String, Long> serials = new HashMap<String, Long>();

    //? if >=1.21.11 {
    static Identifier id(String key) {
        return ModIds.id("gui/" + key);
    }
    //?} else {
    /*static ResourceLocation id(String key) {
        return ModIds.id("gui/" + key);
    }
    *///?}

    /** Registers the texture of {@code id} with the pixels of {@code img}, and returns its key for {@link #id}. */
    String prepare(String id, CanvasImage img) {
        String key = (id + "_" + img.width() + "x" + img.height()).toLowerCase(Locale.ROOT);
        Long serial = serials.get(key);
        if (serial == null || serial != img.serial()) {
            int[] argb = new int[img.argb().length];
            for (int i = 0; i < argb.length; i++) argb[i] = img.argb()[i] | 0xFF000000;
            PixelBuffer.Heap pixels = new PixelBuffer.Heap(img.width(), img.height(), argb);
            if (serial == null) {
                TextureUploads.register("gui/" + key, pixels);
            } else {
                DynamicTexture texture = (DynamicTexture) TextureUploads.registered(id(key));
                TextureUploads.write(pixels, texture.getPixels());
                texture.upload();
            }
            serials.put(key, img.serial());
        }
        return key;
    }

    void close() {
        for (String key : serials.keySet()) TextureUploads.close(id(key));
        serials.clear();
    }
}

package dev.albedo.legacy;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.TextureStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;

public final class DownloadedTextureUpload implements TextureStore.Upload {
    public interface State {
        void albedo$tag(ResourceLocation location, String name);

        ResourceLocation albedo$location();

        String albedo$name();

        boolean albedo$uploaded();

        void albedo$setImage(BufferedImage image);
    }

    private final ThreadDownloadImageData texture;
    private final ResourceLocation location;

    DownloadedTextureUpload(ThreadDownloadImageData texture, ResourceLocation location) {
        this.texture = texture;
        this.location = location;
    }

    @Override
    public boolean upload(PixelBuffer pixels) {
        if (Minecraft.getMinecraft().getTextureManager().getTexture(location) != texture) return false; // deleted
        State state = (State) texture;
        BufferedImage image = BufferedImagePixels.toImage(pixels);
        if (!state.albedo$uploaded()) {
            state.albedo$setImage(image);
            return true;
        }
        int glId = ((SimpleTextureUpload.State) texture).albedo$glTextureId();
        if (glId == -1) return false;
        int baseId = OptiFine.baseTextureId(texture, glId);
        if (baseId <= 0) return false;
        LegacyGl.withTexture0(baseId, () -> TextureUtil.uploadTextureImageSub(baseId, image, 0, 0, false, false));
        return true;
    }
}

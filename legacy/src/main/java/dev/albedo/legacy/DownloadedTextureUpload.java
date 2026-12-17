package dev.albedo.legacy;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.TextureStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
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
        // A reload cannot change a downloaded skin, so with shaders the store forgets it and it keeps its look.
        if (OptiFine.shaders()) return false;
        State state = (State) texture;
        BufferedImage image = BufferedImagePixels.toImage(pixels);
        if (!state.albedo$uploaded()) {
            state.albedo$setImage(image);
            return true;
        }
        int id = ((SimpleTextureUpload.State) texture).albedo$glTextureId();
        if (id == -1) return false;
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        TextureUtil.uploadTextureImageSub(id, image, 0, 0, false, false);
        return true;
    }
}

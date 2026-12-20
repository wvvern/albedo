package dev.albedo.legacy;

import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.TextureStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;

public final class SimpleTextureUpload implements TextureStore.Upload {
    public interface State {
        int albedo$glTextureId();

        boolean albedo$blur();

        boolean albedo$clamp();

        Object albedo$load();
    }

    private final SimpleTexture texture;
    private final ResourceLocation location;

    SimpleTextureUpload(SimpleTexture texture, ResourceLocation location) {
        this.texture = texture;
        this.location = location;
    }

    @Override
    public boolean gpuHue() {
        return LegacyChroma.gpuHue(location);
    }

    @Override
    public boolean upload(PixelBuffer pixels) {
        State state = (State) texture;
        int glId = state.albedo$glTextureId();
        if (Minecraft.getMinecraft().getTextureManager().getTexture(location) != texture || glId == -1) {
            return false; // a reload or a resource pack change replaced it
        }
        int baseId = OptiFine.baseTextureId(texture, glId);
        if (OptiFine.shaders() && (OptiFine.shadersUnknown() || baseId <= 0)) {
            throw new IllegalStateException("OptiFine shader texture id unavailable");
        }
        if (baseId <= 0) return false;
        if (gpuHue()) LegacyChroma.restore();
        BufferedImage image = BufferedImagePixels.toImage(pixels);
        LegacyGl.withTexture0(baseId, () -> TextureUtil.uploadTextureImageSub(baseId, image, 0, 0,
                state.albedo$blur(), state.albedo$clamp()));
        return true;
    }
}

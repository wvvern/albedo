package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.ChromaHost;
import dev.albedo.core.shader.ShaderState;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.texture.ChromaTexels;
import dev.albedo.legacy.mixin.TextureMapAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class LegacyChroma {
    private static final String BLOCK_ATLAS = "the block atlas";
    private static final ResourceLocation SIGN = new ResourceLocation("textures/entity/sign.png");

    private static final ChromaFrames<AbstractTexture> FRAMES = new ChromaFrames<AbstractTexture>(new Backend(), ChromaHost.INSTANCE);
    private static boolean lastMultiTexture;

    private LegacyChroma() {}

    static boolean gpuHue() {
        return FRAMES.gpuHue();
    }

    static boolean gpuHue(ResourceLocation location) {
        return location.equals(SIGN) && gpuHue();
    }

    public static void frameStart() {
        Albedo albedo = Albedo.get();
        if (albedo == null || FRAMES.broken()) return;
        // The pass cannot reach the texture of each sprite that OptiFine Multitexture draws, so Chroma is then off.
        boolean multiTexture = OptiFine.multiTexture();
        if (multiTexture != lastMultiTexture) {
            lastMultiTexture = multiTexture;
            albedo.chromaGpu(!multiTexture);
        }
        FRAMES.frameStart(LegacyChroma::textures);
    }

    public static void frameEnd() {
        FRAMES.frameEnd();
    }

    public static void restore() {
        FRAMES.restore();
    }

    static Map<Object, TextureMap> atlases() {
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        return atlas == null ? Collections.<Object, TextureMap>emptyMap() : Collections.<Object, TextureMap>singletonMap(BLOCK_ATLAS, atlas);
    }

    private static Map<Object, AbstractTexture> textures() {
        Map<Object, AbstractTexture> out = new LinkedHashMap<Object, AbstractTexture>(atlases());
        ITextureObject sign = Minecraft.getMinecraft().getTextureManager().getTexture(SIGN);
        if (sign instanceof SimpleTexture) out.put(SIGN, (SimpleTexture) sign);
        return out;
    }

    static Object layout(AbstractTexture texture) {
        if (!(texture instanceof TextureMap)) return ((SimpleTextureUpload.State) texture).albedo$load();
        TextureMap atlas = (TextureMap) texture;
        for (TextureAtlasSprite sprite : ((TextureMapAccessor) atlas).albedo$sprites().values()) {
            if (sprite != atlas.getMissingSprite()) return sprite;
        }
        return atlas;
    }

    private static final class Backend implements ChromaFrames.Backend<AbstractTexture> {
        private LegacyChromaTarget.Program program;
        private LegacyChromaTarget.CopyProgram copy;

        @Override
        public ShaderState compile() {
            if (program == null) program = new LegacyChromaTarget.Program();
            if (!program.ready()) return ShaderState.FAILED;
            if (copy == null) copy = new LegacyChromaTarget.CopyProgram(program);
            return copy.ready() ? ShaderState.READY : ShaderState.FAILED;
        }

        @Override
        public ChromaFrames.Size size(AbstractTexture texture) {
            return LegacyChromaTarget.sizeOf(texture);
        }

        @Override
        public ChromaFrames.Target<AbstractTexture> create(AbstractTexture texture, ChromaFrames.Size size) {
            return new LegacyChromaTarget(program, copy, texture.getGlTextureId(), size);
        }

        @Override
        public Object layout(AbstractTexture texture) {
            return LegacyChroma.layout(texture);
        }

        @Override
        public void sprites(String name, AbstractTexture texture, ChromaTexels.Atlas texels) {
            if (!(texture instanceof TextureMap)) {
                ChromaFrames.Size size = size(texture);
                texels.sprite(name, 0, 0, size.width, size.height, 0);
                return;
            }
            for (TextureAtlasSprite sprite : ((TextureMapAccessor) texture).albedo$sprites().values()) {
                texels.sprite(sprite.getIconName(), sprite.getOriginX(), sprite.getOriginY(), sprite.getIconWidth(), sprite.getIconHeight(), 0);
            }
        }
    }
}

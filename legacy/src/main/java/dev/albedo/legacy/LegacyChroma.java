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

/**
 * The Chroma pass of the block atlas and of the signs on 1.8.9 and 1.12.2 with an OpenGL 2.0 program and a framebuffer, with the schedule of
 * {@link ChromaFrames}.
 */
public final class LegacyChroma {
    private static final String BLOCK_ATLAS = "the block atlas";
    /** The only texture without an atlas that has a rainbow on later versions, which draw the signs from an atlas. */
    private static final ResourceLocation SIGN = new ResourceLocation("textures/entity/sign.png");

    private static final ChromaFrames<AbstractTexture> FRAMES = new ChromaFrames<AbstractTexture>(new Backend(), ChromaHost.INSTANCE);
    /** The OptiFine Multitexture setting of the last frame, with which the blocks draw from a texture of each sprite. */
    private static boolean lastMultiTexture;

    private LegacyChroma() {}

    /** Whether the pass adds the hue of the moving sprites of the block atlas. */
    static boolean gpuHue() {
        return FRAMES.gpuHue();
    }

    /** The same for a texture without an atlas. */
    static boolean gpuHue(ResourceLocation location) {
        return location.equals(SIGN) && gpuHue();
    }

    /** Draws the colors of this frame into the atlas, before the frame draws anything. */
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

    /** The end of a frame, after the harness saw it. */
    public static void frameEnd() {
        FRAMES.frameEnd();
    }

    /** Gives the atlas back its painted colors before Albedo or the game writes new sprites into it. */
    public static void restore() {
        FRAMES.restore();
    }

    /** The block atlas by its name, or no atlas before the game made it. */
    static Map<Object, TextureMap> atlases() {
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        return atlas == null ? Collections.<Object, TextureMap>emptyMap() : Collections.<Object, TextureMap>singletonMap(BLOCK_ATLAS, atlas);
    }

    /** The atlas, and the signs after the game drew one. */
    private static Map<Object, AbstractTexture> textures() {
        Map<Object, AbstractTexture> out = new LinkedHashMap<Object, AbstractTexture>(atlases());
        ITextureObject sign = Minecraft.getMinecraft().getTextureManager().getTexture(SIGN);
        if (sign instanceof SimpleTexture) out.put(SIGN, (SimpleTexture) sign);
        return out;
    }

    /**
     * A token that a reload changes, which can put new colors into the same object and the same GL texture: for an atlas the first sprite
     * but not the missing one, which lives as long as the atlas.
     */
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

        @Override
        public ShaderState compile() {
            if (program == null) program = new LegacyChromaTarget.Program();
            return program.ready() ? ShaderState.READY : ShaderState.FAILED;
        }

        @Override
        public ChromaFrames.Size size(AbstractTexture texture) {
            return LegacyChromaTarget.sizeOf(program == null ? 0 : program.framebuffer(), texture);
        }

        @Override
        public ChromaFrames.Target<AbstractTexture> create(AbstractTexture texture, ChromaFrames.Size size) {
            return new LegacyChromaTarget(program, texture.getGlTextureId(), size);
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

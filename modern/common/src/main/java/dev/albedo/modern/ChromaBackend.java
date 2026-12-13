package dev.albedo.modern;

import dev.albedo.core.texture.AtlasPaths;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.texture.ChromaTexels;
import dev.albedo.modern.mixin.TextureAtlasAccessor;
//? if >=1.21.11 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
//?}
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** The GPU work of the Chroma pass on one version: the atlas textures that it turns. */
interface ChromaBackend extends ChromaFrames.Backend<TextureAtlas> {
    interface Target extends ChromaFrames.Target<TextureAtlas> {}

    @Override
    Target create(TextureAtlas atlas, ChromaFrames.Size size);

    /**
     * The sprite map of the atlas, because 1.21.1 uploads a reloaded atlas of the same size into the same GL texture, and
     * the atlas gets a new map in each upload.
     */
    @Override
    default Object layout(TextureAtlas atlas) {
        return ((TextureAtlasAccessor) atlas).albedo$texturesByName();
    }

    /**
     * The linear filters and the RGSS samples of the game read less than two texels beside a sprite in each mip level, and only
     * anisotropic filters read the whole border, which no version before 1.21.11 has.
     */
    @Override
    default int reach() {
        //? if >=1.21.11 {
        return Minecraft.getInstance().options.textureFiltering().get() == TextureFilteringMethod.ANISOTROPIC ? ChromaTexels.Atlas.WHOLE_BORDER : 2;
        //?} else {
        /*return ChromaTexels.Atlas.WHOLE_BORDER;
        *///?}
    }

    @Override
    default void sprites(String atlasName, TextureAtlas atlas, ChromaTexels.Atlas texels) {
        Set<TextureAtlasSprite> moving = Collections.newSetFromMap(new IdentityHashMap<>());
        for (TextureAtlasSprite sprite : ((TextureAtlasAccessor) atlas).albedo$texturesByName().values()) {
            SpriteAccess access = SpriteAccess.of(sprite);
            boolean moves = texels.sprite(AtlasPaths.spriteLocation(atlasName, access.name()), SpriteAccess.x(sprite), SpriteAccess.y(sprite), access.width(), access.height(),
                    SpriteAccess.padding(sprite, texels.width()));
            if (moves) moving.add(sprite);
        }
        ChromaAtlases.movingSprites(atlasName, moving);
    }
}

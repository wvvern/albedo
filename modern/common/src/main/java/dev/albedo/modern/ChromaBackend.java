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

interface ChromaBackend extends ChromaFrames.Backend<TextureAtlas> {
    interface Target extends ChromaFrames.Target<TextureAtlas> {}

    @Override
    Target create(TextureAtlas atlas, ChromaFrames.Size size);

    @Override
    default Object layout(TextureAtlas atlas) {
        return ChromaAtlases.layout(atlas);
    }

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

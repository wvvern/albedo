package dev.albedo.legacy;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class OptiFine {
    private static final Method IS_SHADERS = method(type("Config"), "isShaders");
    private static final Method IS_SKY_ENABLED = method(type("Config"), "isSkyEnabled");
    private static final Method IS_MULTI_TEXTURE = method(type("Config"), "isMultiTexture");
    private static final Field SPRITE_SINGLE = field(TextureAtlasSprite.class, "spriteSingle");
    private static final Field SPRITE_TEXTURE = field(TextureAtlasSprite.class, "glSpriteTextureId");
    private static final Method BIND_SPRITE_TEXTURE = method(TextureAtlasSprite.class, "bindSpriteTexture");

    private OptiFine() {}

    static boolean shaders() {
        if (IS_SHADERS == null) return false;
        try {
            return (Boolean) IS_SHADERS.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true; // unknown: the caller falls back to a resource reload
        }
    }

    static boolean drawsSky() {
        if (shaders()) return false;
        if (IS_SKY_ENABLED == null) return true;
        try {
            return (Boolean) IS_SKY_ENABLED.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false; // unknown: the vanilla sky draws
        }
    }

    static boolean multiTexture() {
        if (IS_MULTI_TEXTURE == null) return false;
        try {
            return (Boolean) IS_MULTI_TEXTURE.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true; // unknown: the Chroma colors stay still, which shows in the single copies too
        }
    }

    static TextureAtlasSprite spriteSingle(TextureAtlasSprite sprite) throws IllegalAccessException {
        return SPRITE_SINGLE == null ? null : (TextureAtlasSprite) SPRITE_SINGLE.get(sprite);
    }

    static boolean bindSpriteTexture(TextureAtlasSprite sprite) throws ReflectiveOperationException {
        if (SPRITE_TEXTURE == null || BIND_SPRITE_TEXTURE == null || SPRITE_TEXTURE.getInt(sprite) < 0) return false;
        BIND_SPRITE_TEXTURE.invoke(sprite);
        return true;
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName(name, false, OptiFine.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    private static Field field(Class<?> owner, String name) {
        try {
            return owner == null ? null : owner.getField(name);
        } catch (NoSuchFieldException | RuntimeException e) {
            return null;
        }
    }

    private static Method method(Class<?> owner, String name) {
        try {
            return owner == null ? null : owner.getMethod(name);
        } catch (NoSuchMethodException | RuntimeException e) {
            return null;
        }
    }
}

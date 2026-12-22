package dev.albedo.legacy;

import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Reads the state of an installed OptiFine, which has no public API, so it looks the names up. */
final class OptiFine {
    private enum ShadersState {
        OFF,
        ON,
        UNKNOWN
    }

    private static final boolean PRESENT = OptiFine.class.getClassLoader().getResource("optifine/OptiFineForgeTweaker.class") != null;
    private static final Class<?> CONFIG = PRESENT ? firstType("Config", "net.minecraft.src.Config", "net.optifine.Config") : null;
    private static final Class<?> SHADERS = PRESENT ? firstType("net.optifine.shaders.Shaders", "shadersmod.client.Shaders") : null;
    private static final Method IS_SHADERS = method(CONFIG, "isShaders");
    private static final Method IS_SKY_ENABLED = method(CONFIG, "isSkyEnabled");
    private static final Method IS_MULTI_TEXTURE = method(CONFIG, "isMultiTexture");
    private static final Field IS_SHADOW_PASS = field(SHADERS, "isShadowPass");
    private static final Field IS_SHADERS_SPRITE = PRESENT ? field(TextureAtlasSprite.class, "isShadersSprite") : null;
    private static final Field MULTI_TEX = PRESENT ? field(AbstractTexture.class, "multiTex") : null;
    private static final Field MULTI_TEX_BASE = field(MULTI_TEX == null ? null : MULTI_TEX.getType(), "base");
    private static final Field SPRITE_SINGLE = PRESENT ? field(TextureAtlasSprite.class, "spriteSingle") : null;
    private static final Field SPRITE_TEXTURE = PRESENT ? field(TextureAtlasSprite.class, "glSpriteTextureId") : null;

    private OptiFine() {}

    private static ShadersState shadersState() {
        if (IS_SHADERS == null) return ShadersState.OFF;
        try {
            return (Boolean) IS_SHADERS.invoke(null) ? ShadersState.ON : ShadersState.OFF;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return ShadersState.UNKNOWN;
        }
    }

    static boolean shaders() {
        return shadersState() != ShadersState.OFF;
    }

    static boolean shadersUnknown() {
        return shadersState() == ShadersState.UNKNOWN;
    }

    static boolean isShadowPass() {
        if (IS_SHADOW_PASS == null) return false;
        try {
            return IS_SHADOW_PASS.getBoolean(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    static boolean isShadersSprite(TextureAtlasSprite sprite) {
        if (IS_SHADERS_SPRITE == null || sprite == null) return false;
        try {
            return IS_SHADERS_SPRITE.getBoolean(sprite);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    static int baseTextureId(AbstractTexture texture, int glTextureId) {
        ShadersState state = shadersState();
        if (state == ShadersState.OFF) return glTextureId;
        if (state == ShadersState.UNKNOWN) return -1;
        if (texture == null || MULTI_TEX == null || MULTI_TEX_BASE == null) return glTextureId;
        try {
            Object multiTex = MULTI_TEX.get(texture);
            return multiTex == null ? glTextureId : MULTI_TEX_BASE.getInt(multiTex);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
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

    static int spriteTextureId(TextureAtlasSprite sprite) throws IllegalAccessException {
        return SPRITE_TEXTURE == null ? -1 : SPRITE_TEXTURE.getInt(sprite);
    }

    private static Class<?> firstType(String... names) {
        for (String name : names) {
            Class<?> found = type(name);
            if (found != null) return found;
        }
        return null;
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName(name, false, OptiFine.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    private static Field field(Class<?> owner, String name) {
        if (owner == null) return null;
        try {
            return owner.getField(name);
        } catch (NoSuchFieldException e) {
            try {
                Field declared = owner.getDeclaredField(name);
                declared.setAccessible(true);
                return declared;
            } catch (NoSuchFieldException | RuntimeException ex) {
                return null;
            }
        } catch (RuntimeException e) {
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

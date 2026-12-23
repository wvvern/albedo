package dev.albedo.modern;

import com.mojang.blaze3d.platform.NativeImage;
import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.TextureStore;
import dev.albedo.modern.mixin.TextureManagerAccessor;
//? if >=26.4 {
import com.mojang.blaze3d.systems.RenderSystem;
import dev.albedo.modern.mixin.TextureManagerEntryAccessor;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import java.util.HashMap;
import java.util.Map;
//?} else {
/*import dev.albedo.modern.mixin.TextureUploadInvoker;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.List;

final class TextureUploads {
    private TextureUploads() {}

    static final class Pending {
        final TextureAtlas atlas;
        final TextureAtlasSprite sprite;
        private final SpriteAccess access;
        private final PixelBuffer pixels;

        Pending(TextureAtlas atlas, TextureAtlasSprite sprite, SpriteAccess access, PixelBuffer pixels) {
            this.atlas = atlas;
            this.sprite = sprite;
            this.access = access;
            this.pixels = pixels;
        }

        void repaint() {
            write(pixels, access.image());
            access.remip(sprite);
        }
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    //? if >=26.4
    private static final Map<Object, TextureResources> OWNED = new HashMap<>();

    static TextureStore.Upload sprite(Object atlasId, SpriteAccess access) {
        return new TextureStore.Upload() {
            @Override
            public boolean upload(PixelBuffer pixels) {
                TextureAtlas atlas = registeredAtlas(atlasId);
                if (atlas == null) return false;
                TextureAtlasSprite sprite = access.in(atlas);
                if (sprite == null) return false;
                NativeImage original = access.image();
                if (original.getWidth() != pixels.width() || original.getHeight() != pixels.height()) return false;
                PENDING.add(new Pending(atlas, sprite, access, pixels));
                return true;
            }

            @Override
            public boolean gpuHue() {
                return ChromaAtlases.gpuHue(atlasId);
            }
        };
    }

    static boolean pending() {
        return !PENDING.isEmpty();
    }

    static void flush() {
        try {
            //? if >=1.21.11 {
            DeviceAtlasUpload.upload(PENDING);
            //?} else {
            /*GlAtlasUpload.upload(PENDING);
            *///?}
        } finally {
            PENDING.clear();
        }
        redrawItemIcons();
    }

    /**
     * Makes the screens draw their item icons again: from 1.21.6 the game draws each icon once into an item atlas and
     * draws it again only when the GUI scale changes, so a scale of 0 makes the next frame draw every icon with the new pixels.
     */
    private static void redrawItemIcons() {
        //? if >=1.21.6 {
        Object gui = ((dev.albedo.modern.mixin.GameRendererAccessor) Minecraft.getInstance().gameRenderer).albedo$guiRenderer();
        ((dev.albedo.modern.mixin.GuiRendererAccessor) gui).albedo$setCachedGuiScale(0);
        //?}
    }

    //? if >=26.4 {
    /** A stand-alone texture or downloaded skin managed by TextureManager. */
    static TextureStore.Upload texture(Object location) {
        return pixels -> {
            if (!(registeredHandle(location) instanceof TextureResources res)) return false;
            var gpu = res.texture();
            if (gpu.isClosed() || gpu.getWidth(0) != pixels.width() || gpu.getHeight(0) != pixels.height()) return false;
            try (NativeImage image = new NativeImage(pixels.width(), pixels.height(), false)) {
                write(pixels, image);
                var encoder = RenderSystem.getDevice().createCommandEncoder();
                int levels = gpu.getMipLevels();
                if (levels == 1) {
                    image.writeToGpuTexture(encoder, gpu);
                } else {
                    NativeImage[] mips = MipmapGenerator.generateMipLevels((Identifier) location, new NativeImage[]{image},
                            levels - 1, MipmapStrategy.AUTO, 0f, image.computeTransparency());
                    try {
                        for (int level = 0; level < mips.length; level++) mips[level].writeToGpuTexture(encoder, gpu, level, 0, 0, 0);
                    } finally {
                        for (int level = 1; level < mips.length; level++) mips[level].close();
                    }
                }
            }
            return true;
        };
    }

    /** The atlas registered at {@code location} now, or null. */
    static TextureAtlas registeredAtlas(Object location) {
        TextureAtlas[] found = {null};
        Minecraft.getInstance().getAtlasManager().forEach((id, atlas) -> {
            if (atlas.location().equals(location)) found[0] = atlas;
        });
        return found[0];
    }

    /** The texture handle registered at {@code location} now, or null, without loading a new one from disk. */
    static TextureHandle registeredHandle(Object location) {
        Object entry = ((TextureManagerAccessor) Minecraft.getInstance().getTextureManager()).albedo$byPath().get(location);
        if (!(entry instanceof TextureManagerEntryAccessor access)) return null;
        TextureHandle current = access.albedo$current();
        if (current == null && access.albedo$provider() instanceof ExternalTextureProvider && location instanceof Identifier id) {
            return Minecraft.getInstance().getTextureManager().getTexture(id);
        }
        return current;
    }

    /** Makes a texture of Albedo with these pixels, and returns its location, which {@link #close} takes. */
    static Object register(String path, PixelBuffer.Heap pixels) {
        Identifier id = ModIds.id(path);
        TextureResources res;
        try (NativeImage image = new NativeImage(pixels.width(), pixels.height(), false)) {
            write(pixels, image);
            res = TextureResources.from2dImage(() -> "Albedo " + path, image);
        }
        TextureResources old = OWNED.put(id, res);
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(res));
        if (old != null) old.close();
        return id;
    }

    /** Updates an Albedo-owned texture in place if its dimensions match; returns false if it must be recreated. */
    static boolean updateOwned(Object location, PixelBuffer.Heap pixels) {
        TextureResources res = OWNED.get(location);
        if (res == null || res.texture().isClosed() || res.texture().getWidth(0) != pixels.width()
                || res.texture().getHeight(0) != pixels.height()) return false;
        try (NativeImage image = new NativeImage(pixels.width(), pixels.height(), false)) {
            write(pixels, image);
            image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), res.texture());
        }
        return true;
    }

    /** Frees a texture of Albedo from TextureManager and closes its GPU resources. */
    static void close(Object location) {
        if (location instanceof Identifier id) Minecraft.getInstance().getTextureManager().release(id);
        TextureResources res = OWNED.remove(location);
        if (res != null) res.close();
    }
    //?} else {
    /*//? if >=1.21.11 {
    /^* A stand-alone texture, loaded with TextureContents.load. ^/
    static TextureStore.Upload texture(Object location) {
        return pixels -> {
            if (!(registered(location) instanceof net.minecraft.client.renderer.texture.ReloadableTexture texture)
                    || !texture.resourceId().equals(location)) return false;
            try (NativeImage image = new NativeImage(pixels.width(), pixels.height(), false)) {
                write(pixels, image);
                var gpu = texture.getTexture();
                if (gpu.getMipLevels() == 1 && gpu.getWidth(0) == image.getWidth() && gpu.getHeight(0) == image.getHeight()) {
                    com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(gpu, image);
                } else {
                    // Makes a new GPU texture with its mip levels, as a reload does.
                    ((TextureUploadInvoker) texture).albedo$doLoad(image);
                }
            }
            return true;
        };
    }
    //?} elif >=1.21.4 {
    /^// A stand-alone texture, loaded again by the class of the versions up to 1.21.10.
    static TextureStore.Upload texture(Object location) {
        return ReloadableTextureUpload.texture(location);
    }
    ^///?} else {
    /^// A stand-alone texture, with the filter settings of its load.
    static TextureStore.Upload texture(Object location, net.minecraft.client.renderer.texture.SimpleTexture texture,
                                       boolean blur, boolean clamp) {
        return pixels -> {
            if (registered(location) != texture) return false;
            NativeImage image = new NativeImage(pixels.width(), pixels.height(), false);
            write(pixels, image);
            // Uploads and closes the image.
            ((TextureUploadInvoker) texture).albedo$doLoad(image, blur, clamp);
            return true;
        };
    }
    ^///?}

    //? if >=1.21.4 {
    /^* A downloaded skin, cape or elytra, which keeps its image in memory until the game releases it. ^/
    static TextureStore.Upload downloaded(Object id, net.minecraft.client.renderer.texture.DynamicTexture texture) {
        return pixels -> {
            NativeImage image = texture.getPixels();
            if (registered(id) != texture || image == null) return false; // released, which closed the image
            write(pixels, image);
            texture.upload();
            return true;
        };
    }
    //?} else {
    /^// A downloaded skin, cape or elytra, written with the upload step of HttpTexture.
    static TextureStore.Upload downloaded(Object id, DownloadedSkin texture) {
        return pixels -> {
            if (registered(id) != texture) return false;
            NativeImage image = new NativeImage(pixels.width(), pixels.height(), false);
            write(pixels, image);
            texture.albedo$upload(image);
            return true;
        };
    }
    ^///?}

    static TextureAtlas registeredAtlas(Object location) {
        AbstractTexture texture = registered(location);
        return texture instanceof TextureAtlas ? (TextureAtlas) texture : null;
    }

    /^* The texture registered at {@code location} now, or null, without making one as TextureManager.getTexture does. ^/
    static AbstractTexture registered(Object location) {
        return ((TextureManagerAccessor) Minecraft.getInstance().getTextureManager()).albedo$byPath().get(location);
    }

    /^* Makes a texture of Albedo with these pixels, and returns its location, which {@link #close} takes. ^/
    static Object register(String path, PixelBuffer.Heap pixels) {
        NativeImage image = new NativeImage(pixels.width(), pixels.height(), false);
        write(pixels, image);
        // The constructor uploads the image.
        //? if >=1.21.5 {
        DynamicTexture texture = new DynamicTexture(() -> "Albedo " + path, image);
        //?} else {
        /^DynamicTexture texture = new DynamicTexture(image);
        ^///?}
        Minecraft.getInstance().getTextureManager().register(ModIds.id(path), texture);
        return ModIds.id(path);
    }

    /^* Updates an Albedo-owned texture in place if its dimensions match; returns false if it must be recreated. ^/
    static boolean updateOwned(Object location, PixelBuffer.Heap pixels) {
        AbstractTexture registered = registered(location);
        if (!(registered instanceof DynamicTexture)) return false;
        DynamicTexture texture = (DynamicTexture) registered;
        NativeImage image = texture.getPixels();
        if (image == null || image.getWidth() != pixels.width() || image.getHeight() != pixels.height()) return false;
        write(pixels, image);
        texture.upload();
        return true;
    }

    /^*
     * Frees a texture of Albedo without TextureManager.release, which keeps the closed texture before 1.20, whose GL name a later
     * texture can have when the manager closes it again.
     ^/
    static void close(Object location) {
        AbstractTexture texture = ((TextureManagerAccessor) Minecraft.getInstance().getTextureManager()).albedo$byPath().remove(location);
        if (texture != null) texture.close();
    }
    *///?}

    static void write(PixelBuffer pixels, NativeImage image) {
        //? if >=1.21.11 {
        if (pixels instanceof PixelBuffer.Heap heap && image.format() == NativeImage.Format.RGBA && image.getWidth() == heap.width()
                && image.getHeight() == heap.height()) {
            // One native copy, after a swap to ABGR, which is how the image keeps each pixel.
            int[] argb = heap.argb();
            int[] abgr = new int[argb.length];
            for (int i = 0; i < argb.length; i++) abgr[i] = Colors.swapRedBlue(argb[i]);
            MemoryUtil.memIntBuffer(image.getPointer(), abgr.length).put(abgr);
            return;
        }
        //?}
        NativeImagePixels out = new NativeImagePixels(image);
        for (int y = 0; y < pixels.height(); y++) {
            for (int x = 0; x < pixels.width(); x++) out.setArgb(x, y, pixels.getArgb(x, y));
        }
    }
}

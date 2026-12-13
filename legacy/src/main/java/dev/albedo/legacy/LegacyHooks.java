package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.DevMode;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.menu.AlbedoMenu;
import dev.albedo.core.texture.ParticleTints;
import dev.albedo.core.texture.TextureStore;
import dev.albedo.settingsui.game.MenuScreen;
import dev.albedo.settingsui.game.SettingsMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import javax.imageio.ImageIO;

/** Thin adapter translating game types for core hooks. */
public final class LegacyHooks {
    /** The names of the hooks that can miss their target with no error, which {@link DevMode#hookRan} counts for the harness. */
    static final String AFTER_SOLID = "afterSolid", BEFORE_CLOUDS = "beforeClouds", RELOAD_STEP = "reloadStep";
    static final String TEXTURE_UPLOAD = "textureUpload";
    /** The block tint hook of the light pipeline that draws the blocks: Forge or vanilla. */
    static final String TINT = "tint";
    /** The face shade hook of the light pipeline that draws the blocks: Forge or vanilla. */
    static final String SHADE = "shade";
    /** The elytra layer, which runs only while a player or a mob with that layer is in view; 1.8.9 has no elytra. */
    static final String ELYTRA = "elytra";
    /** The layer of blocks, skulls and other items in the head slot, which runs only while a player or a mob with that layer is in view. */
    static final String HEAD_SLOT = "headSlot";
    /** The textures of the particles, which the game binds only while a particle is in view. */
    static final String PARTICLE_BITS = "particleBits";
    /** The color of a particle, which runs only while one is in view. */
    static final String PARTICLE_TINT = "particleTint";
    /** The skin, the armor, elytra and cape, and the leather dye of a player that draws with team copies. */
    static final String TEAM_SKIN = "teamSkin", TEAM_ARMOR = "teamArmor", TEAM_DYE = "teamDye";
    /** The folder of the texture that SkinManager.loadSkin loads on this thread now ("skins" or "capes"), or null. */
    private static final ThreadLocal<String> LOADING_SKIN = new ThreadLocal<String>();
    /** The host of the last connection to a server, which stays until the next connection. */
    private static volatile String connectedHost;

    private LegacyHooks() {}

    public static void connecting(String host) {
        connectedHost = host;
    }

    static String connectedHost() {
        return connectedHost;
    }

    public static void bootstrap() {
        if (Albedo.get() != null) return;
        Albedo albedo = Albedo.init(new LegacyPlatform());
        SettingsMenu.join(new AlbedoMenu(albedo, LegacyHooks::photo), albedo.platform()::warn);
    }

    private static PixelBuffer.Heap photo(InputStream file) throws IOException {
        BufferedImage image = ImageIO.read(file);
        int w = image.getWidth(), h = image.getHeight();
        return new PixelBuffer.Heap(w, h, image.getRGB(0, 0, w, h, null, 0, w));
    }

    public static void clientTick() {
        LegacySky.tick();
        Albedo albedo = Albedo.get();
        if (albedo != null) albedo.clientTick(Minecraft.getMinecraft().currentScreen != null);
        SettingsMenu.tick();
    }

    /** The game quits without closing its screen, which would lose the last change in the menu. */
    public static void shutdown() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof MenuScreen)) return;
        try {
            mc.displayGuiScreen(null);
        } catch (RuntimeException e) { // the game must still quit
            Albedo albedo = Albedo.get();
            if (albedo != null) albedo.platform().warn("Cannot close the menu", e);
        }
    }

    /** Twin of modern {@code ModernHooks.frameStart}. */
    public static void frameStart(float partialTicks) {
        LegacyBits.frameStart();
        LegacyTeams.frameStart();
        LegacyChroma.frameStart();
        LegacySky.frameStart(partialTicks);
    }

    public static void frameEnd() {
        LegacyBits.frameEnd();
        LegacyChroma.frameEnd();
    }

    /**
     * Changes the animation strip of a block atlas sprite before the game makes frames and mip levels from it.
     *
     * @return the changed strip, or the input when nothing changes
     */
    static BufferedImage processSprite(String name, BufferedImage strip, TextureStore.Upload upload) {
        bootstrap();
        // A repaint loads the sprite with pixels that are already done: nothing to keep or change.
        if (strip == null || Albedo.repainting()) return strip;
        ReloadScreen.load();
        // OptiFine "Multitexture": the parent sprite loads this copy from the same, already changed, images.
        if (name.endsWith(".spriteSingle")) return strip;
        return process(name, strip, upload);
    }

    /**
     * Changes a stand-alone texture such as "minecraft:textures/entity/pig/pig.png", where only a plain SimpleTexture can repaint in place.
     *
     * @return the input changed in place, or a changed ARGB copy of it
     */
    public static BufferedImage processTexture(SimpleTexture texture, ResourceLocation location, BufferedImage image) {
        bootstrap();
        if (image == null || Albedo.repainting()) return image;
        ReloadScreen.load();
        TextureStore.Upload upload;
        if (texture.getClass() == SimpleTexture.class) upload = new SimpleTextureUpload(texture, location);
        else if (texture instanceof ThreadDownloadImageData) upload = null; // a skin placeholder must not replace the default skin
        else upload = TextureStore.RELOAD_ONLY; // a texture type from a different mod
        return process(String.valueOf(location), image, upload);
    }

    /** SkinManager.loadSkin starts with a texture type ("SKIN", "CAPE"), or ends when {@code type} is null. */
    public static void skinLoading(String type) {
        if (type == null) LOADING_SKIN.remove();
        else LOADING_SKIN.set(type.toLowerCase(Locale.ROOT) + "s");
    }

    /** Tags a downloaded texture that SkinManager.loadSkin registers, and keeps the tag when a reload loads it again. */
    public static void loadingTexture(ResourceLocation location, ITextureObject texture) {
        String folder = LOADING_SKIN.get();
        if (folder == null || !(texture instanceof ThreadDownloadImageData)) return;
        LOADING_SKIN.remove(); // one texture for each loadSkin call
        String id = location.toString(); // "<domain>:skins/<hash>" for skins and capes alike
        String name = id.substring(0, id.indexOf(':') + 1) + folder + id.substring(id.indexOf('/'));
        ((DownloadedTextureUpload.State) texture).albedo$tag(location, name);
    }

    /** Drops the kept original of a downloaded texture that the game deletes. */
    public static void deletingTexture(ResourceLocation location) {
        String name = downloadedName(location);
        if (name != null) Albedo.forgetTexture(name);
    }

    /** The name that the core has for a downloaded skin or cape, or null for any other texture. */
    static String downloadedName(ResourceLocation location) {
        ITextureObject texture = Minecraft.getMinecraft().getTextureManager().getTexture(location);
        return texture instanceof ThreadDownloadImageData ? ((DownloadedTextureUpload.State) texture).albedo$name() : null;
    }

    /**
     * Changes a downloaded skin or cape, on the client thread or a download thread.
     *
     * @return the image to keep, which the texture uploads later
     */
    public static BufferedImage processDownloaded(ThreadDownloadImageData texture, BufferedImage image) {
        DownloadedTextureUpload.State state = (DownloadedTextureUpload.State) texture;
        if (image == null || state.albedo$name() == null || Albedo.repainting()) return image;
        bootstrap();
        return process(state.albedo$name(), image, new DownloadedTextureUpload(texture, state.albedo$location()));
    }

    private static BufferedImage process(String location, BufferedImage image, TextureStore.Upload upload) {
        BufferedImage argb = BufferedImagePixels.toArgb(image);
        return Albedo.processTexture(location, new BufferedImagePixels(argb), upload) ? argb : image;
    }

    public static void reloadBegin(int listeners) {
        ReloadScreen.begin(listeners);
    }

    public static void reloadStep() {
        DevMode.hookRan(RELOAD_STEP);
        ReloadScreen.step();
    }

    public static void textureUpload() {
        DevMode.hookRan(TEXTURE_UPLOAD);
    }

    /** Removes the face shade that every model has from a quad when shading is off, so that a shading change needs no model reload. */
    static int[] quad(int[] vertexData) {
        return shading() ? vertexData : FaceShade.remove(vertexData);
    }

    /** A quad of the vanilla block renderer; Game.addQuad has no counter, because OptiFineRenderPatch also calls it. */
    public static int[] vanillaQuad(int[] vertexData) {
        DevMode.hookRan(SHADE);
        return quad(vertexData);
    }

    /** The same for Forge's block lighting pipeline: one vertex color, 0..1, before tint and smooth lighting. */
    public static void vertexColor(float[] rgba) {
        DevMode.hookRan(SHADE);
        if (!shading()) FaceShade.remove(rgba);
    }

    /** The block tint of the Forge and vanilla light pipelines; OptiFineRenderPatch calls blockTint, which has no counter. */
    public static int tintHook(int original) {
        DevMode.hookRan(TINT);
        return blockTint(original);
    }

    public static int blockTint(int original) {
        return Albedo.currentPolicy().removeTint(Category.BLOCKS) ? 0xFFFFFF : original;
    }

    /** OptiFine CustomColors: -1 means "no custom color" and stays -1. */
    public static int optiFineBlockTint(int original) {
        return original == -1 ? -1 : blockTint(original);
    }

    public static boolean removeFluidTint() {
        return Albedo.currentPolicy().removeTint(Category.FLUIDS);
    }

    public static int fluidTint(int original) {
        return removeFluidTint() ? 0xFFFFFF : original;
    }

    /** OptiFine's fluid renderer reads the face shade of FaceBakery each frame. */
    public static float faceBrightness(float original) {
        return shading() ? original : 1.0f;
    }

    /** Changes the "grass" or "foliage" colormap in the array that the game keeps, so that a repaint can change it again. */
    public static void colormap(String name, int[] pixels) {
        bootstrap();
        Albedo.processColormap(name, pixels);
    }

    public static float gamma(float setting) {
        return (float) Albedo.currentPolicy().gamma(setting);
    }

    /** Twin of modern {@code ModernHooks.particleTexture}. */
    public static ResourceLocation particleTexture(ResourceLocation texture) {
        DevMode.hookRan(PARTICLE_BITS);
        return LegacyBits.texture(texture);
    }

    /**
     * Twin of modern {@code ModernHooks.particleTint}.
     *
     * @param sprite the sprite of the particle, or null when it draws the cell x, y of a sheet
     */
    public static void particleTint(ParticleTints.Particle particle, TextureAtlasSprite sprite, int x, int y, float r, float g, float b) {
        DevMode.hookRan(PARTICLE_TINT);
        Object source = sprite != null ? sprite : Game.particleKey(particle, x, y);
        if (source != null) LegacyBits.TINTS.begin(Albedo.currentPolicy(), particle, source, r, g, b);
    }

    /** Twin of modern {@code ModernHooks.hides}. */
    public static boolean hides(Toggle t) {
        DevMode.hookRan(t.key);
        return !Albedo.currentPolicy().shows(t);
    }

    /** Whether the line above the hotbar stays empty. */
    public static boolean hidesActionBar(String text) {
        return hides(Toggle.ACTION_BAR) && !Albedo.isOwnMessage(text);
    }

    public static boolean shading() {
        return Albedo.currentPolicy().shows(Toggle.SHADING);
    }

    public static boolean shadows() {
        return Albedo.currentPolicy().shows(Toggle.SHADOWS);
    }

    /** Whether the armor layer skips an entity: a player, while the profile hides player armor. */
    public static boolean hideArmor(boolean player) {
        return player && !Albedo.currentPolicy().shows(Toggle.ARMOR);
    }

    /** Whether the elytra layer of 1.12.2 skips an entity: a player, while the profile hides player armor. */
    public static boolean hideElytra(boolean player) {
        DevMode.hookRan(ELYTRA);
        return hideArmor(player);
    }

    /** Whether the layer of blocks and items on the head skips an entity: a player, while the profile hides player armor. */
    public static boolean hideHeadSlot(boolean player) {
        DevMode.hookRan(HEAD_SLOT);
        return hideArmor(player);
    }

    public static boolean overridesSky() {
        return Albedo.currentPolicy().overridesSky();
    }

    /**
     * The fog color, twin of modern {@code ModernFog}: the custom sky near the horizon where the camera looks, else the flat sky color.
     *
     * @return {r, g, b} in 0..1, or null when the fog keeps its vanilla color (water, lava, blindness or no sky override)
     */
    public static float[] fogRgb(float partialTicks) {
        if (Game.specialFog(partialTicks)) return null;
        float[] rgb = LegacySky.fogRgb();
        return rgb != null ? rgb : Albedo.currentPolicy().skyRgb();
    }
}

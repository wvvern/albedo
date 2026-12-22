package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.DevMode;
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
import java.util.Arrays;
import java.util.Locale;

public final class LegacyHooks {
    static final String AFTER_SOLID = "afterSolid", SKY_SCALED = "skyScaled", BEFORE_CLOUDS = "beforeClouds", RELOAD_STEP = "reloadStep";
    static final String TEXTURE_UPLOAD = "textureUpload";
    static final String TINT = "tint";
    static final String SHADE = "shade";
    static final String ELYTRA = "elytra";
    static final String HEAD_SLOT = "headSlot";
    static final String PARTICLE_BITS = "particleBits";
    static final String PARTICLE_TINT = "particleTint";
    static final String TEAM_SKIN = "teamSkin", TEAM_ARMOR = "teamArmor", TEAM_DYE = "teamDye";
    private static final ThreadLocal<String> LOADING_SKIN = new ThreadLocal<String>();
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
        SettingsMenu.join(new AlbedoMenu(albedo), albedo.platform()::warn);
    }

    public static void clientTick() {
        LegacySky.tick();
        Albedo albedo = Albedo.get();
        if (albedo != null) albedo.clientTick(Minecraft.getMinecraft().currentScreen != null);
        SettingsMenu.tick();
    }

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

    static BufferedImage processSpriteIfChanged(String name, BufferedImage strip, TextureStore.Upload upload) {
        bootstrap();
        // A repaint loads the sprite with pixels that are already done: nothing to keep or change.
        if (strip == null || Albedo.repainting()) return null;
        ReloadScreen.load();
        // OptiFine "Multitexture": the parent sprite loads this copy from the same, already changed, images.
        if (name.endsWith(".spriteSingle")) return null;
        return processIfChanged(name, strip, upload);
    }

    static BufferedImage processSprite(String name, BufferedImage strip, TextureStore.Upload upload) {
        BufferedImage changed = processSpriteIfChanged(name, strip, upload);
        return changed != null ? changed : strip;
    }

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

    public static void skinLoading(String type) {
        if (type == null) LOADING_SKIN.remove();
        else LOADING_SKIN.set(type.toLowerCase(Locale.ROOT) + "s");
    }

    public static void loadingTexture(ResourceLocation location, ITextureObject texture) {
        String folder = LOADING_SKIN.get();
        if (folder == null || !(texture instanceof ThreadDownloadImageData)) return;
        LOADING_SKIN.remove(); // one texture for each loadSkin call
        String id = location.toString(); // "<domain>:skins/<hash>" for skins and capes alike
        String name = id.substring(0, id.indexOf(':') + 1) + folder + id.substring(id.indexOf('/'));
        ((DownloadedTextureUpload.State) texture).albedo$tag(location, name);
    }

    public static void deletingTexture(ResourceLocation location) {
        String name = downloadedName(location);
        if (name != null) Albedo.forgetTexture(name);
    }

    static String downloadedName(ResourceLocation location) {
        ITextureObject texture = Minecraft.getMinecraft().getTextureManager().getTexture(location);
        return texture instanceof ThreadDownloadImageData ? ((DownloadedTextureUpload.State) texture).albedo$name() : null;
    }

    public static BufferedImage processDownloaded(ThreadDownloadImageData texture, BufferedImage image) {
        DownloadedTextureUpload.State state = (DownloadedTextureUpload.State) texture;
        if (image == null || state.albedo$name() == null || Albedo.repainting()) return image;
        bootstrap();
        return process(state.albedo$name(), image, new DownloadedTextureUpload(texture, state.albedo$location()));
    }

    private static BufferedImage processIfChanged(String location, BufferedImage image, TextureStore.Upload upload) {
        BufferedImage argb = BufferedImagePixels.toArgb(image);
        return Albedo.processTexture(location, new BufferedImagePixels(argb), upload) ? argb : null;
    }

    private static BufferedImage process(String location, BufferedImage image, TextureStore.Upload upload) {
        BufferedImage changed = processIfChanged(location, image, upload);
        return changed != null ? changed : image;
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

    public static int[] quad(int[] vertexData) {
        DevMode.hookRan(SHADE);
        return shading() ? vertexData : FaceShade.remove(vertexData);
    }

    public static void vertexColor(float[] rgba) {
        DevMode.hookRan(SHADE);
        if (!shading()) FaceShade.remove(rgba);
    }

    public static int blockTint(int original) {
        DevMode.hookRan(TINT);
        return Albedo.currentPolicy().removeTint(Category.BLOCKS) ? 0xFFFFFF : original;
    }

    public static int optiFineBlockTint(int original) {
        DevMode.hookRan(TINT);
        return original == -1 ? -1 : blockTint(original);
    }

    public static boolean removeFluidTint() {
        return Albedo.currentPolicy().removeTint(Category.FLUIDS);
    }

    public static int fluidTint(int original) {
        DevMode.hookRan(TINT);
        return removeFluidTint() ? 0xFFFFFF : original;
    }

    public static float faceBrightness(float original) {
        DevMode.hookRan(SHADE);
        return shading() ? original : 1.0f;
    }

    public static void colormap(String name, int[] pixels) {
        bootstrap();
        Albedo.processColormap(name, pixels);
    }

    public static void light(int[] levels) {
        if (Albedo.currentPolicy().shows(Toggle.FULLBRIGHT)) Arrays.fill(levels, 0xFFFFFFFF);
    }

    public static ResourceLocation particleTexture(ResourceLocation texture) {
        DevMode.hookRan(PARTICLE_BITS);
        return LegacyBits.texture(texture);
    }

    public static void particleTint(ParticleTints.Particle particle, TextureAtlasSprite sprite, int x, int y, float r, float g, float b) {
        DevMode.hookRan(PARTICLE_TINT);
        Object source = sprite != null ? sprite : Game.particleKey(particle, x, y);
        if (source != null) LegacyBits.TINTS.begin(Albedo.currentPolicy(), particle, source, r, g, b);
    }

    public static boolean hides(Toggle t) {
        DevMode.hookRan(t.key);
        return !Albedo.currentPolicy().shows(t);
    }

    public static boolean hidesActionBar(String text) {
        return hides(Toggle.ACTION_BAR) && !Albedo.isOwnMessage(text);
    }

    public static boolean shading() {
        return Albedo.currentPolicy().shows(Toggle.SHADING);
    }

    public static boolean shadows() {
        return Albedo.currentPolicy().shows(Toggle.SHADOWS);
    }

    public static boolean hideArmor(boolean player) {
        return player && !Albedo.currentPolicy().shows(Toggle.ARMOR);
    }

    public static boolean hideElytra(boolean player) {
        DevMode.hookRan(ELYTRA);
        return hideArmor(player);
    }

    public static boolean hideHeadSlot(boolean player) {
        DevMode.hookRan(HEAD_SLOT);
        return hideArmor(player);
    }

    public static boolean overridesSky() {
        return !OptiFine.shaders() && !OptiFine.isShadowPass() && Albedo.currentPolicy().overridesSky();
    }

    public static float[] fogRgb(float partialTicks) {
        if (OptiFine.shaders() || Game.specialFog(partialTicks)) return null;
        float[] rgb = LegacySky.fogRgb();
        return rgb != null ? rgb : Albedo.currentPolicy().skyRgb();
    }
}

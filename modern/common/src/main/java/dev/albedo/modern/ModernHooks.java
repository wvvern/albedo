package dev.albedo.modern;

import com.mojang.blaze3d.platform.NativeImage;
import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.DevMode;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.menu.AlbedoMenu;
import dev.albedo.core.texture.AtlasPaths;
import dev.albedo.core.texture.ParticleTints;
import dev.albedo.core.texture.TextureClassifier;
import dev.albedo.core.texture.TextureStore;
import dev.albedo.modern.mixin.HudAccessor;
//? if >=1.21.6 {
import dev.albedo.modern.mixin.GuiGraphicsAccessor;
import dev.albedo.modern.mixin.ItemLayerAccessor;
import dev.albedo.settingsui.game.GameSurface;
//?}
import dev.albedo.settingsui.game.SettingsMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
//? if >=1.21.9 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
//?} elif >=1.20.2 {
/*import net.minecraft.client.resources.PlayerSkin;
*///?}

import java.io.File;
import java.util.Arrays;
import java.util.function.Predicate;

/** Thin adapter translating Minecraft types for core hooks. */
public final class ModernHooks {
    /** The names of the hooks that can miss their target with no error, which {@link DevMode#hookRan} counts for the harness. */
    static final String AFTER_SOLID = "afterSolid", SKY_SCALED = "skyScaled", SODIUM_SHADE = "sodiumShade", DRY_FOLIAGE = "dryFoliage", TINT = "tint";
    static final String SODIUM_TINT = "sodiumTint", SODIUM_WATER = "sodiumWater", ITEM_ICON = "itemIcon", CLOUDS = "clouds";
    static final String FULLBRIGHT = "fullbright", SHADOW = "shadow";
    /** The elytra layer, which runs only while a player or a mob with that layer is in view. */
    static final String ELYTRA = "elytra";
    /** The layer of blocks, skulls and other items in the head slot, which runs only while a player or a mob with that layer is in view. */
    static final String HEAD_SLOT = "headSlot";
    /** The flat sky hook, which a loader can skip when it adds an overload of the sky pass method and calls that one. */
    static final String SKY_PASS = "skyPass";
    /** The atlas texture of the item and block bits, which the game asks for only while such a particle is in view. */
    static final String PARTICLE_BITS = "particleBits";
    /** The color of a particle, which runs only while one is in view. */
    static final String PARTICLE_TINT = "particleTint";
    /** The skin and cape, the armor and elytra, and the leather dye of a player with a team look. */
    static final String TEAM_SKIN = "teamSkin", TEAM_ARMOR = "teamArmor", TEAM_DYE = "teamDye";

    private static final Object BOOTSTRAP_LOCK = new Object();
    private static volatile boolean bootstrapped;

    private ModernHooks() {}

    public static void configure(String loader, Predicate<String> modLoaded) {
        ModernPlatform.configure(loader, modLoaded);
    }

    public static void bootstrap() {
        bootstrap(null);
    }

    /** Starts the mod with the config folder of the loader, or with the folder of the game when it is null. */
    public static void bootstrap(File loaderConfigDir) {
        if (bootstrapped) return;
        synchronized (BOOTSTRAP_LOCK) {
            if (bootstrapped) return;
            //? if >=1.21.6
            GameSurface.renderState(graphics -> ((GuiGraphicsAccessor) graphics).albedo$guiRenderState());
            Albedo albedo = Albedo.init(new ModernPlatform(loaderConfigDir));
            SettingsMenu.join(new AlbedoMenu(albedo), albedo.platform()::warn);
            bootstrapped = true;
        }
    }

    public static void clientTick() {
        ModernSky.tick();
        Albedo albedo = Albedo.get();
        if (albedo != null) albedo.clientTick(ModernScreens.currentScreen() != null);
        SettingsMenu.tick();
    }

    /** Before the textures move their animations on, which writes new frames into the atlases. */
    public static void texturesTick() {
        ChromaAtlases.restore();
    }

    public static void frameStart() {
        ParticleBits.frameStart();
        ChromaAtlases.frameStart();
        WorldCracks.frameStart();
        ModernSky.frameStart();
    }

    public static void frameEnd() {
        ParticleBits.frameEnd();
        TeamLooks.frameEnd();
        ChromaAtlases.frameEnd();
    }

    //? if >=1.21.6 {
    /** Whether a part of an item icon must draw again in each frame, as an animated item does, because its Chroma colors move. */
    public static boolean itemIconMoves(ItemLayerAccessor layer) {
        DevMode.hookRan(ITEM_ICON);
        if (!ChromaAtlases.moving()) return false;
        // A special model, such as a chest, draws from sprites that only its code knows.
        if (layer.albedo$specialRenderer() != null) return true;
        TextureAtlasSprite last = null;
        //? if renderpearl {
        var quads = layer.albedo$quads().all();
        //?} else {
        /*var quads = layer.albedo$quads();
        *///?}
        // A layer with no quads can have a mesh of another mod.
        if (quads.isEmpty()) return true;
        for (var quad : quads) {
            //? if >=26.1 {
            TextureAtlasSprite sprite = quad.materialInfo().sprite();
            //?} else {
            /*TextureAtlasSprite sprite = quad.sprite();
            *///?}
            if (sprite != last && ChromaAtlases.moves(sprite)) return true;
            last = sprite;
        }
        return false;
    }
    //?}

    /**
     * Atlas sprites, before mipmaps are generated.
     *
     * @param atlas the location of the atlas texture
     */
    public static void processSprite(Object atlas, SpriteAccess sprite) {
        processImage(AtlasPaths.spriteLocation(String.valueOf(atlas), sprite.name()), sprite.image(), TextureUploads.sprite(atlas, sprite));
    }

    //? if >=1.21.4 {
    /** Stand-alone textures (entities, environment, ...), as TextureContents.load gives them. */
    public static void processTexture(Object location, NativeImage image) {
        String name = String.valueOf(location);
        processImage(name, image, WorldCracks.upload(name, TextureUploads.texture(location)));
    }
    //?} else {
    /*// Stand-alone textures (entities, environment, ...), as SimpleTexture uploads them.
    public static void processTexture(Object location, NativeImage image, net.minecraft.client.renderer.texture.SimpleTexture texture,
                                      boolean blur, boolean clamp) {
        // A skin placeholder loads the default skin, and must not take the place of the real default skin.
        TextureStore.Upload upload = texture instanceof net.minecraft.client.renderer.texture.HttpTexture ? null
                : TextureUploads.texture(location, texture, blur, clamp);
        String name = String.valueOf(location);
        processImage(name, image, WorldCracks.upload(name, upload));
    }
    *///?}

    private static boolean processImage(String location, NativeImage image, TextureStore.Upload upload) {
        bootstrap();
        return NativeImagePixels.supports(image) && Albedo.processTexture(location, new NativeImagePixels(image), upload);
    }

    //? if >=26.4 {
    /** A downloaded skin, cape or elytra, processed in place before SkinTextureDownloader uploads it. */
    public static void processSkin(Object id, NativeImage image) {
        String name = String.valueOf(id);
        if (!TextureClassifier.isDownloaded(name)) return;
        processImage(name, image, TextureUploads.texture(id));
    }
    //?} elif >=1.21.4 {
    /*// A texture that TextureManager.register keeps, where only a downloaded skin, cape or elytra changes.
    public static void registered(Object id, net.minecraft.client.renderer.texture.AbstractTexture texture) {
        String name = String.valueOf(id);
        if (!(texture instanceof net.minecraft.client.renderer.texture.DynamicTexture dynamic) || !TextureClassifier.isDownloaded(name)) return;
        // The texture made its GPU copy in its constructor, so a changed image goes up again.
        if (processImage(name, dynamic.getPixels(), TextureUploads.downloaded(id, dynamic))) dynamic.upload();
    }
    *///?} else {
    /*// Gives a downloaded skin its name before it loads, because TextureManager.register loads it.
    public static void registering(Object id, net.minecraft.client.renderer.texture.AbstractTexture texture) {
        if (texture instanceof DownloadedSkin) ((DownloadedSkin) texture).albedo$setId(id);
    }

    // A downloaded skin, cape or elytra, as HttpTexture decodes it before its upload.
    public static void processDownloaded(Object id, NativeImage image, DownloadedSkin texture) {
        String name = String.valueOf(id);
        if (id == null || !TextureClassifier.isDownloaded(name)) return;
        processImage(name, image, TextureUploads.downloaded(id, texture));
    }
    *///?}

    /** A texture that the game closes, whose original the core then drops. */
    public static void released(Object id) {
        Albedo.forgetTexture(String.valueOf(id));
    }

    public static int blockTint(int original) {
        DevMode.hookRan(TINT);
        return Albedo.currentPolicy().removeTint(Category.BLOCKS) ? -1 : original;
    }

    /** Sodium: a tint index of -1 means "no tint", so the renderer skips the block color provider. */
    public static int blockTintIndex(int tintIndex) {
        return removeSodiumBlockTint() ? -1 : tintIndex;
    }

    /** Embeddium: false means "no tint", so the renderer skips the block color provider. */
    public static boolean blockTinted(boolean tinted) {
        return !removeSodiumBlockTint() && tinted;
    }

    /** Sodium 0.5: the vertex colors of a quad become white in place where the tint is removed. */
    public static void whiteVertexColors(int[] colors) {
        if (removeSodiumBlockTint()) Arrays.fill(colors, -1);
    }

    /**
     * Older Sodium: the blended colors of a quad, or a new array of white where the tint is removed, because the blenders
     * can share their arrays and some renderers read the array with no null check.
     */
    public static int[] untintedColors(int[] colors) {
        if (!removeSodiumBlockTint() || colors == null) return colors;
        int[] white = new int[colors.length];
        Arrays.fill(white, -1);
        return white;
    }

    private static boolean removeSodiumBlockTint() {
        DevMode.hookRan(SODIUM_TINT);
        return Albedo.currentPolicy().removeTint(Category.BLOCKS);
    }

    /** Sodium: true means the fluid quads of the water get no biome color, because its renderer does not ask BiomeColors. */
    public static boolean removeSodiumWaterTint() {
        DevMode.hookRan(SODIUM_WATER);
        return removeFluidTint();
    }

    public static boolean removeFluidTint() {
        return Albedo.currentPolicy().removeTint(Category.FLUIDS);
    }

    /**
     * Biome colormaps ("grass", "foliage", "dry_foliage"), repainted in the array that the game keeps, which also
     * reaches Sodium-style renderers.
     */
    public static void colormap(String name, int[] pixels) {
        bootstrap();
        Albedo.processColormap(name, pixels);
    }

    /** The dry foliage colormap, from 1.21.5. */
    public static void dryFoliageColormap(int[] pixels) {
        DevMode.hookRan(DRY_FOLIAGE);
        colormap("dry_foliage", pixels);
    }

    /** The location of the texture for particles that draw from an atlas, which is a copy in the look of the particles for item and block bits. */
    public static <T> T particleTexture(T atlas) {
        DevMode.hookRan(PARTICLE_BITS);
        return ParticleBits.texture(atlas);
    }

    /** A particle that draws next, with its sprite, or null, and its own color. */
    public static void particleTint(ParticleTints.Particle particle, TextureAtlasSprite sprite, float r, float g, float b) {
        DevMode.hookRan(PARTICLE_TINT);
        if (sprite != null) ParticleBits.TINTS.begin(Albedo.currentPolicy(), particle, sprite, r, g, b);
    }

    /** Whether the profile hides the part of the game behind a switch; the key of the switch is also the name of the hook that asks. */
    public static boolean hides(Toggle t) {
        DevMode.hookRan(t.key);
        return !Albedo.currentPolicy().shows(t);
    }

    /** Whether the line above the hotbar stays empty. */
    public static boolean hidesActionBar(HudAccessor hud) {
        Component text = hud.albedo$actionBar();
        return hides(Toggle.ACTION_BAR) && text != null && !Albedo.isOwnMessage(text.getString());
    }

    public static boolean shading() {
        return Albedo.currentPolicy().shows(Toggle.SHADING);
    }

    /** Shading in the level slice of Sodium 0.9 and later. */
    public static boolean sodiumShading() {
        DevMode.hookRan(SODIUM_SHADE);
        return shading();
    }

    /** Whether each light level is white. */
    public static boolean alwaysBright() {
        DevMode.hookRan(FULLBRIGHT);
        return Albedo.currentPolicy().shows(Toggle.FULLBRIGHT);
    }

    //? if frame_graph {
    /*// Clears the frame-graph light texture to white without disturbing the game's tracked GL state.
    public static void clearLightTexture(int framebufferId) {
        GlState.clearWhite(framebufferId);
    }
    *///?}

    public static boolean overridesSky() {
        DevMode.hookRan(SKY_PASS);
        return Albedo.currentPolicy().overridesSky() && !ModernSky.shaderPackInUse();
    }

    //? if >=1.19 {
    public static Object entityShadows(net.minecraft.client.OptionInstance<?> option, Object value) {
        DevMode.hookRan(SHADOW);
        return !Albedo.currentPolicy().shows(Toggle.SHADOWS) && option == Minecraft.getInstance().options.entityShadows() ? Boolean.FALSE : value;
    }
    //?} else {
    /*// The "entity shadows" option as the entity renderer reads its field.
    public static boolean entityShadows(boolean value) {
        DevMode.hookRan(SHADOW);
        return value && Albedo.currentPolicy().shows(Toggle.SHADOWS);
    }
    *///?}

    /** Whether the armor layer skips an entity: a player, while the profile hides player armor. */
    public static boolean hideArmor(boolean player) {
        return player && !Albedo.currentPolicy().shows(Toggle.ARMOR);
    }

    /** Whether the elytra layer skips an entity: a player, while the profile hides player armor. */
    public static boolean hideElytra(boolean player) {
        DevMode.hookRan(ELYTRA);
        return hideArmor(player);
    }

    /** Whether the layer of blocks and items on the head skips an entity: a player, while the profile hides player armor. */
    public static boolean hideHeadSlot(boolean player) {
        DevMode.hookRan(HEAD_SLOT);
        return hideArmor(player);
    }

    //? if >=1.20.2 {
    /** The skin that a player draws with, where the textures with a team copy are the copies. */
    public static PlayerSkin teamSkin(AbstractClientPlayer player, PlayerSkin skin) {
        TeamColor team = TeamLooks.shown(player);
        if (team == null) return skin;
        DevMode.hookRan(TEAM_SKIN);
        //? if >=1.21.9 {
        return new PlayerSkin(teamAsset(skin.body(), team), teamAsset(skin.cape(), team), teamAsset(skin.elytra(), team),
                skin.model(), skin.secure());
        //?} else {
        /*return new PlayerSkin(TeamLooks.texture(skin.texture(), team), skin.textureUrl(), TeamLooks.texture(skin.capeTexture(), team),
                TeamLooks.texture(skin.elytraTexture(), team), skin.model(), skin.secure());
        *///?}
    }
    //?} else {
    /*// One of the textures that a player draws with, or its team copy.
    public static <T> T teamSkin(AbstractClientPlayer player, T location) {
        TeamColor team = TeamLooks.shown(player);
        if (team == null) return location;
        DevMode.hookRan(TEAM_SKIN);
        return TeamLooks.texture(location, team);
    }
    *///?}

    //? if >=1.21.9 {
    private static ClientAsset.Texture teamAsset(ClientAsset.Texture texture, TeamColor team) {
        if (texture == null) return null;
        var copy = TeamLooks.texture(texture.texturePath(), team);
        return copy == texture.texturePath() ? texture : new ClientAsset.ResourceTexture(copy, copy);
    }
    //?}

    /** The entity whose armor or elytra draws next, from 1.21.2 its render state, or null at the end of the draw. */
    public static void wear(Object drawn) {
        //? if >=1.21.9 {
        Object entity = drawn instanceof AvatarRenderState state ? entity(state.id) : null;
        //?} elif >=1.21.2 {
        /*Object entity = drawn instanceof net.minecraft.client.renderer.entity.state.PlayerRenderState state ? entity(state.id) : null;
        *///?} else {
        /*Object entity = drawn;
        *///?}
        TeamLooks.wear(entity instanceof AbstractClientPlayer ? (AbstractClientPlayer) entity : null);
    }

    //? if >=1.21.2 {
    private static Object entity(int id) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.getEntity(id);
    }
    //?}

    /** The texture that a piece of armor or the elytra draws with. */
    public static <T> T armorTexture(T location) {
        if (!TeamLooks.worn()) return location;
        DevMode.hookRan(TEAM_ARMOR);
        return TeamLooks.armor(location);
    }

    /** The dye of a layer of armor, which {@link dev.albedo.core.texture.TeamDyes#dye} explains. */
    public static int armorDye(Object layer, int color) {
        if (!TeamLooks.worn()) return color;
        DevMode.hookRan(TEAM_DYE);
        return TeamLooks.dye(layer, color);
    }

    public static boolean isPlayer(net.minecraft.world.entity.EntityType<?> type) {
        //? if >=26.2 {
        return type == net.minecraft.world.entity.EntityTypes.PLAYER;
        //?} else {
        /*return type == net.minecraft.world.entity.EntityType.PLAYER;
        *///?}
    }

    /** The cloud option that the renderer reads in this frame, which is off while the profile hides the clouds. */
    public static net.minecraft.client.CloudStatus cloudStatus(net.minecraft.client.CloudStatus option) {
        DevMode.hookRan(CLOUDS);
        return Albedo.currentPolicy().cloudsHidden() ? net.minecraft.client.CloudStatus.OFF : option;
    }
}

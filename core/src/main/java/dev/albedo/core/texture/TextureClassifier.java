package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.config.Teams;

import java.util.Locale;

/**
 * Decides which {@link Category} a texture belongs to from its resource location alone, which works on every version
 * since 1.8 because only the folder names differ (plural {@code blocks/} and {@code items/} before 1.13).
 */
public final class TextureClassifier {
    /** The folders of the textures that the game downloads for players, as in "minecraft:skins/<hash>". */
    private static final String[] DOWNLOADED_FOLDERS = {"skins", "capes", "elytra"};

    private static final String[] ARMOR = {"elytra", "armor/", "equipment/humanoid", "equipment/wings"};

    private static final String[] BLOCK_ENTITY_FOLDERS = {
            // entity/shulker/ is deliberately absent: the same texture is used by the shulker mob.
            "chest/", "bed/", "conduit/", "decorated_pot/", "bell/", "enchanting_table_book", "end_portal", "end_gateway",
            "beacon_beam", "lectern_book", "copper_golem_statue", "shelf/",
    };

    private TextureClassifier() {}

    /** The key of a location such as "minecraft:textures/block/stone.png", where no namespace means "minecraft". */
    public static TextureKey classify(String location) {
        String folder = downloadedFolder(location);
        if (folder != null) return new TextureKey(Category.PLAYERS, "minecraft:" + folder);
        int colon = location.indexOf(':');
        return classify(colon < 0 ? "minecraft" : location.substring(0, colon), location);
    }

    /** Whether a texture is a player skin, cape or elytra that the game downloads, which has no resource file. */
    public static boolean isDownloaded(String location) {
        return downloadedFolder(location) != null;
    }

    /**
     * Whether a texture key has the layout of a player skin, whose transparent second layer (hat, jacket, sleeves) must stay
     * transparent: the default skins and the downloaded skins, but not capes and elytra.
     */
    public static boolean isPlayerSkin(TextureKey key) {
        return key.category() == Category.PLAYERS && !key.id().equals("minecraft:capes") && !key.id().equals("minecraft:elytra");
    }

    /** The part of a player that a texture covers, or null for a texture that players do not wear. */
    static Teams.Part partOf(TextureKey key) {
        String name = key.id().substring(key.id().indexOf(':') + 1);
        if (isPlayerSkin(key)) return Teams.Part.SKIN;
        if (key.category() != Category.PLAYERS && key.category() != Category.ENTITIES) return null;
        if (name.equals("capes")) return Teams.Part.CAPE;
        // The elytra, the armor folder up to 1.21.1 and its two folders since then.
        for (String armor : ARMOR) if (name.startsWith(armor)) return Teams.Part.ARMOR;
        return null;
    }

    /** Whether a texture is one piece of a connected texture (OptiFine, MCPatcher or Continuity), which Bevel and Outline leave alone. */
    public static boolean isConnected(String location) {
        return normalise(location).contains("/ctm/");
    }

    /**
     * Whether a texture can be the face of a full block: the blocks, and the sprites in a folder of their own that the models of
     * a resource pack or a mod use, which have no {@code textures/} prefix.
     */
    static boolean isBlockFace(String location, TextureKey key) {
        if (key.category() == Category.BLOCKS) return true;
        return key.category() == Category.OTHER && !location.contains("textures/") && !location.contains(":gui/");
    }

    /** The lower-case path of a location with forward slashes and without the parts of {@link ResourcePath#strip}. */
    static String normalise(String location) {
        return ResourcePath.strip(location.toLowerCase(Locale.ROOT).replace('\\', '/'));
    }

    /**
     * Gives the vanilla folder for each kind of OptiFine and MCPatcher texture ({@code optifine/}, {@code mcpatcher/}),
     * so that these textures change with the textures they replace.
     */
    static String optiFine(String path) {
        String p;
        if (path.startsWith("optifine/")) p = path.substring("optifine/".length());
        else if (path.startsWith("mcpatcher/")) p = path.substring("mcpatcher/".length());
        else return path;
        if (p.startsWith("ctm/")) return "block/" + ctmBlock(p.substring("ctm/".length()));
        if (p.startsWith("cit/")) return "item/" + p.substring("cit/".length());
        if (p.startsWith("sky/")) return "environment/" + p;
        if (p.startsWith("colormap/")) return p;
        if (p.startsWith("random/entity/")) return p.substring("random/".length());
        if (p.startsWith("mob/")) return "entity/" + p.substring("mob/".length());
        return path;
    }

    private static TextureKey classify(String namespace, String location) {
        String p = optiFine(normalise(location));
        int slash = p.indexOf('/');
        String folder = slash < 0 ? p : p.substring(0, slash);
        String rest = slash < 0 ? p : p.substring(slash + 1);
        String ns = namespace == null || namespace.isEmpty() ? "minecraft" : namespace.toLowerCase(Locale.ROOT);
        return new TextureKey(category(folder, rest), ns + ":" + rest);
    }

    /**
     * The folder of a downloaded texture name ("minecraft:skins/<hash>"), or null for other names, which have the
     * {@code textures/} prefix or the {@code .png} suffix of a resource.
     */
    private static String downloadedFolder(String location) {
        int colon = location.indexOf(':');
        if (colon >= 0 && !location.substring(0, colon).equals("minecraft")) return null;
        String path = location.substring(colon + 1);
        int slash = path.indexOf('/');
        if (slash < 0 || path.endsWith(".png")) return null;
        String folder = path.substring(0, slash);
        for (String f : DOWNLOADED_FOLDERS) if (f.equals(folder)) return f;
        return null;
    }

    /** The block id of a connected texture: the OptiFine defaults by number, a resource pack by its folder. */
    private static String ctmBlock(String rest) {
        String[] parts = rest.split("/");
        if (parts.length == 1) return "ctm";
        if (!parts[0].equals("default")) return parts[0];
        if (parts.length > 2) return parts[1].replaceFirst("^[0-9]+_", ""); // default/0_glass_white/12
        if (parts[1].matches("1[2-5]")) return "bookshelf";
        return parts[1].equals("66") ? "sandstone_normal" : "glass";
    }

    private static Category category(String folder, String rest) {
        if (folder.equals("block") || folder.equals("blocks")) {
            // destroy_stage_0 and, from 26.3, destroy_oit_stage_0.
            if (rest.startsWith("destroy_")) return Category.BLOCK_BREAKING;
            if (isFluid(rest)) return Category.FLUIDS;
            if (rest.startsWith("item_frame") || rest.startsWith("glow_item_frame") || rest.startsWith("itemframe")) {
                return Category.DECORATIONS;
            }
            // From 26.2 on, where the game draws signs as blocks: "oak_sign" and "oak_hanging_sign".
            return rest.endsWith("_sign") ? Category.DECORATIONS : Category.BLOCKS;
        }
        if (folder.equals("item") || folder.equals("items")) return Category.ITEMS;
        if (folder.equals("particle") || folder.equals("particles")) return Category.PARTICLES;
        if (folder.equals("colormap")) return Category.COLORMAPS;
        if (folder.equals("painting") || folder.equals("map")) return Category.DECORATIONS;
        if (folder.equals("environment")) {
            if (rest.contains("cloud")) return Category.CLOUDS;
            if (rest.startsWith("rain") || rest.startsWith("snow")) return Category.WEATHER;
            return Category.SKY;
        }
        if (folder.equals("entity")) {
            if (isPlayer(rest)) return Category.PLAYERS;
            if (isDecoration(rest)) return Category.DECORATIONS;
            if (isBlockEntity(rest)) return Category.BLOCK_ENTITIES;
            return Category.ENTITIES;
        }
        if (folder.equals("models")) return Category.ENTITIES; // armor layers
        if (folder.equals("trims")) return Category.ENTITIES;
        return Category.OTHER;
    }

    private static boolean isFluid(String name) {
        return name.startsWith("water_") || name.startsWith("lava_") || name.equals("water_overlay")
                || name.startsWith("fluid/") || name.contains("/fluid/") || name.endsWith("_still") || name.endsWith("_flow")
                || name.endsWith("_flowing");
    }

    private static boolean isPlayer(String rest) {
        return rest.startsWith("player/") || rest.equals("steve") || rest.equals("alex");
    }

    /** Signs (1.8.9 "sign", then "signs/oak" and "signs/hanging/oak" until 26.1) and banners. */
    private static boolean isDecoration(String rest) {
        return rest.equals("sign") || rest.startsWith("signs/") || rest.startsWith("banner/") || rest.startsWith("banner_base");
    }

    private static boolean isBlockEntity(String rest) {
        for (String f : BLOCK_ENTITY_FOLDERS) if (rest.startsWith(f)) return true;
        return false;
    }
}

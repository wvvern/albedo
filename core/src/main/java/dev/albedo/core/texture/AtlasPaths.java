package dev.albedo.core.texture;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class AtlasPaths {
    private static final Map<String, String> PREFIXLESS = new HashMap<String, String>();

    static {
        PREFIXLESS.put("particles", "particle");
        PREFIXLESS.put("paintings", "painting");
        PREFIXLESS.put("celestials", "environment/celestial");
        PREFIXLESS.put("gui", "gui/sprites");
        PREFIXLESS.put("map_decorations", "map/decorations");
        PREFIXLESS.put("mob_effects", "mob_effect");
    }

    private AtlasPaths() {}

    public static String spriteLocation(String atlas, String sprite) {
        String folder = PREFIXLESS.get(atlasName(atlas));
        if (folder == null) return sprite;
        int colon = sprite.indexOf(':');
        String ns = colon < 0 ? "minecraft" : sprite.substring(0, colon);
        String path = colon < 0 ? sprite : sprite.substring(colon + 1);
        if (path.startsWith(folder + "/")) return sprite;
        return ns + ":" + folder + "/" + path;
    }

    static String atlasName(String atlas) {
        String a = ResourcePath.strip(atlas.toLowerCase(Locale.ROOT));
        return a.substring(a.lastIndexOf('/') + 1);
    }
}

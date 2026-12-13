package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The parts of the textures of mobs, players and things that show in a small picture. */
final class Parts {
    /** x, y, width and height of the part, and the width of the whole texture that they count in. */
    private static final Map<String, int[]> PARTS = new HashMap<String, int[]>();

    static {
        for (String id : new String[]{"enderman", "blaze", "pig", "pig_temperate", "temperate_pig", "pig_cold", "cold_pig",
            "pig_warm", "warm_pig", "slime", "zombie_villager"}) {
            PARTS.put(id, new int[]{8, 8, 8, 8, 64});
        }
        for (String id : new String[]{"cow", "cow_temperate", "temperate_cow", "cow_cold", "cold_cow", "cow_warm", "warm_cow", "mooshroom",
            "red_mooshroom", "mooshroom_red"}) {
            PARTS.put(id, new int[]{6, 6, 8, 8, 64});
        }
        for (String id : new String[]{"spider", "cave_spider"}) PARTS.put(id, new int[]{40, 12, 8, 8, 64});
        for (String id : new String[]{"villager", "witch"}) PARTS.put(id, new int[]{8, 10, 8, 8, 64});
        PARTS.put("iron_golem", new int[]{8, 10, 8, 8, 128});
        PARTS.put("sheep", new int[]{8, 8, 6, 6, 64});
    }

    /** Mobs with the body of a player, and those of them with thin arms and legs. */
    private static final List<String> HUMANS = Arrays.asList("zombie", "husk", "drowned", "zombie_pigman", "zombified_piglin", "skeleton", "stray",
            "wither_skeleton", "bogged"), THIN = HUMANS.subList(5, 9);
    private static final int[] BANNER = {1, 1, 20, 20, 64}, BED = {6, 6, 16, 16, 64};
    private static final int[] SIGN = {2, 2, 24, 12, 64}, HANGING_SIGN = {2, 14, 14, 10, 64};
    /** The signs of 26.2 and later. */
    private static final int[] BLOCK_SIGN = {0, 2, 24, 12, 32}, HANGING_BLOCK_SIGN = {2, 16, 14, 10, 32};

    private Parts() {}

    /** The part that stands for the whole texture, or null when all of it does. */
    static int[] of(Category c, String id) {
        String path = id.substring(id.indexOf(':') + 1), name = path.substring(path.lastIndexOf('/') + 1);
        if (c == Category.ENTITIES) return path.startsWith("armor/") || path.startsWith("equipment/") ? null : PARTS.get(name);
        if (c == Category.DECORATIONS) return path.startsWith("banner") ? BANNER : null;
        return c == Category.BLOCK_ENTITIES && path.startsWith("bed/") ? BED : null;
    }

    /** The board of a sign with all of its edges, so without the middle of a wide one, or null for another texture. */
    static PixelBuffer.Heap sign(String id, PixelBuffer.Heap img) {
        String path = id.substring(id.indexOf(':') + 1);
        boolean block = path.endsWith("_sign");
        if (!block && !path.equals("sign") && !path.startsWith("signs/")) return null;
        boolean hangs = path.startsWith("signs/hanging/") || path.endsWith("_hanging_sign");
        int[] b = block ? hangs ? HANGING_BLOCK_SIGN : BLOCK_SIGN : hangs ? HANGING_SIGN : SIGN;
        PixelBuffer.Heap out = new PixelBuffer.Heap(16, 16);
        int half = Math.min(8, b[2] / 2), y = (16 - b[3]) / 2;
        Thumbnails.draw(img, b[0], b[1], half, b[3], b[4], out, 8 - half, y, half, b[3]);
        return Thumbnails.draw(img, b[0] + b[2] - half, b[1], half, b[3], b[4], out, 8, y, half, b[3]);
    }

    static PixelBuffer.Heap player(PixelBuffer.Heap skin) {
        PixelBuffer.Heap out = new PixelBuffer.Heap(16, 32);
        boolean two = skin.height() == skin.width();
        // The right arm of a narrow skin ends 2 pixels earlier.
        int arm = two && Colors.alpha(skin.getArgb(54 * skin.width() / 64, 20 * skin.width() / 64)) == 0 ? 3 : 4;
        put(skin, 4, 20, 4, 12, out, 4, 20);
        put(skin, 20, 20, 8, 12, out, 4, 8);
        put(skin, 44, 20, arm, 12, out, 4 - arm, 8);
        put(skin, 8, 8, 8, 8, out, 4, 0);
        if (two) {
            put(skin, 20, 52, 4, 12, out, 8, 20);
            put(skin, 36, 52, arm, 12, out, 12, 8);
            put(skin, 4, 36, 4, 12, out, 4, 20);
            put(skin, 4, 52, 4, 12, out, 8, 20);
            put(skin, 20, 36, 8, 12, out, 4, 8);
            put(skin, 44, 36, arm, 12, out, 4 - arm, 8);
            put(skin, 52, 52, arm, 12, out, 12, 8);
        } else {
            mirrored(skin, 4, 20, 4, 12, out, 8, 20);
            mirrored(skin, 44, 20, 4, 12, out, 12, 8);
        }
        put(skin, 40, 8, 8, 8, out, 4, 0);
        return out;
    }

    /** The front of a mob that stands like a player, or null for another one. */
    static PixelBuffer.Heap mob(String id, PixelBuffer.Heap skin) {
        String name = id.substring(id.lastIndexOf('/') + 1);
        PixelBuffer.Heap out = new PixelBuffer.Heap(16, 32);
        if (name.equals("creeper")) {
            put(skin, 8, 8, 8, 8, out, 4, 6);
            put(skin, 20, 20, 8, 12, out, 4, 14);
            put(skin, 4, 20, 4, 6, out, 4, 26);
            mirrored(skin, 4, 20, 4, 6, out, 8, 26);
            return out;
        }
        if (!HUMANS.contains(name)) return null;
        boolean thin = THIN.contains(name);
        put(skin, 8, 8, 8, 8, out, 4, 0);
        put(skin, 20, 20, 8, 12, out, 4, 8);
        if (thin) {
            put(skin, 42, 18, 2, 12, out, 2, 8);
            mirrored(skin, 42, 18, 2, 12, out, 12, 8);
            put(skin, 2, 18, 2, 12, out, 5, 20);
            mirrored(skin, 2, 18, 2, 12, out, 9, 20);
        } else {
            put(skin, 44, 20, 4, 12, out, 0, 8);
            mirrored(skin, 44, 20, 4, 12, out, 12, 8);
            put(skin, 4, 20, 4, 12, out, 4, 20);
            mirrored(skin, 4, 20, 4, 12, out, 8, 20);
        }
        if (skin.height() == skin.width()) put(skin, 40, 8, 8, 8, out, 4, 0);
        return out;
    }

    private static void put(PixelBuffer.Heap img, int x, int y, int w, int h, PixelBuffer.Heap out, int ox, int oy) {
        Thumbnails.draw(img, x, y, w, h, 64, out, ox, oy, w, h);
    }

    /** A left arm or leg, which old skins and most mobs draw as the right one in a mirror. */
    private static void mirrored(PixelBuffer.Heap img, int x, int y, int w, int h, PixelBuffer.Heap out, int ox, int oy) {
        for (int i = 0; i < w; i++) put(img, x + w - 1 - i, y, 1, h, out, ox + i, oy);
    }
}

package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.texture.Thumbnails;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Paints the small worlds of the menu. A block of the first one has 16 units of the menu. */
final class Scenes {
    /** A cut through a world, from the top, where each letter is a block and a point is air. */
    private static final String[] MAP = {
        ".............................................",
        ".............................................",
        "s........PPPPPPPPP.......LLL.............Iss.",
        "ss..LL...PPGGPGGPP......LLLLL...WR......ssDss",
        "sD.LLLL..BBGGBGGBB......LLLLL..WURW....sssscs",
        "ssI.O..t.BBBBPBBBB.f.t....O.t..UUUUf.t.sIssss",
        "ggggggggggggggggggggwwwwgggggggggaawwwaaggggg",
        "dddddsddddddddddddddaaaadddddsdddaaaaaaadddsd",
        "ssDsssssIsssccsssssNssssssssssssIsssssDssssss",
        "sssssDsssscccccsssssssIsssssssNssssscccssssIs",
        "ssssssssscccccccsssDsssssssssssssssccccsDssss"};
    private static final int GRASS_ROW = 6;
    /** What does not fill its block, so that the blocks beside it still end there. */
    private static final String OPEN = ".tfGwL";
    /** The sides of a block are darker than its top, as in the game, else a white world is one white area. */
    private static final int SIDE = 91, EDGE = 78, RIM = 60;
    private static final int SHADE = 0x58000000, HALF_SHADE = 0x40000000, DARK = 0x88000000, ROUND_SHADOW = 0x70000000, CAPE = 0xFF8A2A3A;

    private final Thumbnails textures;
    private final Skyline skies;

    Scenes(Thumbnails textures, Skyline skies) {
        this.textures = textures;
        this.skies = skies;
    }

    PixelBuffer.Heap blocks(Profile p, Picture.Size size, BooleanSupplier stale) {
        int w = size.w, h = size.h, unit = size.unit, block = unit * Thumbnails.SIZE;
        PixelBuffer.Heap out = skies.behind(p, w, h, stale);
        if (out == null) return null;
        int units = h / unit, under = units < 100 ? 0 : units < 130 ? 1 : units < 150 ? 2 : 3, base = GRASS_ROW + under;
        Policy policy = Policy.of(p);
        Map<Character, PixelBuffer.Heap> tiles = new HashMap<Character, PixelBuffer.Heap>();
        for (int y = 0; y < h; y++) {
            int up = h - 1 - y, r = base - up / block, ty = 15 - up % block / unit;
            if (r < 0) continue;
            for (int x = 0; x < w; x++) {
                int col = x / block, tx = x % block / unit;
                char b = at(r, col);
                if (b == '.') continue;
                PixelBuffer.Heap t = tiles.computeIfAbsent(b, k -> block(policy, k));
                int argb = t.getArgb(tx, ty);
                if (full(r, col)) {
                    boolean rim = x % block == 0 && !full(r, col - 1) || x % block == block - 1 && !full(r, col + 1)
                            || up % block == block - 1 && !full(r - 1, col);
                    argb = shaded(argb, rim ? RIM : ty < 2 ? 100 : ty == 15 || tx == 15 ? EDGE : SIDE);
                }
                out.setArgb(x, y, Thumbnails.over(argb, out.getArgb(x, y)));
            }
        }
        return out;
    }

    private static char at(int row, int col) { return row < 0 ? '.' : MAP[row].charAt(Math.floorMod(col, MAP[row].length())); }

    private static boolean full(int row, int col) { return OPEN.indexOf(at(row, col)) < 0; }

    private PixelBuffer.Heap block(Policy policy, char letter) {
        switch (letter) {
            case 'L': return tile(policy, "oak_leaves", "leaves_oak");
            case 'P': return tile(policy, "oak_planks", "planks_oak");
            case 'G': return tile(policy, "glass");
            case 'W': return tile(policy, "white_wool", "wool_colored_white");
            case 'R': return tile(policy, "red_wool", "wool_colored_red");
            case 'U': return tile(policy, "blue_wool", "wool_colored_blue");
            case 'B': return tile(policy, "bricks", "brick");
            case 'O': return tile(policy, "spruce_log_top", "log_spruce_top");
            case 't': return tile(policy, "short_grass", "grass", "tallgrass");
            case 'f': return tile(policy, "poppy", "flower_rose");
            case 'g': return grass(policy);
            case 'd': return tile(policy, "dirt");
            case 'a': return tile(policy, "sand");
            case 's': return tile(policy, "stone");
            case 'c': return tile(policy, "cobblestone");
            case 'D': return tile(policy, "diamond_ore");
            case 'I': return tile(policy, "iron_ore");
            case 'N': return tile(policy, "gold_ore");
            case 'w':
                PixelBuffer.Heap water = textures.picture(policy, Category.FLUIDS, "minecraft:water_still");
                return water == null ? empty() : water;
            default: throw new IllegalArgumentException(String.valueOf(letter));
        }
    }

    private PixelBuffer.Heap grass(Policy policy) {
        PixelBuffer.Heap side = tile(policy, "grass_block_side", "grass_side");
        return put(tile(policy, "grass_block_side_overlay", "grass_side_overlay"), side, 0, 0, 1);
    }

    /** The first of the names that this version of the game has, or nothing to see. */
    private PixelBuffer.Heap tile(Policy policy, String... names) {
        for (String n : names) {
            PixelBuffer.Heap t = textures.picture(policy, Category.BLOCKS, "minecraft:" + n);
            if (t != null) return t;
        }
        return empty();
    }

    private static PixelBuffer.Heap empty() { return new PixelBuffer.Heap(Thumbnails.SIZE, Thumbnails.SIZE); }

    /** How many units of {@link #world} a pixel of a texture has. */
    static int worldScale(int units) { return units > 120 ? 2 : 1; }

    /** The left edge of the first or second player of {@link #world}, whose feet are one block above its lower edge. */
    static int playerX(int w, int i) { return Math.round(w * (i == 0 ? 0.24f : 0.64f)); }

    PixelBuffer.Heap world(Profile p, Picture.Size size, BooleanSupplier stale) {
        int w = size.w, h = size.h;
        PixelBuffer.Heap out = skies.behind(p, w, h, stale);
        if (out == null) return null;
        Policy policy = Policy.of(p);
        int z = worldScale(h / size.unit) * size.unit, t = 16 * z, ground = h - t;
        PixelBuffer.Heap stone = block(policy, 's'), grass = grass(policy), ore = block(policy, 'D');
        for (int x = 0; x < w; x += t) put(grass, out, x, ground, z);
        int[][] cave = {{0, 1}, {0, 2}, {0, 3}, {1, 3}, {2, 3}};
        for (int[] c : cave) put(stone, out, c[0] * t, ground - c[1] * t, z);
        put(ore, out, t, ground - t, z);
        if (p.is(Toggle.SHADING)) {
            fill(out, t, ground - 2 * t, 2 * t, t, SHADE);
            fill(out, 2 * t, ground - t, t, t, HALF_SHADE);
        }
        if (!p.is(Toggle.FULLBRIGHT)) fill(out, 0, 0, 3 * t, h, DARK);
        if (p.is(Toggle.FOLIAGE)) {
            PixelBuffer.Heap plant = block(policy, 't'), flower = block(policy, 'f');
            for (int i : new int[]{3, 5, 8, 9, 13, 14, 17, 20, 23}) put(i % 5 == 3 ? flower : plant, out, i * t, ground - t, z);
        }
        String[][] skins = {{"player/wide/steve", "steve"}, {"player/slim/alex", "alex"}};
        PixelBuffer.Heap armor = p.is(Toggle.ARMOR) ? textures.armor(policy, "diamond") : null;
        for (int i = 0; i < skins.length; i++) {
            int x = playerX(w, i), y = ground - 32 * z;
            if (p.is(Toggle.SHADOWS)) {
                fill(out, x + z, ground, 14 * z, 2 * z, ROUND_SHADOW);
                fill(out, x + 4 * z, ground + 2 * z, 8 * z, z, ROUND_SHADOW);
            }
            if (p.is(Toggle.CAPE)) fill(out, x + 2 * z, y + 9 * z, 13 * z, 14 * z, CAPE);
            for (String name : skins[i]) {
                PixelBuffer.Heap player = textures.picture(policy, Category.PLAYERS, "minecraft:" + name);
                if (player == null) continue;
                put(player, out, x, y, z);
                break;
            }
            if (armor != null) put(armor, out, x, y, z);
        }
        return out;
    }

    private static int shaded(int argb, int percent) {
        return Colors.argb(Colors.alpha(argb), Colors.red(argb) * percent / 100, Colors.green(argb) * percent / 100,
                Colors.blue(argb) * percent / 100);
    }

    private static void fill(PixelBuffer.Heap out, int x0, int y0, int w, int h, int argb) {
        for (int y = Math.max(0, y0); y < Math.min(out.height(), y0 + h); y++) {
            for (int x = Math.max(0, x0); x < Math.min(out.width(), x0 + w); x++) out.setArgb(x, y, Thumbnails.over(argb, out.getArgb(x, y)));
        }
    }

    /** Draws a picture over another with {@code scale} pixels for each of its own, and cuts what is outside. */
    static PixelBuffer.Heap put(PixelBuffer.Heap img, PixelBuffer.Heap out, int x0, int y0, int scale) {
        for (int y = Math.max(0, y0); y < Math.min(out.height(), y0 + img.height() * scale); y++) {
            for (int x = Math.max(0, x0); x < Math.min(out.width(), x0 + img.width() * scale); x++) {
                out.setArgb(x, y, Thumbnails.over(img.getArgb((x - x0) / scale, (y - y0) / scale), out.getArgb(x, y)));
            }
        }
        return out;
    }
}

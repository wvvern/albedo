package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Small pictures of the loaded textures in the look of any profile, painted as for the game. Every method is safe on any
 * thread. A picture has 16 by 16 pixels, and a player or a mob that stands like one 16 by 32. The game loads the texture of a mob, player
 * or sign only when it draws one, so a picture of those can need the file.
 */
public final class Thumbnails {
    /** Reads textures of the resource packs that the game has not loaded. */
    public interface Files {
        /** @return null when no resource pack has the file */
        PixelBuffer.Heap read(String location) throws IOException;
    }

    /** The folders of the textures that the game does not put in an atlas at the start. */
    private static final String[] LATE = {"entity/", "models/", "painting/", "particle/", "environment/"};
    public static final int SIZE = 16;
    /** The sheet of all paintings, the widest of those files in the game, is so wide. */
    private static final int LATE_WIDTH = 256;
    /** The colors of the plains, which the game puts over the gray textures of plants and water. */
    private static final int GRASS = 0xFF91BD59, LEAVES = 0xFF77AB2F, WATER = 0xFF3F76E4;
    /** How far apart the parts of an average color are when the texture is not a gray one that the game colors. */
    private static final int COLORED = 24;
    private static final String STONE = "minecraft:stone";

    /** A kept texture, or one tile of a kept sheet. */
    private static final class Found {
        final TextureStore.Entry entry;
        final Layout.Tile tile;

        Found(TextureStore.Entry entry, Layout.Tile tile) {
            this.entry = entry;
            this.tile = tile;
        }
    }

    private final TextureStore store;
    private final Files files;
    private final Consumer<Throwable> errors;
    private final Stamped<Map<TextureKey, Found>> index = new Stamped<Map<TextureKey, Found>>();
    /** What was in the files, also when that is nothing. */
    private final Stamped<Map<TextureKey, Optional<Found>>> late = new Stamped<Map<TextureKey, Optional<Found>>>();

    public Thumbnails(TextureStore store, Files files, Consumer<Throwable> errors) {
        this.store = store;
        this.files = files;
        this.errors = errors;
    }

    /** A number that changes when a picture can look different in the same profile. */
    public int stamp() { return store.packChanges(); }

    /** Whether some of the textures have see-through parts that a look can change. */
    public boolean seeThrough(Category c, Collection<String> ids) {
        for (String id : ids) {
            Found f = find(new TextureKey(c, id));
            if (f != null && f.entry.seeThrough()) return true;
        }
        return false;
    }

    private boolean has(Category c, String id) { return find(new TextureKey(c, id)) != null; }

    /**
     * The picture of a texture: the front of a chest, a whole mob that stands like a player, the face of another known one, a whole
     * player, or the first frame of any other.
     *
     * @return null when the game does not have the texture
     */
    public Thumbnail picture(Policy policy, Category c, String id) {
        TextureKey key = new TextureKey(c, id);
        Found f = load(key);
        if (f == null) return null;
        Layout layout = f.tile == null ? f.entry.layout : Layout.of(f.tile);
        PixelBuffer.Heap frame = frame(f);
        if (frame.width() == 0 || frame.height() == 0) return null; // a sheet smaller than its grid has empty tiles
        boolean gpuHue = f.tile == null && f.entry.painted().gpuHue;
        List<Appearance> looks = layout.looks(policy);
        PixelBuffer.Heap painted = frame.copy();
        layout.paint(looks, painted, gpuHue);
        int tint = tint(policy, f, key);
        int[] texels = new int[frame.argb().length];
        boolean moves = gpuHue && layout.chromaTexels(looks, frame, frame.width(), frame.height(), texels);
        if (!moves) return new Thumbnail(cut(c, id, tinted(painted, tint)), null, 0);
        return new Thumbnail(cut(c, id, painted), cut(c, id, painted, texels), tint);
    }

    /** The texel of each pixel that {@link #cut} leaves of the painted image. */
    private int[] cut(Category c, String id, PixelBuffer.Heap painted, int[] texels) {
        PixelBuffer.Heap places = new PixelBuffer.Heap(painted.width(), painted.height());
        int[] px = places.argb();
        for (int i = 0; i < px.length; i++) px[i] = Colors.alpha(painted.argb()[i]) == 0 ? 0 : 0xFF000000 | i;
        int[] out = cut(c, id, places).argb();
        for (int i = 0; i < out.length; i++) out[i] = out[i] == 0 ? 0 : texels[out[i] & 0xFFFFFF];
        return out;
    }

    /** The part of a texture that its picture shows. */
    private PixelBuffer.Heap cut(Category c, String id, PixelBuffer.Heap img) {
        if (c == Category.PLAYERS) return Parts.player(img);
        if (c == Category.BLOCK_ENTITIES && id.startsWith("minecraft:chest/")) return chest(img);
        PixelBuffer.Heap whole = c == Category.ENTITIES ? Parts.mob(id, img) : c == Category.DECORATIONS ? Parts.sign(id, img) : null;
        if (whole != null) return whole;
        int[] part = Parts.of(c, id);
        PixelBuffer.Heap out = new PixelBuffer.Heap(SIZE, SIZE);
        if (part != null) return draw(img, part[0], part[1], part[2], part[3], part[4], out, 0, 0, SIZE, SIZE);
        int longest = Math.max(img.width(), img.height());
        int w = Math.max(1, SIZE * img.width() / longest), h = Math.max(1, SIZE * img.height() / longest);
        return draw(img, 0, 0, img.width(), img.height(), img.width(), out, (SIZE - w) / 2, (SIZE - h) / 2, w, h);
    }

    /** Stone with the cracks of a block that breaks, or the cracks alone when there is none. Null when the game does not have them. */
    public Thumbnail cracked(Policy policy, String id) {
        Thumbnail cracks = picture(policy, Category.BLOCK_BREAKING, id), stone = picture(policy, Category.BLOCKS, STONE);
        return cracks == null || stone == null ? cracks : stone.under(cracks);
    }

    /** The front of a player in the look of a team, or null when the game does not have the skin. */
    public Thumbnail player(String id, Appearance team) {
        Found f = load(new TextureKey(Category.PLAYERS, id));
        if (f == null) return null;
        PixelBuffer.Heap img = f.entry.original.copy();
        f.entry.layout.paintTeam(team, img);
        return new Thumbnail(Parts.player(img), null, 0);
    }

    /** The whole texture in its look and the colors of the plains, or null when the game does not have it. */
    public PixelBuffer.Heap texture(Policy policy, Category c, String id) {
        TextureKey key = new TextureKey(c, id);
        Found f = load(key);
        if (f == null) return null;
        Layout layout = f.tile == null ? f.entry.layout : Layout.of(f.tile);
        PixelBuffer.Heap out = frame(f).copy();
        layout.paint(layout.looks(policy), out, false);
        return tinted(out, tint(policy, f, key));
    }

    /** The original pixels: a tile of a sheet, or only the first frame of an animation, which can have many. */
    private static PixelBuffer.Heap frame(Found f) {
        PixelBuffer.Heap img = f.entry.original;
        if (f.tile != null) return f.entry.layout.copy(img, f.tile);
        int h = Effects.frameHeight(img);
        return h == img.height() ? img : new PixelBuffer.Heap(img.width(), h, Arrays.copyOf(img.argb(), img.width() * h));
    }

    /** The color of the plains that the game puts over a texture, or 0 for none. */
    private static int tint(Policy policy, Found f, TextureKey key) {
        Integer average = f.entry.averages.get(key);
        return policy.removeTint(key.category()) || average == null || !gray(average) ? 0 : tint(key.category(), key.id());
    }

    private static PixelBuffer.Heap tinted(PixelBuffer.Heap img, int tint) {
        int[] px = img.argb();
        for (int i = 0; i < px.length && tint != 0; i++) px[i] = times(px[i], tint);
        return img;
    }

    private static int tint(Category c, String id) {
        if (c == Category.FLUIDS) return id.contains("water") ? WATER : 0;
        if (c != Category.BLOCKS) return 0;
        if (id.contains("leaves")) return LEAVES;
        return id.endsWith("grass") || id.endsWith("fern") || id.endsWith("grass_block_top") || id.endsWith("grass_top")
                || id.endsWith("_overlay") ? GRASS : 0;
    }

    private static boolean gray(int argb) {
        int r = Colors.red(argb), g = Colors.green(argb), b = Colors.blue(argb);
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < COLORED;
    }

    static int times(int argb, int by) {
        return Colors.argb(Colors.alpha(argb), Colors.red(argb) * Colors.red(by) / 255, Colors.green(argb) * Colors.green(by) / 255,
                Colors.blue(argb) * Colors.blue(by) / 255);
    }

    private PixelBuffer.Heap chest(PixelBuffer.Heap img) {
        PixelBuffer.Heap out = new PixelBuffer.Heap(SIZE, SIZE);
        // From 1.15 on, where a double chest has a texture for each half, the faces are upside down.
        boolean down = has(Category.BLOCK_ENTITIES, "minecraft:chest/normal_left");
        int x = down ? 42 : 14;
        draw(img, x, 14, 14, 5, 64, out, 1, 1, 14, 5);
        draw(img, x, 33, 14, 10, 64, out, 1, 6, 14, 10);
        if (down) {
            flip(out, 1, 5);
            flip(out, 6, 10);
        }
        return out;
    }

    private static void flip(PixelBuffer.Heap img, int top, int rows) {
        for (int y = 0; y < rows / 2; y++) {
            for (int x = 0; x < img.width(); x++) {
                int a = img.getArgb(x, top + y), b = img.getArgb(x, top + rows - 1 - y);
                img.setArgb(x, top + y, b);
                img.setArgb(x, top + rows - 1 - y, a);
            }
        }
    }

    /** Draws a part of an image over another, where the part counts pixels of an image that is {@code base} wide. */
    static PixelBuffer.Heap draw(PixelBuffer img, int x, int y, int w, int h, int base, PixelBuffer.Heap out, int ox, int oy, int ow, int oh) {
        for (int j = 0; j < oh; j++) {
            int sy = (int) ((y + (j + 0.5f) * h / oh) * img.width() / base);
            if (sy >= img.height()) continue;
            for (int i = 0; i < ow; i++) {
                int sx = (int) ((x + (i + 0.5f) * w / ow) * img.width() / base);
                if (sx < img.width()) out.setArgb(ox + i, oy + j, over(img.getArgb(sx, sy), out.getArgb(ox + i, oy + j)));
            }
        }
        return out;
    }

    /** One color over another. */
    static int over(int top, int below) {
        int a = Colors.alpha(top), b = Colors.alpha(below);
        if (a == 255 || b == 0) return top;
        if (a == 0) return below;
        int rest = b * (255 - a) / 255, sum = a + rest;
        return Colors.argb(sum, (Colors.red(top) * a + Colors.red(below) * rest) / sum, (Colors.green(top) * a + Colors.green(below) * rest) / sum,
                (Colors.blue(top) * a + Colors.blue(below) * rest) / sum);
    }

    private Found find(TextureKey key) { return index.get(store.packChanges(), this::build).get(key); }

    /** As {@link #find}, but also from a file, which takes too long for the thread of the game. */
    private Found load(TextureKey key) {
        Found f = find(key);
        return f != null ? f : late.get(store.packChanges(), ConcurrentHashMap::new).computeIfAbsent(key, this::read).orElse(null);
    }

    /** A picture shows no more than this, and the files of a large resource pack would fill the memory. */
    private static PixelBuffer.Heap small(PixelBuffer.Heap img) {
        int step = 1;
        while (img.width() / step > LATE_WIDTH && img.width() % (step * 2) == 0 && img.height() % (step * 2) == 0) step *= 2;
        if (step == 1) return img;
        PixelBuffer.Heap out = new PixelBuffer.Heap(img.width() / step, img.height() / step);
        for (int y = 0; y < out.height(); y++) {
            for (int x = 0; x < out.width(); x++) out.setArgb(x, y, img.getArgb(x * step + step / 2, y * step + step / 2));
        }
        return out;
    }

    private Optional<Found> read(TextureKey key) {
        TextureKey sheet = Layout.sheetOf(key), whole = sheet == null ? key : sheet;
        int colon = whole.id().indexOf(':') + 1;
        for (String folder : LATE) {
            String location = whole.id().substring(0, colon) + "textures/" + folder + whole.id().substring(colon) + ".png";
            Layout layout = Layout.of(location);
            if (!layout.key().equals(whole)) continue;
            try {
                PixelBuffer.Heap img = files.read(location);
                if (img == null) continue;
                TextureStore.Entry entry = new TextureStore.Entry(layout, small(img), TextureStore.RELOAD_ONLY, null, false);
                if (sheet == null) return Optional.of(new Found(entry, null));
                for (Layout.Tile t : layout.tiles()) if (t.key().equals(key)) return Optional.of(new Found(entry, t));
            } catch (IOException | RuntimeException e) {
                errors.accept(e);
            }
        }
        return Optional.empty();
    }

    private Map<TextureKey, Found> build() {
        Map<TextureKey, Found> out = new HashMap<TextureKey, Found>();
        // In name order, as in the catalog, so that of the textures with one id the vanilla one is the picture.
        for (TextureStore.Entry e : new TreeMap<String, TextureStore.Entry>(store.entries()).values()) {
            if (e.downloaded) continue;
            if (e.layout.tiles().isEmpty()) out.putIfAbsent(e.layout.key(), new Found(e, null));
            for (Layout.Tile t : e.layout.tiles()) if (e.averages.containsKey(t.key())) out.putIfAbsent(t.key(), new Found(e, t));
        }
        return out;
    }
}

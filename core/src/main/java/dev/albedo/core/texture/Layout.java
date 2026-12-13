package dev.albedo.core.texture;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Policy;
import dev.albedo.core.config.Appearance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A texture with its own key and optional named tiles, such as the 1.8.9 particle sheet, where each tile takes the
 * look of its own id and the pixels outside the tiles take the look of the texture.
 */
public final class Layout {
    /** A named rectangle in the cells of the grid of its texture. */
    static final class Tile {
        private final TextureKey key;
        private final int x;
        private final int y;
        private final int w;
        private final int h;

        Tile(TextureKey key, int x, int y, int w, int h) {
            this.key = key;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        TextureKey key() { return key; }

        int x() { return x; }

        int y() { return y; }

        int w() { return w; }

        int h() { return h; }
    }

    private final TextureKey key;
    private final int cols;
    private final int rows;
    private final List<Tile> tiles;
    /** True when the tiles, which do not overlap, fill the whole grid. */
    private final boolean covered;
    /** True for one piece of a connected texture, which gets no Bevel or Outline. */
    private final boolean connected;
    /** True for a player skin, whose looks always keep the transparent parts. */
    private final boolean skin;
    /** True for a texture that can be the face of a full block, which stays opaque in every look. */
    private final boolean blockFace;

    private Layout(TextureKey key, boolean connected, boolean skin, boolean blockFace) {
        this.key = key;
        this.cols = 1;
        this.rows = 1;
        this.tiles = Collections.emptyList();
        this.covered = false;
        this.connected = connected;
        this.skin = skin;
        this.blockFace = blockFace;
    }

    /** A sheet with tiles in a grid of {@code cols} x {@code rows} cells. */
    Layout(TextureKey key, int cols, int rows, List<Tile> tiles) {
        this.key = key;
        this.cols = cols;
        this.rows = rows;
        this.tiles = Collections.unmodifiableList(new ArrayList<Tile>(tiles));
        int cells = 0;
        for (Tile t : tiles) cells += t.w() * t.h();
        this.covered = cells == cols * rows;
        this.connected = false;
        this.skin = false;
        this.blockFace = false;
    }

    /** The tiles of the known sheet at {@code location}, or a layout without tiles. */
    public static Layout of(String location) {
        TextureKey key = TextureClassifier.classify(location);
        Layout sheet = Sheets.get(key);
        if (sheet != null) return sheet;
        return new Layout(key, TextureClassifier.isConnected(location), TextureClassifier.isPlayerSkin(key),
                TextureClassifier.isBlockFace(location, key));
    }

    /** The key of the sheet that has a tile with this key in the same category, or null. */
    public static TextureKey sheetOf(TextureKey tile) {
        return Sheets.sheetOf(tile);
    }

    /** This texture as a particle with the same id, so that the look and the groups of the particles apply to it. */
    Layout asParticle() {
        return new Layout(new TextureKey(Category.PARTICLES, key.id()), connected, false, false);
    }

    TextureKey key() { return key; }

    List<Tile> tiles() { return tiles; }

    /** The key of each cell of the grid, row by row, which is the one of the texture where no tile is. */
    TextureKey[] cells() {
        TextureKey[] out = new TextureKey[cols * rows];
        Arrays.fill(out, key);
        for (Tile t : tiles) {
            for (int y = t.y(); y < t.y() + t.h(); y++) Arrays.fill(out, y * cols + t.x(), y * cols + t.x() + t.w(), t.key());
        }
        return out;
    }

    /**
     * The look of the texture, then the look of each tile in order, where the texture has no look of its own when its
     * tiles cover it.
     */
    public List<Appearance> looks(Policy policy) {
        // A skin has two layers in one image, and a filled second layer (hat, jacket) covers the first.
        if (skin) return Collections.singletonList(policy.appearanceFor(key).withAlpha(Appearance.Alpha.KEEP));
        if (tiles.isEmpty()) return Collections.singletonList(policy.appearanceFor(key));
        List<Appearance> out = new ArrayList<Appearance>(tiles.size() + 1);
        out.add(covered ? Appearance.ORIGINAL : policy.appearanceFor(key));
        for (Tile t : tiles) out.add(policy.appearanceFor(t.key()));
        return Collections.unmodifiableList(out);
    }

    /**
     * Whether the game has to load the texture again for these looks: from 26.2 on a sign is a block, and the game chooses while it
     * loads whether the block can be see-through. A hidden sign would be black until then.
     */
    boolean needsReload(List<Appearance> looks) {
        if (key.category() != Category.DECORATIONS || !key.id().endsWith("_sign")) return false;
        Appearance look = looks.get(0);
        return look.mode() == Appearance.Mode.HIDDEN || look.changesAlpha() && look.color() >>> 24 < 255;
    }

    /**
     * Gives the image the looks from {@link #looks}, where each tile changes from its original pixels. An opaque block stays
     * opaque, so that nobody sees caves through the ground, and a hidden one is black.
     *
     * @param gpuHue whether a GPU pass adds the hue of moving Chroma colors in each frame, which only a texture without tiles can have
     * @return true if the image was changed
     */
    public boolean paint(List<Appearance> looks, PixelBuffer img, boolean gpuHue) {
        int[] opaque = blockFace && looks.get(0).changesAlpha() ? OpaqueFaces.alphas(img) : null;
        boolean sheetChanges = !looks.get(0).isOriginal();
        // A tile keeps its original pixels when neither the texture look nor its own look changes them.
        PixelBuffer.Heap[] parts = new PixelBuffer.Heap[tiles.size()];
        for (int i = 0; i < parts.length; i++) {
            if (sheetChanges || !looks.get(i + 1).isOriginal()) parts[i] = copy(img, tiles.get(i));
        }
        // A sheet with tiles gets its edge effects on each tile, not around the whole sheet.
        boolean changed = look(looks.get(0), img, key, edges(), gpuHue && tiles.isEmpty());
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == null) continue;
            boolean tileChanged = look(looks.get(i + 1), parts[i], tiles.get(i).key, true, false);
            if (changed || tileChanged) paste(parts[i], img, tiles.get(i));
            changed |= tileChanged;
        }
        if (opaque != null) OpaqueFaces.restore(img, opaque);
        return changed;
    }

    /** A copy of one tile, or of the whole image for null, in its look without a move of its colors. */
    PixelBuffer.Heap painted(Policy policy, PixelBuffer img, Tile tile) {
        if (tile != null) return new Layout(tile.key, false, false, false).painted(policy, copy(img, tile), null);
        PixelBuffer.Heap out = PixelBuffer.Heap.copyOf(img);
        List<Appearance> looks = new ArrayList<Appearance>();
        for (Appearance a : looks(policy)) looks.add(a.withEffects(a.bevel(), a.outline(), a.chroma().withSpeed(0)));
        paint(looks, out, false);
        return out;
    }

    /** Whether a pixel of the image is see-through and need not stay opaque. */
    boolean seeThrough(PixelBuffer.Heap img) {
        for (int argb : img.argb()) {
            if (Colors.alpha(argb) < 255) return !blockFace || OpaqueFaces.alphas(img) == null;
        }
        return false;
    }

    /** Gives the image of something that players wear the look of a team. */
    void paintTeam(Appearance look, PixelBuffer img) {
        if (look.mode() == Appearance.Mode.RECOLOR) Recolor.applyTeam(look, img);
        else PixelTransformer.apply(look, img);
        effects(look, img, key, edges(), false);
    }

    /**
     * Puts the {@link ChromaTexels} of one frame of {@code w} by {@code h} pixels into {@code out}, for a texture that
     * {@link #paint} painted with {@code gpuHue} from {@code original}.
     *
     * @return false when the colors of the texture do not move, which leaves {@code out} as it is
     */
    boolean chromaTexels(List<Appearance> looks, PixelBuffer.Heap original, int w, int h, int[] out) {
        Appearance a = looks.get(0);
        if (!tiles.isEmpty() || !a.chromaMoves()) return false;
        Faces faces = edges() ? Faces.of(key) : null;
        boolean lined = faces != null && (a.outline() > 0 || a.chroma().edge());
        return Effects.texels(a, key.id(), faces, lined ? line(a, faces, original, w, h) : null, w, h, out);
    }

    /**
     * The {@link Effects#edgeMask} of the image with the style of the look, sampled to {@code w} by {@code h} pixels so
     * that it fits the frame in the atlas, or null when a frame is too small for a line.
     */
    private static boolean[] line(Appearance a, Faces faces, PixelBuffer.Heap original, int w, int h) {
        PixelBuffer.Heap styled = original.copy();
        PixelTransformer.apply(a, styled);
        int sw = styled.width(), sh = faces.frameHeight(styled);
        int min = Effects.MIN_LINE_FRAME;
        if (sw < min || sh < min || w < min || h < min) return null;
        boolean[] mask = Effects.edgeMask(styled, faces, sh), out = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) out[y * w + x] = mask[y * sh / h * sw + x * sw / w];
        }
        return out;
    }

    /** Whether the texture itself can get edge effects, which a sheet with tiles and a connected texture cannot. */
    private boolean edges() {
        return tiles.isEmpty() && !connected;
    }

    /** The style of a look and then its effects, where only block and fluid tiles get Bevel, and what has {@link Faces} gets Outline. */
    private static boolean look(Appearance a, PixelBuffer img, TextureKey key, boolean edges, boolean gpuHue) {
        boolean changed = PixelTransformer.apply(a, img);
        return effects(a, img, key, edges, gpuHue) || changed;
    }

    private static boolean effects(Appearance a, PixelBuffer img, TextureKey key, boolean edges, boolean gpuHue) {
        return Effects.apply(a, img, key.id(), edges && key.category().hasBevel(), edges ? Faces.of(key) : null, gpuHue);
    }

    /**
     * The keys that the texture list shows, each with its original average color: the texture itself, or its tiles without
     * those that are empty, because a sheet of an older version has fewer.
     */
    Map<TextureKey, Integer> averages(PixelBuffer original) {
        if (tiles.isEmpty()) return Collections.singletonMap(key, PixelTransformer.average(original));
        Map<TextureKey, Integer> out = new LinkedHashMap<TextureKey, Integer>();
        for (Tile t : tiles) {
            PixelBuffer.Heap part = copy(original, t);
            if (!empty(part)) out.put(t.key(), PixelTransformer.average(part));
        }
        return out;
    }

    private static boolean empty(PixelBuffer.Heap img) {
        for (int argb : img.argb()) if (Colors.alpha(argb) != 0) return false;
        return true;
    }

    /** The pixel bounds of a tile as {x0, y0, x1, y1}, in grid fractions so that resource packs of any size fit. */
    int[] bounds(Tile t, int width, int height) {
        return new int[]{t.x() * width / cols, t.y() * height / rows, (t.x() + t.w()) * width / cols, (t.y() + t.h()) * height / rows};
    }

    private PixelBuffer.Heap copy(PixelBuffer img, Tile t) {
        int[] b = bounds(t, img.width(), img.height());
        PixelBuffer.Heap out = new PixelBuffer.Heap(b[2] - b[0], b[3] - b[1]);
        for (int y = 0; y < out.height(); y++) {
            for (int x = 0; x < out.width(); x++) out.setArgb(x, y, img.getArgb(b[0] + x, b[1] + y));
        }
        return out;
    }

    private void paste(PixelBuffer.Heap part, PixelBuffer img, Tile t) {
        int[] b = bounds(t, img.width(), img.height());
        for (int y = 0; y < part.height(); y++) {
            for (int x = 0; x < part.width(); x++) img.setArgb(b[0] + x, b[1] + y, part.getArgb(x, y));
        }
    }
}

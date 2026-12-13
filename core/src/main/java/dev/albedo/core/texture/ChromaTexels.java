package dev.albedo.core.texture;

import dev.albedo.core.Colors;

import java.nio.ByteBuffer;

/**
 * The texels that tell the GPU pass of Chroma how to turn the colors of an atlas in each frame: the speed, the hue of
 * the kind of texture and the chroma to add, as ARGB values that an adapter uploads as RGBA8.
 */
public final class ChromaTexels {
    /** The OKLab chroma of an amount of 255, which the shader uses too. */
    public static final double MAX_AMOUNT = Effects.MAX_CHROMA;

    private ChromaTexels() {}

    /**
     * The mip levels of the pass for an atlas texture: the levels of the texture, and none below a level of 1 by 1.
     *
     * @param maxLevelPlusOne {@code GL_TEXTURE_MAX_LEVEL} of the texture plus 1
     */
    public static int mipLevels(int width, int height, int maxLevelPlusOne) {
        // A texture with no mip levels can keep the default largest level of 1000.
        return Math.max(1, Math.min(maxLevelPlusOne, 32 - Integer.numberOfLeadingZeros(Math.max(1, Math.max(width, height)))));
    }

    public static int levelSize(int size, int level) {
        return Math.max(1, size >> level);
    }

    public static long levelBytes(int width, int height) {
        return 2L * 4 * width * height;
    }

    public static void rgba(int[] texels, ByteBuffer out) {
        for (int c : texels) out.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >>> 24));
        out.flip();
    }

    public interface Source {
        boolean texels(String location, int w, int h, int[] out);
    }

    public static final class Atlas {
        private final int width, height;
        private final Source source;
        // Lazily allocated on the first moving sprite so static atlases use no memory.
        private int[] level;
        private int[] frame = new int[0];

        public Atlas(int width, int height, Source source) {
            this.width = width;
            this.height = height;
            this.source = source;
        }

        public void sprite(String location, int x, int y, int w, int h, int border) {
            if (w <= 0 || h <= 0) return;
            if (frame.length < w * h) frame = new int[w * h];
            if (!source.texels(location, w, h, frame)) return;
            if (level == null) level = new int[width * height];
            place(frame, w, h, border, level, width, height, x, y);
        }

        public int width() {
            return width;
        }

        public boolean moving() {
            return level != null;
        }

        public int[][] levels(int count) {
            if (level == null) throw new IllegalStateException("the atlas has no moving sprite");
            int[][] out = new int[count][];
            out[0] = level;
            for (int i = 1; i < count; i++) out[i] = halve(out[i - 1], levelSize(width, i - 1), levelSize(height, i - 1));
            return out;
        }
    }

    /** Copies a frame of {@code w} by {@code h} pixels into an atlas at {@code x}, {@code y}, with its edge pixels repeated into the border. */
    static void place(int[] frame, int w, int h, int border, int[] atlas, int width, int height, int x, int y) {
        for (int dy = 0; dy < h + 2 * border && y + dy < height; dy++) {
            int row = Math.max(0, Math.min(h - 1, dy - border)) * w, at = (y + dy) * width + x;
            for (int dx = 0; dx < w + 2 * border && x + dx < width; dx++) {
                atlas[at + dx] = frame[row + Math.max(0, Math.min(w - 1, dx - border))];
            }
        }
    }

    /** Packs speed (A), 16-bit hue turn (RG), and OKLab chroma amount (B) into one RGBA8 texel. */
    static int pack(int speed, double hueTurns, double amount) {
        int hue = (int) Math.round((hueTurns - Math.floor(hueTurns)) * 0x10000) & 0xFFFF;
        int bits = (int) Math.round(Math.max(0, Math.min(1, amount / MAX_AMOUNT)) * 255);
        return Math.max(0, Math.min(255, speed)) << 24 | hue << 8 | bits;
    }

    public static int speed(int texel) {
        return texel >>> 24;
    }

    public static double hue(int texel) {
        return ((texel >>> 8) & 0xFFFF) / (double) 0x10000;
    }

    public static double amount(int texel) {
        return (texel & 0xFF) / 255.0 * MAX_AMOUNT;
    }

    /**
     * A painted pixel with the hue of its texel, as the GPU pass in chroma.glsl makes it.
     *
     * @param turns the part of a turn for each speed, as {@link dev.albedo.core.config.Chroma#turns} fills it
     */
    static int turned(int painted, int texel, float[] turns) {
        if (Colors.alpha(painted) == 0 || speed(texel) == 0) return painted;
        double[] lab = Recolor.lab(painted);
        double angle = 2 * Math.PI * (hue(texel) + turns[speed(texel)]), amount = amount(texel);
        int rgb = Recolor.srgb(lab[0], lab[1] + amount * Math.cos(angle), lab[2] + amount * Math.sin(angle));
        return Colors.withAlpha(rgb, Colors.alpha(painted));
    }

    /**
     * Downsamples texels 2x2 for the next mip level using vector averaging in OKLab hue space (speed-0 texels contribute
     * zero chroma) so mip-level Chroma hues stay consistent with downsampled atlas colors.
     */
    public static int[] halve(int[] texels, int w, int h) {
        int nw = Math.max(1, w >> 1), nh = Math.max(1, h >> 1);
        int[] out = new int[nw * nh];
        for (int y = 0; y < nh; y++) {
            for (int x = 0; x < nw; x++) {
                int first = 0;
                double a = 0, b = 0;
                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int t = texels[Math.min(h - 1, 2 * y + dy) * w + Math.min(w - 1, 2 * x + dx)];
                        if (speed(t) == 0) continue;
                        if (first == 0) first = t;
                        double turn = 2 * Math.PI * hue(t);
                        a += amount(t) * Math.cos(turn);
                        b += amount(t) * Math.sin(turn);
                    }
                }
                out[y * nw + x] = first == 0 ? 0 : pack(speed(first), Math.atan2(b, a) / (2 * Math.PI), Math.hypot(a, b) / 4);
            }
        }
        return out;
    }
}

package dev.albedo.core.texture;

import java.util.Arrays;

/**
 * Pure pixel-slice helpers for legacy sprite mipmaps, including OptiFine's 3x-interleaved
 * shader format ([base, normal, specular]) and 1x base-only mipmaps.
 */
public final class SpriteSlices {
    private SpriteSlices() {}

    /**
     * Copies the base plane of a sprite's level-0 frame (accepting 1x or 3x OptiFine shader arrays),
     * or returns null when the frame is absent or has an unexpected length.
     */
    public static int[] basePixels(int[][] frame, int width, int height) {
        if (width <= 0 || height <= 0 || frame == null || frame.length == 0 || frame[0] == null) return null;
        int n = width * height;
        int len = frame[0].length;
        if (len != n && len != n * 3) return null;
        return Arrays.copyOf(frame[0], n);
    }

    /**
     * Returns true when every mip level in {@code existing} matches the 3x interleaved shader stride
     * for {@code width x height}. Returns false for 1x layouts; throws on any other unexpected layout.
     */
    public static boolean isTripleLayout(int[][] existing, int width, int height, int mipLevels) {
        if (width <= 0 || height <= 0 || mipLevels < 0) {
            throw new IllegalStateException("Unexpected sprite dimensions");
        }
        if (existing == null || existing.length <= mipLevels || existing[0] == null) {
            throw new IllegalStateException("Unexpected sprite mipmap layout");
        }
        int baseLen = width * height;
        int first = existing[0].length;
        boolean triple;
        if (first == baseLen) triple = false;
        else if (first == baseLen * 3) triple = true;
        else throw new IllegalStateException("Unexpected sprite frame length: " + first);
        int multiplier = triple ? 3 : 1;
        for (int m = 0; m <= mipLevels; m++) {
            int lw = Math.max(1, width >> m);
            int lh = Math.max(1, height >> m);
            if (existing[m] == null || existing[m].length != lw * lh * multiplier) {
                throw new IllegalStateException("Unexpected sprite mip " + m + " length");
            }
        }
        return triple;
    }

    /**
     * Copies updated 1x base mipmap levels into {@code target}, preserving trailing normal and specular
     * slices when {@code target} uses the 3x shader layout.
     */
    public static void spliceBaseMips(int[][] baseMips, int[][] target, int width, int height, int mipLevels) {
        isTripleLayout(target, width, height, mipLevels);
        if (baseMips == null || baseMips.length <= mipLevels) {
            throw new IllegalStateException("Missing generated base mipmaps");
        }
        for (int m = 0; m <= mipLevels; m++) {
            int expected = Math.max(1, width >> m) * Math.max(1, height >> m);
            if (baseMips[m] == null || baseMips[m].length != expected) {
                throw new IllegalStateException("Unexpected generated mip " + m + " length");
            }
            System.arraycopy(baseMips[m], 0, target[m], 0, expected);
        }
    }

    /**
     * Extracts frame {@code index} from a vertical {@code width x stripHeight} sprite strip.
     */
    public static int[] frameFromStrip(int[] strip, int width, int height, int index) {
        int pixels = width * height;
        int offset = index * pixels;
        if (strip == null || width <= 0 || height <= 0 || offset < 0 || offset + pixels > strip.length) {
            throw new IllegalStateException("Sprite frame " + index + " outside strip bounds");
        }
        return Arrays.copyOfRange(strip, offset, offset + pixels);
    }
}

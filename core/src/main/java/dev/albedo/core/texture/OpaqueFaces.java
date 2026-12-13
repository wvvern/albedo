package dev.albedo.core.texture;

import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;

/**
 * Keeps the faces of opaque blocks opaque. The game draws most of them in a layer that ignores alpha, but up to 1.21.11 it
 * draws the grass block in the layer of the plants, for the overlay on its sides, where a pixel with no alpha is a hole.
 */
final class OpaqueFaces {
    /**
     * A face counts as opaque when at least 15 of 16 pixels are, so that a few holes in the picture of a resource pack make no
     * difference; the leaves of the game have 13.5 at most.
     */
    private static final int PIXELS = 16, OPAQUE = 15;
    /** The alpha from which a pixel looks opaque, above that of ice, honey, and slime. */
    private static final int ALPHA = 230;

    private OpaqueFaces() {}

    /** The alpha of each pixel of an opaque face, where one opaque frame of an animation is enough, or null for other textures. */
    static int[] alphas(PixelBuffer img) {
        int w = img.width(), h = img.height(), frame = Effects.frameHeight(img);
        int[] out = new int[w * h];
        boolean opaque = false;
        for (int top = 0; top < h; top += frame) {
            int n = 0, end = Math.min(h, top + frame);
            for (int y = top; y < end; y++) {
                for (int x = 0; x < w; x++) if ((out[y * w + x] = Colors.alpha(img.getArgb(x, y))) >= ALPHA) n++;
            }
            opaque |= n * PIXELS >= w * (end - top) * OPAQUE;
        }
        return opaque ? out : null;
    }

    /** Makes no pixel more see-through than it was in {@link #alphas}. */
    static void restore(PixelBuffer img, int[] alphas) {
        int w = img.width();
        for (int i = 0; i < alphas.length; i++) {
            int p = img.getArgb(i % w, i / w);
            if (Colors.alpha(p) < alphas[i]) img.setArgb(i % w, i / w, Colors.withAlpha(p, alphas[i]));
        }
    }
}

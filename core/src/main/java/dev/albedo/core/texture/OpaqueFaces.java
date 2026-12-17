package dev.albedo.core.texture;

import dev.albedo.core.Colors;
import dev.albedo.core.PixelBuffer;

final class OpaqueFaces {
    private static final int PIXELS = 16, OPAQUE = 15;
    private static final int ALPHA = 230;

    private OpaqueFaces() {}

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

    static void restore(PixelBuffer img, int[] alphas) {
        int w = img.width();
        for (int i = 0; i < alphas.length; i++) {
            int p = img.getArgb(i % w, i / w);
            if (Colors.alpha(p) < alphas[i]) img.setArgb(i % w, i / w, Colors.withAlpha(p, alphas[i]));
        }
    }
}

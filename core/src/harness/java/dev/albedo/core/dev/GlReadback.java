package dev.albedo.core.dev;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

public final class GlReadback {
    private GlReadback() {}

    public static int[] argb(IntBuffer bgra, int width, int height) {
        int[] argb = new int[width * height];
        for (int i = 0; i < argb.length; i++) argb[i] = bgra.get(i) | 0xFF000000;
        return argb;
    }

    public static int[] argb(ByteBuffer rgba, int width, int height) {
        int[] argb = new int[width * height];
        for (int i = 0; i < argb.length; i++) {
            int at = i * 4;
            argb[i] = 0xFF000000 | (rgba.get(at) & 0xFF) << 16 | (rgba.get(at + 1) & 0xFF) << 8 | (rgba.get(at + 2) & 0xFF);
        }
        return argb;
    }

    public static int[] argbTopDown(IntBuffer bgraBottomUp, int width, int height) {
        int[] argb = new int[width * height];
        for (int y = 0; y < height; y++) {
            int row = (height - 1 - y) * width;
            for (int x = 0; x < width; x++) argb[y * width + x] = bgraBottomUp.get(row + x) | 0xFF000000;
        }
        return argb;
    }
}

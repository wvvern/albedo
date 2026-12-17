package dev.albedo.legacy;

final class FaceShade {
    private static final int COLOR = 3;
    private static final ThreadLocal<int[]> SCRATCH = new ThreadLocal<int[]>();

    private FaceShade() {}

    static int[] remove(int[] data) {
        int n = data.length;
        if (n == 0 || n % 4 != 0 || n / 4 <= COLOR) return data;
        int stride = n / 4;
        int color = data[COLOR];
        if (!isShade(color)) return data;
        for (int v = 1; v < 4; v++) if (data[v * stride + COLOR] != color) return data;
        int[] out = SCRATCH.get(); // addVertexData copies it into the buffer at once, so each thread can use one array
        if (out == null || out.length != n) {
            out = new int[n];
            SCRATCH.set(out);
        }
        System.arraycopy(data, 0, out, 0, n);
        for (int v = 0; v < 4; v++) out[v * stride + COLOR] = -1;
        return out;
    }

    static void remove(float[] rgba) {
        if (rgba.length < 3 || rgba[0] != rgba[1] || rgba[1] != rgba[2] || (rgba.length > 3 && rgba[3] != 1f)) return;
        if (isGray(Math.round(rgba[0] * 255f))) {
            rgba[0] = 1f;
            rgba[1] = 1f;
            rgba[2] = 1f;
        }
    }

    private static boolean isShade(int color) {
        int g = color & 0xFF;
        return (color >>> 24) == 0xFF && (color >> 8 & 0xFF) == g && (color >> 16 & 0xFF) == g && isGray(g);
    }

    private static boolean isGray(int g) {
        return g == 127 || g == 153 || g == 204;
    }
}

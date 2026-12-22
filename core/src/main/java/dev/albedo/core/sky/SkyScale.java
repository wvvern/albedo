package dev.albedo.core.sky;

public final class SkyScale {
    public static final int MIN = 10, FULL = 100, STEP = 5;
    private static final int MASK_ABOVE = 20;

    private SkyScale() {}

    public static int clamp(int percent) { return Math.max(MIN, Math.min(FULL, percent)); }

    public static boolean applies(int percent) { return percent < FULL; }

    // Whether to skip the texels that the world hides. At a low percent they cost less in the sky shader than the depth of all
    // their pixels costs in the mask.
    public static boolean masks(int percent) { return percent > MASK_ABOVE; }

    public static int size(int pixels, int percent) { return Math.max(1, Math.round(pixels * percent / (float) FULL)); }

    public static float[] block(int smallWidth, int smallHeight, int screenWidth, int screenHeight) {
        return new float[] {smallWidth, smallHeight, screenWidth, screenHeight};
    }
}

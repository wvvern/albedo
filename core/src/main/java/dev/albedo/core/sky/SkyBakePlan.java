package dev.albedo.core.sky;

public final class SkyBakePlan {
    public static final int MAX_WIDTH = 8192;
    public static final int TILE_SIZE = 1024;
    public static final int TILE_VERTICES = 6;
    public static final int MIN_MIP_WIDTH = 1024;
    public static final int MAX_MIP_LEVELS = 4;
    public static final int TILES_PER_FRAME = 2;

    private static final int MIN_WIDTH = TILE_SIZE * 2;
    private static final int FLOATS_PER_TILE = TILE_VERTICES * 5;
    private static final SkyBakePlan[] PLANS = buildPlans();

    private final int width;
    private final int height;
    private final int mipLevels;
    private final int cols;
    private final int rows;

    private SkyBakePlan(int width, int height, int mipLevels) {
        this.width = width;
        this.height = height;
        this.mipLevels = mipLevels;
        this.cols = width / TILE_SIZE;
        this.rows = height / TILE_SIZE;
    }

    private static SkyBakePlan[] buildPlans() {
        int count = Integer.numberOfTrailingZeros(MAX_WIDTH / MIN_WIDTH) + 1;
        SkyBakePlan[] out = new SkyBakePlan[count];
        for (int i = 0, w = MIN_WIDTH; i < count; i++, w *= 2) {
            int mips = 1;
            for (int mw = w; mw > MIN_MIP_WIDTH && mips < MAX_MIP_LEVELS; mw /= 2) mips++;
            out[i] = new SkyBakePlan(w, w / 2, mips);
        }
        return out;
    }

    public static SkyBakePlan forLimit(int cpuWidth, int maxTextureSize) {
        int limit = Math.min(MAX_WIDTH, maxTextureSize);
        if (limit < MIN_WIDTH) return null;
        int width = Integer.highestOneBit(limit);
        if (width <= cpuWidth) return null;
        return PLANS[Integer.numberOfTrailingZeros(width / MIN_WIDTH)];
    }

    public int width() { return width; }

    public int height() { return height; }

    public int mipLevels() { return mipLevels; }

    public int cols() { return cols; }

    public int rows() { return rows; }

    public int tileCount() { return cols * rows; }

    public int tilesPerFrame() { return TILES_PER_FRAME; }

    public float[] tileQuad(int tile) {
        if (tile < 0 || tile >= tileCount()) throw new IndexOutOfBoundsException("tile " + tile + " of " + tileCount());
        int col = tile % cols, row = tile / cols;
        float u0 = col / (float) cols, u1 = (col + 1) / (float) cols;
        float v0 = row / (float) rows, v1 = (row + 1) / (float) rows;
        return SkyMesh.quad(u0, v0, u1, v1);
    }

    public float[] tileVertices() {
        int total = tileCount();
        float[] out = new float[total * FLOATS_PER_TILE];
        for (int i = 0; i < total; i++) System.arraycopy(tileQuad(i), 0, out, i * FLOATS_PER_TILE, FLOATS_PER_TILE);
        return out;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof SkyBakePlan)) return false;
        SkyBakePlan other = (SkyBakePlan) o;
        return width == other.width && height == other.height && mipLevels == other.mipLevels;
    }

    @Override
    public int hashCode() { return (width * 31 + height) * 31 + mipLevels; }
}

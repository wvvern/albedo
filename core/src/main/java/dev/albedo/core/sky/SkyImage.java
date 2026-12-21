package dev.albedo.core.sky;

import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyRender;

import java.util.concurrent.atomic.AtomicLong;

public final class SkyImage {
    public static final float TOP = 90f;
    public static final float BOTTOM = -90f;
    // Filters near the horizon sample below 0 deg, so horizon-clamped bakes still render down to -15 deg.
    private static final float HORIZON_BOTTOM = -15f;
    public static final int RING = 64;
    private static final int CELLS = 64;
    private static final AtomicLong SERIALS = new AtomicLong();

    private final int[] argb;
    private final int width, height;
    private final SkyDesign design;
    private final SkyRender render;
    private final float[] ring;
    private final SkyProgram program;
    private final int termWidth, termHeight;
    private final short[] terms;
    private final long serial = SERIALS.incrementAndGet();
    private final long bakedSerial;
    private volatile float[] cells;
    private String sharpSteps;

    SkyImage(int[] argb, int width, int height, SkyDesign design, float[] ring, SkyProgram program, int termWidth, int termHeight,
            short[] terms) {
        this.argb = argb;
        this.width = width;
        this.height = height;
        this.design = design;
        this.render = SkyRender.SHARP;
        this.ring = ring;
        this.program = program;
        this.termWidth = termWidth;
        this.termHeight = termHeight;
        this.terms = terms;
        this.bakedSerial = serial;
    }

    private SkyImage(SkyImage base, SkyDesign design, SkyRender render) {
        this.argb = base.argb;
        this.width = base.width;
        this.height = base.height;
        this.design = design;
        this.render = render;
        this.ring = base.ring;
        this.program = base.program;
        this.termWidth = base.termWidth;
        this.termHeight = base.termHeight;
        this.terms = base.terms;
        this.bakedSerial = base.bakedSerial;
        this.cells = base.cells;
    }

    public SkyProgram program() { return program; }

    public String sharpSteps() {
        if (sharpSteps == null) sharpSteps = SkyLayerSteps.sharpSteps(program.shaderSteps(), design.spikes());
        return sharpSteps;
    }

    public short[] terms() { return terms; }

    int termWidth() { return termWidth; }

    int termHeight() { return termHeight; }

    // Sampler bindings always need at least a 1x1 texture even when a design has no terms.
    public int termTextureWidth() { return program.terms() == 0 ? 1 : termWidth; }

    public int termTextureHeight() { return program.terms() == 0 ? 1 : termHeight * program.terms(); }

    public int bytes() { return 4 * argb.length + 2 * terms.length; }

    public SkyRender render() { return render; }

    public boolean drawsSharp() { return render == SkyRender.SHARP && program.drawsSharp(); }

    public boolean drawsFast8k() { return render == SkyRender.FAST_8K && program.drawsSharp(); }

    public SkyImage with(SkyDesign next, SkyRender nextRender) {
        return new SkyImage(this, next, nextRender);
    }

    public SkyImage withDesign(SkyDesign next) {
        return with(next, render);
    }

    public int[] argb() { return argb; }

    public int width() { return width; }

    public int height() { return height; }

    public SkyDesign design() { return design; }

    public long serial() { return serial; }

    public long bakedSerial() { return bakedSerial; }

    public static float layersBottom(SkyDesign.Extent extent) {
        return extent == SkyDesign.Extent.SPHERE ? BOTTOM : HORIZON_BOTTOM;
    }

    public float[] fogRgb(SkyTurn turn, float cameraYaw, float brightness) {
        float[] out = new float[3];
        if (turn.still()) {
            ringAt(ring, cameraYaw + 180, out);
        } else {
            // The middle of the band of the ring, 3 degrees above the horizon.
            double az = Math.toRadians(cameraYaw + 180), el = Math.toRadians(3);
            double[] d = new double[3];
            turn.toDesign(Math.cos(el) * Math.sin(az), Math.sin(el), -Math.cos(el) * Math.cos(az), d);
            cellsAt(cells(), Math.toDegrees(Math.atan2(d[0], -d[2])), Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, d[1])))), out);
        }
        for (int c = 0; c < 3; c++) out[c] = Oklab.toSrgb(out[c]) / 255f * brightness;
        return out;
    }

    private float[] cells() {
        float[] c = cells;
        if (c == null) cells = c = meanCells();
        return c;
    }

    private float[] meanCells() {
        int rows = CELLS / 2;
        float[] out = new float[CELLS * rows * 3];
        int cw = Math.max(1, width / CELLS), ch = Math.max(1, height / rows);
        int sx = Math.max(1, cw / 8), sy = Math.max(1, ch / 8);
        for (int r = 0; r < rows; r++) {
            for (int col = 0; col < CELLS; col++) {
                float[] sum = new float[3];
                int n = 0;
                for (int y = r * height / rows; y < (r + 1) * height / rows; y += sy) {
                    for (int x = col * width / CELLS; x < (col + 1) * width / CELLS; x += sx) {
                        int p = argb[y * width + x];
                        sum[0] += Oklab.toLinear(p >> 16);
                        sum[1] += Oklab.toLinear(p >> 8);
                        sum[2] += Oklab.toLinear(p);
                        n++;
                    }
                }
                for (int k = 0; k < 3; k++) out[(r * CELLS + col) * 3 + k] = n == 0 ? 0 : sum[k] / n;
            }
        }
        return out;
    }

    private static void cellsAt(float[] cells, double azimuth, double elevation, float[] out) {
        int rows = CELLS / 2;
        double u = ((azimuth % 360 + 360) % 360) / 360 * CELLS - 0.5, v = (TOP - elevation) / (TOP - BOTTOM) * rows - 0.5;
        int x0 = (int) Math.floor(u), y0 = (int) Math.floor(v);
        float fx = (float) (u - x0), fy = (float) (v - y0);
        int xa = Math.floorMod(x0, CELLS), xb = Math.floorMod(x0 + 1, CELLS);
        int ya = Math.max(0, Math.min(rows - 1, y0)), yb = Math.max(0, Math.min(rows - 1, y0 + 1));
        for (int c = 0; c < 3; c++) {
            float top = cells[(ya * CELLS + xa) * 3 + c] * (1 - fx) + cells[(ya * CELLS + xb) * 3 + c] * fx;
            float bottom = cells[(yb * CELLS + xa) * 3 + c] * (1 - fx) + cells[(yb * CELLS + xb) * 3 + c] * fx;
            out[c] = top * (1 - fy) + bottom * fy;
        }
    }

    static void ringAt(float[] ring, double azimuth, float[] out) {
        double at = ((azimuth % 360 + 360) % 360) / 360 * RING - 0.5;
        int base = (int) Math.floor(at);
        int i0 = Math.floorMod(base, RING), i1 = Math.floorMod(base + 1, RING);
        float f = (float) (at - base);
        for (int c = 0; c < 3; c++) out[c] = ring[i0 * 3 + c] * (1 - f) + ring[i1 * 3 + c] * f;
    }
}

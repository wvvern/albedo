package dev.albedo.core.sky;

import dev.albedo.core.config.SkyTurning;

public final class SkyTurn {
    static final double DAY_SECONDS = 1200;
    public static final SkyTurn STILL = new SkyTurn(new double[]{1, 0, 0, 0, 1, 0, 0, 0, 1});

    private final double[] m;

    private SkyTurn(double[] m) {
        this.m = m;
    }

    public static SkyTurn at(SkyTurning t, double dayTime) {
        if (!t.turns()) return STILL;
        double days = t.clock() == SkyTurning.Clock.WORLD ? SkyLight.sunTurns(dayTime) : SkyClock.longSeconds() / DAY_SECONDS;
        return of(t, t.turnsPerDay() * days);
    }

    public static SkyTurn preview(SkyTurning t) {
        return t.turns() ? of(t, t.turnsPerDay() * SkyClock.longSeconds() / DAY_SECONDS) : STILL;
    }

    static SkyTurn of(SkyTurning t, double turns) {
        double frac = turns - Math.floor(turns);
        // A negative angle around the pole moves the east side up, as the sun goes.
        double angle = -2 * Math.PI * frac * (t.direction() == SkyTurning.Direction.REVERSE ? -1 : 1);
        double az = Math.toRadians(t.pole()), el = Math.toRadians(t.poleHeight());
        double kx = Math.sin(az) * Math.cos(el), ky = Math.sin(el), kz = -Math.cos(az) * Math.cos(el);
        double c = Math.cos(angle), s = Math.sin(angle), r = 1 - c;
        return new SkyTurn(new double[]{
            c + kx * kx * r, kx * ky * r - kz * s, kx * kz * r + ky * s,
            ky * kx * r + kz * s, c + ky * ky * r, ky * kz * r - kx * s,
            kz * kx * r - ky * s, kz * ky * r + kx * s, c + kz * kz * r});
    }

    public boolean still() { return this == STILL; }

    public float[] matrix() {
        float[] out = new float[16];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) out[col * 4 + row] = (float) m[row * 3 + col];
        }
        out[15] = 1;
        return out;
    }

    public float[] turned(float[] columnMajorModelView) {
        if (still()) return columnMajorModelView;
        float[] mv = columnMajorModelView, t = matrix();
        float[] out = new float[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                out[col * 4 + row] = mv[row] * t[col * 4] + mv[4 + row] * t[col * 4 + 1]
                        + mv[8 + row] * t[col * 4 + 2] + mv[12 + row] * t[col * 4 + 3];
            }
        }
        return out;
    }

    void rows(float[] out, int at) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) out[at + row * 4 + col] = (float) m[row * 3 + col];
        }
    }

    void toDesign(double x, double y, double z, double[] out) {
        out[0] = m[0] * x + m[3] * y + m[6] * z;
        out[1] = m[1] * x + m[4] * y + m[7] * z;
        out[2] = m[2] * x + m[5] * y + m[8] * z;
    }

    static double[] trailAxis(SkyTurning t) {
        double az = Math.toRadians(t.pole()), el = Math.toRadians(t.poleHeight());
        // The sky turns by a negative angle around the pole for the normal direction, so a star was at a positive angle before.
        double sign = t.direction() == SkyTurning.Direction.REVERSE ? -1 : 1;
        return new double[]{sign * Math.sin(az) * Math.cos(el), sign * Math.sin(el), -sign * Math.cos(az) * Math.cos(el)};
    }

    public int[] resample(SkyImage img, int rows, int outW, int outH) {
        int w = img.width(), h = img.height();
        int[] src = img.argb(), out = new int[outW * outH];
        double[] sinAz = new double[outW], cosAz = new double[outW];
        for (int x = 0; x < outW; x++) {
            double az = (x + 0.5) / outW * 2 * Math.PI;
            sinAz[x] = Math.sin(az);
            cosAz[x] = Math.cos(az);
        }
        double[] d = new double[3];
        for (int y = 0; y < outH; y++) {
            double el = Math.PI / 2 - (y + 0.5) / outH * rows / h * Math.PI;
            double ce = Math.cos(el), se = Math.sin(el);
            for (int x = 0; x < outW; x++) {
                toDesign(ce * sinAz[x], se, -ce * cosAz[x], d);
                double u = Math.atan2(d[0], -d[2]) / (2 * Math.PI) * w - 0.5;
                double v = (0.5 - Math.asin(Math.max(-1, Math.min(1, d[1]))) / Math.PI) * h - 0.5;
                out[y * outW + x] = bilinear(src, w, h, u, v);
            }
        }
        return out;
    }

    private static int bilinear(int[] src, int w, int h, double u, double v) {
        int x0 = (int) Math.floor(u), y0 = (int) Math.floor(v);
        double fx = u - x0, fy = v - y0;
        int xa = Math.floorMod(x0, w), xb = Math.floorMod(x0 + 1, w);
        int ya = Math.max(0, Math.min(h - 1, y0)), yb = Math.max(0, Math.min(h - 1, y0 + 1));
        int p00 = src[ya * w + xa], p10 = src[ya * w + xb], p01 = src[yb * w + xa], p11 = src[yb * w + xb];
        int out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            double top = (p00 >> shift & 0xFF) * (1 - fx) + (p10 >> shift & 0xFF) * fx;
            double bottom = (p01 >> shift & 0xFF) * (1 - fx) + (p11 >> shift & 0xFF) * fx;
            out |= (int) Math.round(top * (1 - fy) + bottom * fy) << shift;
        }
        return out;
    }
}

package dev.albedo.core.sky;

final class SkyStars {
    enum Tier {
        FIELD(88f, 0.04f, 0.9f, 1.3f, 7, false),
        BRIGHT(16f, 0.9f, 60f, 1.2f, 13, true);

        final float cells;
        final float minFlux, maxFlux;
        final float slope;
        final int salt;
        final boolean detail;

        Tier(float cells, float minFlux, float maxFlux, float slope, int salt, boolean detail) {
            this.cells = cells;
            this.minFlux = minFlux;
            this.maxFlux = maxFlux;
            this.slope = slope;
            this.salt = salt;
            this.detail = detail;
        }
    }

    static final int STAR_FLOATS = 9;
    static final int WORK_FLOATS = 6;

    static final float RADIAN = (float) (Math.PI / 180);
    static final float CORE = 0.009f * RADIAN;
    static final float PIXEL = 0.42f;
    static final float HALO = 0.03f * RADIAN;
    static final float HALO_LIGHT = 0.025f;
    static final float RIM = 0.016f * RADIAN, RIM_WIDTH = 0.006f * RADIAN;
    static final float RIM_LIGHT = 0.03f;
    static final float SPIKE_FLUX = 2f;
    static final float SPIKE_LENGTH = 1.4f * RADIAN;
    static final float SPIKE_WIDTH = 0.004f * RADIAN;
    static final float SPIKE_LIGHT = 0.45f;
    // Diffraction dispersion across RGB channels (longer wavelengths spread wider).
    static final float[] RIM_WAVE = {1.08f, 1f, 0.9f}, SPIKE_WAVE = {1.04f, 1f, 0.95f};
    static final float[] SPIKE_NORTH = {0f, 0f, -1f};
    static final float[] SPIKE_X = {0f, 0.8660254f, -0.8660254f, 1f}, SPIKE_Y = {1f, 0.5f, 0.5f, 0f};
    static final float[] SPIKE_GAIN = {1f, 1f, 1f, 0.5f}, SPIKE_REACH = {1f, 1f, 1f, 0.7f};
    // Spectral class shares (O, B, A, F, G, K, M) and blackbody linear RGB boundaries (40000 K to 2600 K).
    static final float[] CLASS_SHARE = {0.02f, 0.12f, 0.2f, 0.17f, 0.16f, 0.25f, 0.08f};
    static final float[] CLASS_RGB = {
        0.3278f, 0.4342f, 1f, 0.4020f, 0.5210f, 1f, 0.5906f, 0.6795f, 1f, 0.9387f, 0.9301f, 1f,
        1f, 0.9047f, 0.8228f, 1f, 0.6445f, 0.3564f, 1f, 0.4969f, 0.1981f, 1f, 0.3515f, 0.0802f};
    static final float TINT = 0.7f;

    static final float TWINKLE_ZENITH = 0.1f, TWINKLE_HORIZON = 0.3f;
    static final float TWINKLE_COLOR = 0.5f;

    static final float TRAIL_PIXEL = 0.6f;
    static final float TRAIL_REACH = 4f;
    static final float TRAIL_GAIN = 1f;
    static final float FIELD_SPREAD = 1.5f * RADIAN;

    private final float density, spikes, scale;
    private final int seed;
    private final float twinkle, time;
    private final float[] up;
    private final float trail, trailLight;
    private final float[] axis;

    private SkyStars(float amount, float spikes, float scale, int seed, float twinkle, float time, float[] up, float trail, float trailLight,
            float[] axis) {
        float m = 0.2f + 0.8f * amount;
        density = m * m;
        this.spikes = spikes;
        this.scale = scale;
        this.seed = seed;
        this.twinkle = twinkle;
        this.time = time;
        this.up = up.clone();
        this.trail = trail;
        this.trailLight = trailLight;
        this.axis = axis.clone();
    }

    static SkyStars of(float[] block, int index, float[] up, float time) {
        float[] axis = new float[3];
        for (int c = 0; c < 3; c++) axis[c] = block[SkyProgram.index(index, SkyProgram.TRAIL_AXIS + c * 4)];
        return new SkyStars(block[SkyProgram.index(index, SkyProgram.AMOUNT)], block[SkyProgram.index(index, SkyProgram.HEIGHT)] * 2,
                block[SkyProgram.index(index, SkyProgram.SCALE)], (int) block[SkyProgram.index(index, SkyProgram.SEED)],
                block[SkyProgram.index(index, SkyProgram.TWINKLE)], time, up, block[SkyProgram.index(index, SkyProgram.TRAIL)],
                block[SkyProgram.index(index, SkyProgram.TRAIL_LIGHT)], axis);
    }

    void shade(float[] p, float footprint, float[] tint, float alpha, float[] out) {
        float[] light = new float[3];
        light(p, footprint, light);
        for (int c = 0; c < 3; c++) light[c] *= tint[c];
        SkyGenerator.lightAlpha(light, tint, alpha, out);
    }

    void light(float[] p, float footprint, float[] light) {
        float[] star = new float[STAR_FLOATS], work = new float[WORK_FLOATS];
        for (Tier t : Tier.values()) {
            float n = t.cells / scale;
            int bx = (int) Math.floor(p[0] * n - 0.5f), by = (int) Math.floor(p[1] * n - 0.5f), bz = (int) Math.floor(p[2] * n - 0.5f);
            for (int i = 0; i <= 1; i++) {
                for (int j = 0; j <= 1; j++) {
                    for (int k = 0; k <= 1; k++) if (star(t, bx + i, by + j, bz + k, star)) add(t, star, p, footprint, work, light);
                }
            }
        }
        if (trail > 0) trails(p, footprint, star, work, light);
    }

    void trails(float[] p, float footprint, float[] star, float[] work, float[] light) {
        Tier t = Tier.BRIGHT;
        float n = t.cells / scale;
        float ax = axis[0], ay = axis[1], az = axis[2];
        float h = p[0] * ax + p[1] * ay + p[2] * az;
        float rx = p[0] - ax * h, ry = p[1] - ay * h, rz = p[2] - az * h;
        float radius = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (radius < 1e-5f) return;
        float sx = ay * rz - az * ry, sy = az * rx - ax * rz, sz = ax * ry - ay * rx;
        float cut = TRAIL_REACH * trailWidth(footprint);
        int parts = Math.max(1, (int) Math.ceil(trail * radius * n));
        float step = trail / parts;
        float margin = (cut + radius * (1 - (float) Math.cos(step * 0.5f))) * n + 0.01f;
        float lx = p[0] * n, ly = p[1] * n, lz = p[2] * n;
        for (int part = 0; part < parts; part++) {
            float a = (part + 1) * step, c = (float) Math.cos(a), s = (float) Math.sin(a);
            float qx = (ax * h + rx * c - sx * s) * n, qy = (ay * h + ry * c - sy * s) * n, qz = (az * h + rz * c - sz * s) * n;
            int x0 = (int) Math.floor(Math.min(lx, qx) - margin), x1 = (int) Math.floor(Math.max(lx, qx) + margin);
            int y0 = (int) Math.floor(Math.min(ly, qy) - margin), y1 = (int) Math.floor(Math.max(ly, qy) + margin);
            int z0 = (int) Math.floor(Math.min(lz, qz) - margin), z1 = (int) Math.floor(Math.max(lz, qz) + margin);
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = z0; z <= z1; z++) {
                        if (!star(t, x, y, z, star)) continue;
                        float sh = star[0] * ax + star[1] * ay + star[2] * az;
                        if (Math.abs(sh - h) >= cut) continue;
                        float back = (float) Math.atan2(-(star[0] * sx + star[1] * sy + star[2] * sz), star[0] * rx + star[1] * ry + star[2] * rz);
                        if (back <= 0 || back >= trail || Math.min(parts - 1, (int) (back / step)) != part) continue;
                        addTrail(star, footprint, work, light, h, radius, back);
                    }
                }
            }
            lx = qx;
            ly = qy;
            lz = qz;
        }
    }

    float spread(float[] s) {
        float h = s[0] * axis[0] + s[1] * axis[1] + s[2] * axis[2];
        float arc = trail * (float) Math.sqrt(Math.max(0f, 1 - h * h)) / (FIELD_SPREAD * scale);
        return 1 / (1 + arc * arc);
    }

    private float trailWidth(float footprint) {
        float core = CORE * scale, blur = TRAIL_PIXEL * footprint;
        return (float) Math.sqrt(core * core + blur * blur);
    }

    void addTrail(float[] s, float[] p, float footprint, float[] work, float[] light) {
        float ax = axis[0], ay = axis[1], az = axis[2];
        float h = p[0] * ax + p[1] * ay + p[2] * az;
        float rx = p[0] - ax * h, ry = p[1] - ay * h, rz = p[2] - az * h;
        float radius = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (radius < 1e-5f) return;
        float sx = ay * rz - az * ry, sy = az * rx - ax * rz, sz = ax * ry - ay * rx;
        float back = (float) Math.atan2(-(s[0] * sx + s[1] * sy + s[2] * sz), s[0] * rx + s[1] * ry + s[2] * rz);
        addTrail(s, footprint, work, light, h, radius, back);
    }

    private void addTrail(float[] s, float footprint, float[] work, float[] light, float h, float radius, float back) {
        if (back <= 0 || back >= trail) return;
        float ax = axis[0], ay = axis[1], az = axis[2];
        float sh = s[0] * ax + s[1] * ay + s[2] * az;
        float width = trailWidth(footprint), cut = TRAIL_REACH * width;
        float d = (float) (Math.atan2(Math.sqrt(Math.max(0f, 1 - sh * sh)), sh) - Math.atan2(radius, h)), ad = Math.abs(d);
        if (ad >= cut) return;
        float across = (float) Math.exp(-d * d / (2 * width * width)) * (1 - SkyMath.smooth(0.75f * cut, cut, ad));
        float x = back / trail, fade = (1 - x) * (1 - x);
        float start = SkyMath.smooth(0, 3 * width, back * radius);
        float k = trailLight * TRAIL_GAIN * CORE * scale / width * (float) Math.sqrt(s[3]) * across * fade * start;
        color(s[4], work, 3);
        for (int c = 0; c < 3; c++) light[c] += work[3 + c] * k;
    }

    boolean star(Tier t, int hx, int hy, int hz, float[] out) {
        int h = Noise.hash(hx, hy, hz, seed * 31 + t.salt);
        float chance = (h >>> 24) / 256f;
        if (chance >= density) return false;
        if (!Noise.cellPoint(hx, hy, hz, Noise.hash(hx, hy, hz, seed * 31 + t.salt + 1), t.cells / scale, out)) return false;
        float u = (((h >>> 12) & 4095) + 0.5f) / 4096f;
        out[3] = Math.min(t.maxFlux, t.minFlux * (float) Math.pow(u, -1 / t.slope));
        out[4] = ((h & 4095) + 0.5f) / 4096f;
        if (twinkle > 0 && t.detail) {
            int k = Noise.hash(hx, hy, hz, seed * 31 + t.salt + 2);
            out[5] = 0.5f + (k >>> 24) / 225f;
            out[6] = 1.3f + ((k >>> 16) & 255) / 150f;
            out[7] = ((k >>> 8) & 255) / 256f;
            out[8] = (k & 255) / 256f;
        }
        return true;
    }

    void add(Tier t, float[] s, float[] p, float footprint, float[] work, float[] light) {
        float dx = p[0] - s[0], dy = p[1] - s[1], dz = p[2] - s[2];
        float d2 = dx * dx + dy * dy + dz * dz;
        float reach = 0.5f * scale / t.cells;
        if (d2 >= reach * reach) return;
        float d = (float) Math.sqrt(d2), flux = s[3], tint = 0;
        if (trail > 0 && !t.detail) flux *= spread(s);
        if (twinkle > 0 && t.detail) {
            float air = 1 - SkyMath.smooth(0.05f, 0.75f, s[0] * up[0] + s[1] * up[1] + s[2] * up[2]);
            float change = twinkle * (TWINKLE_ZENITH + TWINKLE_HORIZON * air) * (0.35f + 0.65f * SkyMath.smooth(0.2f, 6f, flux));
            tint = TWINKLE_COLOR * change * air * SkyMath.wave((s[6] - s[5]) * time + s[7] + s[8]);
            flux *= 1 + change * (0.6f * SkyMath.wave(s[5] * time + s[7]) + 0.4f * SkyMath.wave(s[6] * time + s[8]));
        }
        float blur = PIXEL * footprint, blur2 = blur * blur;
        float core = CORE * scale, core2 = core * core + blur2;
        float glow = flux * core / (float) Math.sqrt(core2) * (float) Math.exp(-d2 / (2 * core2));
        float halo = HALO * scale * (float) Math.sqrt(flux), halo2 = halo * halo + blur2;
        float q = 1 + d2 / halo2;
        glow += flux * HALO_LIGHT * halo * halo / halo2 / (q * q);
        for (int c = 0; c < 3; c++) work[c] = 0;
        if (t.detail) {
            rim(flux, d, blur2, work);
            if (spikes > 0 && s[3] > SPIKE_FLUX) spikes(t, s, dx, dy, dz, blur2, (float) Math.sqrt(flux / s[3]), work);
        }
        color(s[4], work, 3);
        work[3] *= 1 + tint;
        work[5] *= 1 - tint;
        float fade = 1 - SkyMath.smooth(0.8f * reach, reach, d);
        for (int c = 0; c < 3; c++) light[c] += work[3 + c] * fade * (glow + work[c]);
    }

    private void rim(float flux, float d, float blur2, float[] out) {
        float width = RIM_WIDTH * scale, wide = (float) Math.sqrt(width * width + blur2);
        float radius = RIM * scale * (float) Math.sqrt(flux);
        float light = flux * RIM_LIGHT * width / wide;
        for (int c = 0; c < 3; c++) {
            float r = (d - radius * RIM_WAVE[c]) / wide;
            out[c] += light * (float) Math.exp(-0.5f * r * r);
        }
    }

    static void color(float u, float[] out, int at) {
        int i = 0;
        while (i < CLASS_SHARE.length - 1 && u >= CLASS_SHARE[i]) {
            u -= CLASS_SHARE[i];
            i++;
        }
        float f = Math.min(1f, u / CLASS_SHARE[i]);
        for (int c = 0; c < 3; c++) {
            float a = CLASS_RGB[i * 3 + c], b = CLASS_RGB[i * 3 + 3 + c];
            out[at + c] = 1 - TINT + TINT * (a + (b - a) * f);
        }
    }

    private void spikes(Tier t, float[] s, float dx, float dy, float dz, float blur2, float boost, float[] out) {
        float flux = s[3];
        float length = SPIKE_LENGTH * scale * (float) Math.sqrt((flux - SPIKE_FLUX) / (t.maxFlux - SPIKE_FLUX));
        float k = SPIKE_NORTH[0] * s[0] + SPIKE_NORTH[1] * s[1] + SPIKE_NORTH[2] * s[2];
        float nx = SPIKE_NORTH[0] - k * s[0], ny = SPIKE_NORTH[1] - k * s[1], nz = SPIKE_NORTH[2] - k * s[2];
        float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nl < 1e-4f) {
            nx = 0;
            ny = 1;
            nz = 0;
        } else {
            nx /= nl;
            ny /= nl;
            nz /= nl;
        }
        float ex = ny * s[2] - nz * s[1], ey = nz * s[0] - nx * s[2], ez = nx * s[1] - ny * s[0];
        float u = dx * ex + dy * ey + dz * ez, v = dx * nx + dy * ny + dz * nz;
        float gain = spikes * boost * SPIKE_LIGHT * (float) Math.sqrt(flux);
        for (int line = 0; line < SPIKE_X.length; line++) {
            float along = Math.abs(u * SPIKE_X[line] + v * SPIKE_Y[line]);
            float across = v * SPIKE_X[line] - u * SPIKE_Y[line];
            for (int c = 0; c < 3; c++) {
                float reach = length * SPIKE_REACH[line] * SPIKE_WAVE[c];
                if (along >= reach) continue;
                float taper = 1 - along / reach;
                float width = SPIKE_WIDTH * scale * SPIKE_WAVE[c], wide = (float) Math.sqrt(width * width + blur2);
                float x = across / wide;
                out[c] += gain * SPIKE_GAIN[line] * taper * taper * taper * width / wide * (float) Math.exp(-0.5f * x * x);
            }
        }
    }
}

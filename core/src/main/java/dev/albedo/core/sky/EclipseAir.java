package dev.albedo.core.sky;

import java.util.Arrays;

import static dev.albedo.core.sky.SkyMath.TAU;
import static dev.albedo.core.sky.SkyMath.gauss;
import static dev.albedo.core.sky.SkyMath.length;
import static dev.albedo.core.sky.SkyMath.smooth;

final class EclipseAir {
    static final float[] ROW = {0.9613f, 0.2756f}, PLUMES = {0.62f, 0.785f};
    static final float[] START = {3f, 33f};
    static final float[] WIND = {0.906f, 0.423f}, LOW_WIND = {0.978f, -0.208f};
    static final float REACH = Eclipse.REACH;
    static final float DRIFT = 36f;
    static final float HIGH = 0.105f, LOW = 0.082f;
    static final float LINING = 0.24f;
    static final float AUREOLE = 0.012f;
    static final float[] AMBER = {0.14f, 0.19f, 0.08f}, NEAR = {0.54f, 0.77f, 1f}, FAR = {0.10f, 0.36f, 0.72f};
    // Octaves of cloud, 0 to 7 the ice cloud high up, 8 to 13 the rounder mist below it: cells along and across the wind, then the
    // rate and start of the depth.
    private static final float[][] SHAPE = {{0.21f, 0.21f, 1f, 0f}, {0.24f, 0.48f, 1f, 7.3f}, {0.42f, 1.35f, 1.3f, 3.1f},
            {0.8f, 3.6f, 1.6f, 5.7f}, {1.5f, 9.1f, 2f, 9.1f}, {2.7f, 21f, 2.4f, 1.9f}, {5.1f, 47f, 2.8f, 4.3f},
            {9.7f, 101f, 3.1f, 6.7f}, {0.3f, 0.42f, 1.17f, 0f}, {0.62f, 1.05f, 1.63f, 4.1f}, {1.4f, 2.6f, 2.1f, 8.3f},
            {3.1f, 5.9f, 2.68f, 2.7f}, {6.7f, 12.7f, 3.38f, 6.1f}, {14f, 28f, 3.9f, 3.9f}};
    // Every octave bends the coordinates of the next one, so that the fibres feather and hook instead of running straight: that bend
    // along and across the wind, then the weights in the cover and in the fibres.
    private static final float[][] BEND = {{0f, 1.2f, 0.65f, 0f}, {1.6f, 0.35f, 1f, 0f}, {0.9f, 0.15f, 0.3f, 0.55f},
            {0.4f, 0.055f, 0f, 0.50f}, {0.2f, 0.024f, 0f, 0.40f}, {0.11f, 0.011f, 0f, 0.50f}, {0.06f, 0.005f, 0f, 0.38f},
            {0.03f, 0.002f, 0f, 0.28f}, {1.1f, 0.8f, 0.9f, 0f}, {0.7f, -0.4f, 0.6f, 0f}, {0.35f, 0.16f, 0.30f, 1f},
            {0.14f, -0.08f, 0.25f, 0.75f}, {0.06f, 0.03f, 0.17f, 0.50f}, {0.03f, -0.015f, 0.10f, 0.27f}};
    private static final ThreadLocal<Parts> PARTS = ThreadLocal.withInitial(Parts::new);

    private static final class Parts {
        final float[] clouds = new float[4];
        final float[] p = new float[2];
    }

    private EclipseAir() {}

    // out: along the wind, across it.
    private static void turn(float x, float y, float[] wind, float[] out) {
        out[0] = x * wind[0] + y * wind[1];
        out[1] = wind[0] * y - wind[1] * x;
    }

    // out: amount of high and of low cloud at the drifted points, then how much of each is a thin edge that lets the light through.
    private static void clouds(float aboveX, float aboveY, float belowX, float belowY, float z, float gather, float fp, float detail,
            int seed, Parts parts) {
        float[] p = parts.p, out = parts.clouds;
        turn(aboveX, aboveY, WIND, p);
        float sumX = 0, sumY = 0, highX = 0, highY = 0, comb = 0;
        for (int o = 0; o < 14; o++) {
            if (o == 8) {
                highX = sumX;
                highY = sumY;
                sumX = 0;
                sumY = 0;
                seed += 31;
                turn(belowX, belowY, LOW_WIND, p);
            }
            float[] shape = SHAPE[o], bend = BEND[o];
            // earlier than half a cycle a pixel, because the bends squeeze the pattern up to twofold
            float clear = 1 - smooth(0.15f, 0.40f, fp * shape[1]);
            if (clear <= 0) continue;
            float rich = o > 2 && o < 8 || o > 10 ? detail : 1;
            float n = clear * Noise.noise((o == 0 ? aboveX : p[0]) * shape[0], (o == 0 ? aboveY : p[1]) * shape[1],
                    z * shape[2] + shape[3], seed + o);
            p[0] += bend[0] * n;
            p[1] += bend[1] * n;
            sumX += bend[2] * rich * n;
            sumY += bend[3] * rich * n;
            comb += o == 0 ? -n : o == 1 ? 0.4f * n : 0f;
        }
        float cover = smooth(-0.5f, 0.9f, highX + gather), fibre = 0.5f + highY * (1.15f - 0.45f * cover);
        comb = smooth(-0.4f, 0.3f, comb);
        // the fibres eat the thin edges and leave the thick heart soft
        float ice = smooth(0.02f, 0.86f, cover - (1 - cover) * (0.7f + 0.8f * comb) * (1 - smooth(-0.1f, 1.1f, fibre)));
        float mist = smooth(-0.05f, 0.75f, sumX + gather);
        out[0] = ice * Math.max(0f, 0.22f + 1.05f * fibre);
        out[1] = mist * Math.max(0f, 0.75f + 0.75f * sumY);
        out[2] = 4 * out[0] * (1 - Math.min(ice, 1f));
        out[3] = 4 * out[1] * (1 - Math.min(mist, 1f));
    }

    static void light(float x, float y, float fp, float detail, float motion, float time, int seed, float[] inner, float[] outer,
            float[] out) {
        Arrays.fill(out, 0f);
        float r = length(x, y);
        if (r >= REACH || r <= 0.8f) return;
        float along = x * ROW[0] + y * ROW[1], across = ROW[0] * y - ROW[1] * x;
        float rho2 = 0.55f * along * along + across * across;
        float edge = (1 - smooth(3f, REACH, r)) * smooth(0.8f, 0.95f, r);
        float lit = 1 / (1 + rho2 * (float) Math.sqrt(rho2) / 12);
        // the clouds end where they would be too dim to see
        edge *= smooth(0.012f, 0.05f, edge * lit);
        if (edge <= 0) return;
        float a = TAU * time / 3600, go = DRIFT * motion;
        float sin = (float) Math.sin(a), turned = 1 - (float) Math.cos(a);
        // one wide circle an hour: a steady drift that closes, first along the fibres
        float driftX = go * (sin * WIND[0] - turned * WIND[1]), driftY = go * (sin * WIND[1] + turned * WIND[0]);
        float gather = 0.45f * lit - 0.25f;
        Parts parts = PARTS.get();
        float[] clouds = parts.clouds;
        clouds(x - driftX + START[0], y - driftY + START[1], x - 0.7f * driftX + START[0], y + 0.7f * driftY + START[1],
                0.3f * go * sin, gather, fp, detail, seed + 300, parts);
        float warm = smooth(0.5f, 1f, Math.abs(x / r * PLUMES[0] + y / r * PLUMES[1])) * gauss((r - 2.7f) / 1.6f);
        // the corona stands in front of its own haze: keep the veil thin there
        float hush = 0.12f + 0.88f * smooth(1.4f, 3.6f, r);
        // the light shines through the thin edges, and the mist stands in front of the ice
        float shineX = clouds[0] + LINING * lit * clouds[2], shineY = clouds[1] + LINING * lit * clouds[3];
        float ice = HIGH * shineX * (1 - 0.55f * Math.min(clouds[1], 1f)), mist = LOW * shineY;
        float aureole = AUREOLE / ((1 + rho2 / 3) * (float) Math.sqrt(1 + rho2 / 3));
        for (int c = 0; c < 3; c++) {
            float cold = inner[c] * (FAR[c] + (NEAR[c] - FAR[c]) * lit * lit);
            float amber = cold + (0.5f * outer[c] + inner[c] * AMBER[c] - cold) * 0.35f * warm;
            out[c] = edge * (hush * lit * (amber * ice + cold * mist) + cold * aureole);
        }
    }
}

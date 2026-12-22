package dev.albedo.core.sky;

import java.util.Arrays;

import static dev.albedo.core.sky.SkyMath.exp;
import static dev.albedo.core.sky.SkyMath.length;

final class Eclipse {
    // The moon at size 100 % has a radius of 6 degrees.
    static final float RADIUS = 0.10471976f;
    static final float REACH = 9f;
    static final float CORONA = 0.6f;
    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    private Eclipse() {}

    private static final class Scratch {
        final float[] inner = new float[3], outer = new float[3], light = new float[3], part = new float[4];
    }

    static void sample(float[] block, int index, float[] p, float footprint, float time, float[] out) {
        int base = SkyProgram.index(index, 0);
        float radius = RADIUS * block[base + SkyProgram.SCALE];
        float reach = REACH * radius;
        Arrays.fill(out, 0f);
        // A cosine is never less than this, so most of the sky needs no arc tangent.
        if (-p[2] < 1 - 0.5f * reach * reach) return;
        // An arc tangent stays exact near the center, where an arc cosine loses the small angles.
        float across = length(p[0], p[1]);
        float r = (float) Math.atan2(across, -p[2]) / radius;
        if (r >= REACH) return;
        float x = across > 0 ? p[0] / across * r : 0, y = across > 0 ? p[1] / across * r : 0;
        float fp = footprint / radius;
        float phases = block[base + SkyProgram.PHASES], detail = block[base + SkyProgram.DETAIL];
        float motion = block[base + SkyProgram.MOTION];
        float size = block[base + SkyProgram.AMOUNT] / CORONA, bright = block[base + SkyProgram.BRIGHTNESS] / CORONA;
        int seed = (int) block[base + SkyProgram.SEED];
        Scratch s = SCRATCH.get();
        for (int c = 0; c < 3; c++) {
            s.inner[c] = block[base + SkyProgram.COLOR_1 + c] * block[base + SkyProgram.ALPHA_1];
            s.outer[c] = block[base + SkyProgram.COLOR_2 + c] * block[base + SkyProgram.ALPHA_2];
            s.light[c] = 0;
        }
        if (size > 0 && bright > 0) {
            // A small corona lights less of the clouds.
            float haze = bright * Math.min(size, 1f);
            EclipseAir.light(x, y, fp, detail, motion, time, seed, s.inner, s.outer, s.part);
            for (int c = 0; c < 3; c++) s.light[c] += haze * s.part[c];
            // The size stretches the rays away from the limb, where they stay as bright as they are.
            float pull = r > 1 ? (1 + (r - 1) / size) / r : 1;
            EclipseCorona.light(x * pull, y * pull, fp * pull, 1 / (size * pull), detail, motion, time, seed, s.inner, s.outer, s.part);
            for (int c = 0; c < 3; c++) s.light[c] += bright * s.part[c];
        }
        float cover = 0;
        if (phases > 0) {
            EclipsePhases.light(x, y, fp, detail, motion, time, seed, s.inner, s.outer, s.part);
            cover = over(s, phases);
        }
        EclipseLimb.light(x, y, fp, detail, motion, time, seed, s.inner, s.outer, s.part);
        cover = Math.max(cover, over(s, 1));
        // The shoulder of film keeps the hue of bright light, which a clamp turns into flat white.
        for (int c = 0; c < 3; c++) s.light[c] = 1 - exp(-s.light[c]);
        float a = Math.max(cover, Math.max(s.light[0], Math.max(s.light[1], s.light[2])));
        for (int c = 0; c < 3; c++) out[c] = s.light[c] / Math.max(a, 1e-6f);
        out[3] = a;
    }

    private static float over(Scratch s, float opacity) {
        float a = s.part[3] * opacity;
        for (int c = 0; c < 3; c++) s.light[c] = s.light[c] * (1 - a) + s.part[c] * opacity;
        return a;
    }
}

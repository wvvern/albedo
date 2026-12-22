package dev.albedo.core.sky;

import java.util.Arrays;

import static dev.albedo.core.sky.SkyMath.PI;
import static dev.albedo.core.sky.SkyMath.TAU;
import static dev.albedo.core.sky.SkyMath.clamp01;
import static dev.albedo.core.sky.SkyMath.exp;
import static dev.albedo.core.sky.SkyMath.fract;
import static dev.albedo.core.sky.SkyMath.gauss;
import static dev.albedo.core.sky.SkyMath.length;
import static dev.albedo.core.sky.SkyMath.smooth;
import static dev.albedo.core.sky.SkyMath.wave;

final class EclipseLimb {
    static final float REACH = 1.54f;
    static final float RIM = 0.0072f;
    static final int STRING = 88;
    static final float BEHIND = 3f;
    static final float SUN = 0.9982f;
    private static final int BEADS = 16;
    static final int STARS = 3, RAYS = 13, RAY_SEED = 540, PROMINENCES = 5;
    static final float RAY_WIDTH = 0.0020f, BEAD_REACH = 0.54f, PLASMA_REACH = 0.21f;
    static final float[] ROSE = {1f, 0.035f, 0.070f}, FLAME = {1f, 0.25f, 0.060f}, HOT = {1f, 0.86f, 0.62f}, EMBER = {1f, 0.62f, 0.35f};
    static final float[] EARTHSHINE = {0.0061f, 0.0079f, 0.0113f}, LIGHT = {0.50f, 0.62f, 0.60f};
    static final float[] TYCHO = {-0.140f, -0.680f}, COPERNICUS = {-0.337f, 0.174f};
    static final float CONTRAST = 0.70f, RELIEF = 2.4f, PEAKS = 0.160f, SWELL = 0.0045f;
    static final int NAMED = 10, GRIDS = 7;
    // Angle, half length along the limb, power.
    private static final float[][] BEAD = {{-1.047f, 0.070f, 1f}, {0.017f, 0.055f, 0.70f}, {-2.290f, 0.062f, 0.62f},
            {-1.500f, 0.032f, 0.42f}, {-1.290f, 0.050f, 0.34f}, {-1.960f, 0.060f, 0.50f}, {-2.590f, 0.040f, 0.36f},
            {-0.755f, 0.028f, 0.44f}, {-0.445f, 0.011f, 0.14f}, {-0.140f, 0.016f, 0.26f}, {0.175f, 0.036f, 0.36f},
            {0.600f, 0.013f, 0.09f}, {1.290f, 0.050f, 0.24f}, {1.650f, 0.012f, 0.05f}, {3.080f, 0.010f, 0.07f}, {2.390f, 0.009f, 0.04f}};
    // Angle, height, half width of an arch or 0 for a flame, lean.
    private static final float[][] PROMINENCE = {{2.270f, 0.110f, 0.080f, 0.30f}, {-0.580f, 0.115f, 0f, 0.60f},
            {-1.740f, 0.060f, 0.060f, -0.35f}, {-0.300f, 0.075f, 0f, 0.50f}, {1.840f, 0.052f, 0.030f, -0.50f}};
    // Known craters: place on the disc, radius, depth.
    private static final float[][] CRATER = {{TYCHO[0], TYCHO[1], 0.050f, 1.25f}, {COPERNICUS[0], COPERNICUS[1], 0.052f, 1.15f},
            {-0.115f, -0.850f, 0.088f, 0.85f}, {0.045f, -0.165f, 0.062f, 0.70f}, {0.430f, -0.195f, 0.046f, 1f},
            {0.800f, -0.410f, 0.060f, 1f}, {-0.605f, -0.690f, 0.075f, 0.70f}, {0.340f, -0.560f, 0.080f, 0.75f},
            {-0.100f, 0.780f, 0.044f, 0.80f}, {0.560f, 0.700f, 0.066f, 0.80f}};
    // Noise around the limb: cells per radian, how fast it changes with height, its start, how far the sway moves it.
    private static final float[][] RING = {{34f, 0f, 1.3f, 0f}, {110f, 0f, 4.1f, 0f}, {223f, 0f, 8.3f, 0f}, {52f, 0f, 6.6f, 0f},
            {4f, 0f, 7.7f, 0f}, {170f, 26f, 0.5f, 0.35f}, {430f, 60f, 0.5f, -0.3f}, {300f, 110f, 0.5f, 0.4f}};
    // The seas: center, half width, half height, strength.
    private static final float[][] SEA = {{-0.27f, 0.53f, 0.29f, 0.25f, 1f}, {0.28f, 0.46f, 0.17f, 0.17f, 1f},
            {0.48f, 0.16f, 0.24f, 0.17f, 1f}, {0.82f, 0.29f, 0.065f, 0.11f, 1f}, {0.75f, -0.12f, 0.11f, 0.19f, 1f},
            {0.55f, -0.27f, 0.09f, 0.09f, 1f}, {-0.24f, -0.33f, 0.20f, 0.14f, 0.9f}, {-0.57f, -0.41f, 0.09f, 0.11f, 1f},
            {-0.72f, 0.22f, 0.15f, 0.36f, 1f}, {-0.46f, -0.05f, 0.21f, 0.17f, 0.8f}, {0.02f, 0.83f, 0.42f, 0.05f, 0.8f},
            {0.05f, 0.22f, 0.09f, 0.06f, 0.45f}};
    // Cells per radius of the moon in the hills.
    private static final float[] HILL = {6f, 13.7f, 31f, 70f, 161f};
    private static final ThreadLocal<Parts> PARTS = ThreadLocal.withInitial(Parts::new);

    private static final class Parts {
        float x, y, r, dirX, dirY, fp;
        float detail, motion, time;
        int seed;
        float chop, drops, uneven, spike, vein;
        float glow, fringe, valley, bed;
        float best, second, lane, fanX, fanY;
        int star;
        float starX, starY, starOutX, starOutY, starPower, starSize;
        float raysX, raysY;
        float plasmaX, plasmaY, plumeX, plumeY;
        float craterTone, sea, grain, tone, wobble, relief, dorsa;
        final float[] slope = new float[3], face = new float[3], warm = new float[3], fire = new float[3];
    }

    private EclipseLimb() {}

    // One of the four values in 0..1 in one hash: shift 24 is x of the shader twin, 16 is y, 8 is z, 0 is w.
    private static float dice(int hash, int shift) {
        return ((hash >>> shift) & 255) / 255f;
    }

    private static float cycle(float perHour, float phase, float motion, float time) {
        return wave(fract(Galaxy.turns(perHour, motion, time)) + phase);
    }

    // Height of the edge of the moon over radius 1: smooth plains, ranges of mountains, craters seen from the side. soft: size of a pixel.
    static float profileSoft(float unitX, float unitY, float soft, int seed) {
        float h = 0, wild = 1, last = 1;
        for (int o = 0; o < 9; o++) {
            float many = o == 0 ? 2.6f : 5.7f * exp(0.79f * (o - 1));
            float clear = 1 - smooth(0.25f, 0.5f, soft * many);
            if (clear <= 0) break;
            float n = Noise.noise(unitX * many, unitY * many, 3.7f + 5.3f * o, seed + 400 + o);
            if (o == 0) {
                wild = 0.38f + 0.62f * smooth(-0.20f, 0.26f, n);
            } else if (o == 1) {
                h = SWELL * n;
            } else {
                // The wide ranges are round, only the small ones have sharp crests.
                float peak = 1 - 1.5f * (float) Math.sqrt(n * n + 0.004f + 6 / (many * many));
                float tall = PEAKS / (many + 16) * (1 + 0.045f * many) / (1 + 0.0095f * many);
                h += clear * wild * tall * (peak * peak - 0.45f) * (0.5f + 0.5f * last);
                last = peak;
            }
        }
        float turn = (float) Math.atan2(unitY, unitX) / TAU + 1;
        for (int k = 0; k < 6; k++) {
            int row = k / 3, cells = row == 0 ? 19 : 53;
            float g = turn * cells;
            int at = (int) Math.floor(g) + k - 3 * row - 1;
            int o = Noise.hash(Noise.repeat(at, cells), 20 + row, 0, seed + 400);
            float wide = 0.10f + 0.26f * dice(o, 16), x = Math.abs(g - at - 0.2f - 0.6f * dice(o, 24)) / wide;
            if (x > 1.8f || dice(o, 8) < 0.35f) continue;
            float size = wide * TAU / cells;
            h += (row == 0 ? 0.05f : 0.10f) * size * (0.4f + 0.6f * dice(o, 0))
                    * (0.5f * gauss((x - 1) / 0.32f) - 1 + smooth(0.1f, 1.05f, x)) * (1 - smooth(0.2f, 0.5f, soft / size));
        }
        h += 0.0016f;
        return h > 0 ? h / (1 + 18 * h) : h / (1 - 70 * h);
    }

    // Craters on the sphere, from a few large ones to many dimples: slope of the ground, and its light and dark in craterTone.
    private static void craters(Parts parts, float pz, float foot) {
        float px = parts.x, py = parts.y;
        float flat = (float) Math.sqrt(2 / (1 + pz)), mx = px * flat, my = py * flat;
        float sumX = 0, sumY = 0, sumZ = 0, sumW = 0;
        for (int k = 0; k < NAMED + 9 * GRIDS; k++) {
            float cx, cy, cz, size, deep;
            if (k < NAMED) {
                float[] b = CRATER[k];
                cx = b[0];
                cy = b[1];
                cz = (float) Math.sqrt(1 - (cx * cx + cy * cy));
                size = b[2];
                deep = b[3];
            } else {
                int i = k - NAMED, layer = i / 9, at = i - 9 * layer;
                float cell = 0.40f * exp(-0.58f * layer);
                if (foot > 0.26f * cell) break;
                float shiftX = 19.71f * (layer + 1), shiftY = 7.37f * (layer + 1);
                int idX = (int) Math.floor(mx / cell + shiftX) + at / 3 - 1, idY = (int) Math.floor(my / cell + shiftY) + at % 3 - 1;
                int h = Noise.hash(idX, idY, layer, parts.seed + 100);
                float u = (h & 1023) / 1023f;
                float ex = (idX + (h >>> 22) / 1024f - shiftX) * cell, ey = (idY + ((h >>> 12) & 1023) / 1024f - shiftY) * cell;
                float far2 = ex * ex + ey * ey;
                size = cell * (0.12f + 0.23f * u * u);
                // Most candidates are too far away, whatever the map stretches.
                if (far2 > 2.6f || (mx - ex) * (mx - ex) + (my - ey) * (my - ey) > 13 * size * size) continue;
                float lift = (float) Math.sqrt(1 - 0.25f * far2);
                cx = ex * lift;
                cy = ey * lift;
                cz = 1 - 0.5f * far2;
                u = fract(u * 37);
                deep = 0.30f + 0.90f * u * u;
            }
            float dx = px - cx, dy = py - cy, dz = pz - cz;
            float far = (float) Math.sqrt(dx * dx + dy * dy + dz * dz), x = far / size * (1 + 0.15f * parts.wobble);
            if (x > 2.1f) continue;
            deep *= 1 - smooth(0.32f, 0.75f, foot / size);
            float plain = 0.55f * smooth(0.03f, 0.06f, size);
            float s = smooth(plain, 0.86f, x) * (1 - smooth(0.84f, 1.03f, x))
                    - 0.42f * smooth(0.97f, 1.12f, x) * exp(-2.6f * Math.max(x - 1, 0f)) * (1 - smooth(1.4f, 2.1f, x));
            if (plain > 0.2f) s -= 0.9f * x / 0.15f * gauss(x / 0.15f);
            float push = deep * s / Math.max(far, 1e-5f);
            sumX += push * dx;
            sumY += push * dy;
            sumZ += push * dz;
            sumW += deep * (0.30f * gauss((x - 1) / 0.13f) - 0.22f * (1 - smooth(0.5f, 0.95f, x)));
        }
        parts.slope[0] = sumX;
        parts.slope[1] = sumY;
        parts.slope[2] = sumZ;
        parts.craterTone = sumW;
    }

    // The ground of the moon in earthshine. slope: how the craters tilt it, for other lights.
    private static void face(Parts parts) {
        float qx = parts.x, qy = parts.y, fp = parts.fp;
        float z = (float) Math.sqrt(Math.max(1 - (qx * qx + qy * qy), 0f));
        float foot = fp / Math.max(z, 0.12f), rim = exp(-3.2f * z);
        float lx = LIGHT[0] + 0.45f * rim * qx, ly = LIGHT[1] + 0.45f * rim * qy, lz = LIGHT[2] + 0.45f * rim * z;
        float ll = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        lx /= ll;
        ly /= ll;
        lz /= ll;
        ground(parts, z, foot);
        hills(parts, z, foot, lx, ly, lz);
        float sea = parts.sea, grain = parts.grain, rough = 1 - 0.85f * Math.min(sea, 1f);
        craters(parts, z, fp / Math.max((float) Math.sqrt(z * (float) Math.sqrt(z)), 0.12f));
        float[] slope = parts.slope;
        for (int c = 0; c < 3; c++) slope[c] *= 1 - 0.6f * sea;
        float bright = 1 - 0.64f * sea + 0.25f * rough * grain + parts.craterTone * (1 - 0.6f * sea) + dust(parts);
        bright += 0.45f * exp(-length(qx + 0.61f, qy - 0.14f) / 0.032f) + 0.75f * exp(-length(qx + 0.67f, qy - 0.405f) / 0.02f)
                + 0.5f * exp(-length(qx - 0.70f, qy - 0.276f) / 0.022f);
        float lit = -RELIEF * (slope[0] * lx + slope[1] * ly + slope[2] * lz) + 0.8f * rough * parts.relief
                + 0.35f * sea * parts.dorsa;
        bright = Math.max(bright, 0.12f) * Math.max(1 + lit / (1 + 0.35f * Math.abs(lit)), 0.12f) * (0.80f + rim);
        float blue = Math.min(sea, 1f), shade = 0.75f + (bright - 0.75f) * CONTRAST * (0.3f + 0.7f * parts.detail);
        parts.face[0] = EARTHSHINE[0] * (1 - 0.14f * blue) * shade;
        parts.face[1] = EARTHSHINE[1] * shade;
        parts.face[2] = EARTHSHINE[2] * (0.98f + 0.12f * blue) * shade;
    }

    // The seas with bent coasts, and the grain of the ground.
    private static void ground(Parts parts, float z, float foot) {
        int seed = parts.seed + 11;
        float mx = parts.x + 0.07f * octave(parts, z, foot, 4.4f, 0, seed), my = parts.y + 0.07f * octave(parts, z, foot, 4.4f, 5, seed + 1);
        mx += 0.035f * octave(parts, z, foot, 8.9f, 10, seed + 2);
        my += 0.035f * octave(parts, z, foot, 8.9f, 15, seed + 3);
        float coarse = octave(parts, z, foot, 15f, 0, seed + 4), fine = octave(parts, z, foot, 30.5f, 0, seed + 5);
        parts.wobble = coarse + fine;
        parts.grain = 0.853f * coarse + 0.427f * fine + 0.213f * octave(parts, z, foot, 61.8f, 0, seed + 6)
                + 0.107f * octave(parts, z, foot, 125.5f, 0, seed + 7);
        parts.tone = octave(parts, z, foot, 4.3f, 0, seed + 8);
        float sea = 0;
        for (float[] each : SEA) {
            float u = (mx - each[0]) / each[2], v = (my - each[1]) / each[3];
            sea += each[4] * exp(-0.7f * (u * u + v * v));
        }
        parts.sea = smooth(0.60f, 0.80f, sea + 0.13f * parts.grain) * (0.86f + 0.5f * parts.tone);
    }

    private static float octave(Parts parts, float z, float foot, float many, float start, int seed) {
        float clear = 1 - smooth(0.25f, 0.5f, foot * many);
        return clear <= 0 ? 0 : clear * Noise.noise(parts.x * many + start, parts.y * many + start, z * many + start, seed);
    }

    // Hills and wrinkles: their height here less that a step toward the light.
    private static void hills(Parts parts, float z, float foot, float lx, float ly, float lz) {
        parts.relief = 0;
        parts.dorsa = 0;
        for (int pair = 0; pair < HILL.length; pair++) {
            float many = HILL[pair], clear = 1 - smooth(0.25f, 0.5f, foot * many);
            if (clear <= 0) break;
            for (int far = 0; far < 2; far++) {
                float step = 0.3f * far, up = 1 - 2 * far;
                float n = clear * Noise.noise(parts.x * many + step * lx, parts.y * many + step * ly, z * many + step * lz,
                        parts.seed + 21 + pair);
                float hill = -(float) Math.sqrt(n * n + 0.004f);
                parts.relief += up * hill * (pair == 0 ? 0.5f : 1f);
                if (pair == 0) parts.dorsa += up * gauss(n / 0.035f);
            }
        }
    }

    // Dust thrown out by two young craters: long broken rays and a bright skirt.
    private static float dust(Parts parts) {
        boolean north = parts.y > -0.12f;
        float tx = north ? parts.x - COPERNICUS[0] : parts.x - TYCHO[0], ty = north ? parts.y - COPERNICUS[1] : (parts.y - TYCHO[1]) * 1.35f;
        float reach = north ? 0.24f : 0.66f, tl = Math.max(length(tx, ty), 1e-4f), near = north ? 0.052f : 0.050f, streak = 0;
        for (int o = 0; o < 2; o++) {
            float many = o == 0 ? 3.1f : 9.7f, clear = 1 - smooth(0.25f, 0.5f, parts.fp / tl * many);
            if (clear <= 0) break;
            float n = clear * Noise.noise(tx / tl * many, ty / tl * many, 2 + 1.5f * tl, parts.seed + 30 + o);
            streak += o == 0 ? n : 0.8f * n;
        }
        float grain = parts.grain, thrown = smooth(-0.02f, 0.40f, streak + 0.12f * grain) * (0.9f + 1.4f * parts.tone + 1.1f * grain);
        return (1.7f * Math.max(thrown, 0f) * exp(-1.6f * tl / reach) * (1 - smooth(0.55f, 1f, tl / reach))
                + 0.35f * exp(-Math.max(tl - near, 0f) / near) * (1 + 1.2f * grain)) * smooth(0.7f, 1.1f, tl / near);
    }

    // Thin rays through a point: pairs on one line, each side with its own length. raysY: the part of the light near the tips.
    private static void rays(Parts parts) {
        float dx = parts.starX, dy = parts.starY, size = parts.starSize, fp = parts.fp, sum = 0, tips = 0;
        for (int k = 0; k < RAYS; k++) {
            int o = Noise.hash(k, 0, 0, parts.seed + RAY_SEED + 10 * parts.star);
            float a = PI * (k + 1.3f * dice(o, 24)) / RAYS;
            float ex = (float) Math.cos(a), ey = (float) Math.sin(a);
            float along = dx * ex + dy * ey;
            float u = along < 0 ? dice(o, 16) : dice(o, 0), phase = along < 0 ? dice(o, 8) : fract(dice(o, 16) + dice(o, 0));
            // Rays along the limb would read as a flat streak, so they stay short.
            float len = size * (0.12f + 0.88f * u * u * u) * (0.45f + 0.55f * Math.abs(ex * parts.starOutX + ey * parts.starOutY));
            len *= 1 + 0.16f * cycle(300 + 420 * u, phase, parts.motion, parts.time);
            float t = Math.abs(along) / len;
            if (t >= 1) continue;
            float across = dx * ey - dy * ex;
            float left = 1 - t;
            float thin = RAY_WIDTH * left * (0.35f + 0.65f * u) + 0.0002f, wide = Math.max(thin, 0.6f * fp);
            float v = left * left * thin / wide * gauss(across / wide) / (1 + Math.abs(along) / (0.25f * size));
            sum += v;
            tips += v * t;
        }
        parts.raysX = sum;
        parts.raysY = tips;
    }

    // Fine short straight needles around a bead, mostly on one side. Returns a squared amount.
    private static float fringe(Parts parts) {
        float far = Math.max(length(parts.fanX, parts.fanY), 1e-4f), foot = parts.fp / far;
        float nx = parts.fanX / far, ny = parts.fanY / far, lane = parts.lane;
        float mask = smooth(-0.55f, 0.75f, 0.5f * (nx * (float) Math.cos(2 * lane) + ny * (float) Math.sin(2 * lane))
                - 0.5f * (nx * parts.dirX + ny * parts.dirY));
        float v = 0.30f;
        for (int o = 0; o < 3; o++) {
            float many = o == 0 ? 8f : o == 1 ? 23f : 67f;
            v += (o == 1 ? 1.3f : 0.9f) * Noise.noise(nx * many, ny * many, lane, parts.seed + 33 + o) * (1 - smooth(0.25f, 0.5f, many * foot));
        }
        v = Math.max(v, 0f);
        return mask * v * v;
    }

    // A sheet of plasma along a curve, with threads that stream inside it. plasmaX: density, plasmaY: how hot it is.
    private static void plasma(Parts parts, float along, float across, float wide, float feet, int seed) {
        parts.plasmaX = 0;
        parts.plasmaY = 0;
        if (Math.abs(across) > 4 * wide) return;
        float slow = Galaxy.turns(26, parts.motion, parts.time), fast = Galaxy.turns(41, parts.motion, parts.time);
        float w1 = Galaxy.loop(along * 12, slow, across * 16, seed + 1), w2 = Galaxy.loop(along * 27, fast, across * 45, seed + 2);
        across += wide * (0.50f * w1 + 0.25f * w2);
        // Sharp on the outer side, hanging veils on the inner one.
        float t = across / (wide * Math.max(0.5f, Math.min(1.5f, 1 + 0.8f * w2)));
        float env = exp(-t * t * (t > 0 ? 3f : 0.6f)) - 0.004f;
        if (env <= 0) return;
        float a = thread(along * 9, slow, across, 75, 0.65f, parts.fp, seed + 3);
        float b = thread(along * 14, fast, across, 210, -0.9f, parts.fp, seed + 4);
        float c = thread(along * 24, slow, across, 560, 0.65f, parts.fp, seed + 5);
        float clump = Math.max(0.75f + 0.8f * w2 - 0.7f * w1 + 0.9f * feet, 0.15f);
        float threads = 0.55f * a + 0.75f * b * (0.35f + a) + 0.55f * c * (0.3f + b);
        parts.plasmaX = env * clump * (0.60f + threads);
        parts.plasmaY = clamp01(0.9f * (threads - 0.45f) * env + 0.25f * feet);
    }

    // Threads of the plasma, many across and at a slant. Below a pixel they blend into their mean.
    private static float thread(float run, float turns, float across, float many, float slant, float fp, int seed) {
        float v = Math.max(1 - 2.2f * Math.abs(Galaxy.loop(run, turns, across * many + run * slant, seed)), 0f);
        return 0.33f + (v * v - 0.33f) * (1 - smooth(0.25f, 0.5f, fp * many));
    }

    // One prominence: a sheet, and a smaller one behind it.
    private static void plume(Parts parts, float u, float v, float[] b, int seed) {
        float sum = 0, hot = 0;
        for (int k = 0; k < 2; k++) {
            int o = Noise.hash(k, 1, 0, seed);
            float r1 = dice(o, 24) - 0.5f, r2 = dice(o, 16) - 0.5f, size = 1 - 0.38f * k, lean = b[3] + 0.5f * r1;
            float up = v / (b[1] * size), feet = exp(-4.5f * up);
            if (up > 1.9f) continue;
            float along, across, wide, keep = 1;
            if (b[2] > 0) {
                float foot = b[2] * size * (1 + 0.3f * r2), low = Math.min(foot, b[1] * size);
                float lx = (u - 0.8f * r2 * b[2] * k - lean * v) / foot;
                along = (float) Math.atan2(up, lx) * 0.5f * (foot + b[1] * size);
                across = (length(lx, up) - 0.90f) * low;
                wide = (0.27f + 0.12f * feet) * low;
            } else {
                float curl = 0.34f * cycle(240, r1 - 0.55f * up, parts.motion, parts.time)
                        + 0.22f * cycle(150, r2 - 0.95f * up, parts.motion, parts.time);
                along = v;
                across = u - 0.5f * r2 * b[1] * k - lean * v * (0.35f + 0.5f * up) - 0.32f * b[1] * up * curl;
                wide = b[1] * (0.11f + 0.13f * up + 0.22f * feet);
                keep = 1 - smooth(0.35f, 1.25f, up);
            }
            plasma(parts, along, across, wide, feet, seed + 20 * k + 9);
            float density = parts.plasmaX * keep * (1 - 0.45f * k) * (1 - 0.45f * smooth(0.1f, 1.1f, up));
            sum += density;
            hot += density * parts.plasmaY;
        }
        parts.plumeX = sum;
        parts.plumeY = hot / Math.max(sum, 1e-4f);
    }

    static void light(float x, float y, float fp, float detail, float motion, float time, int seed, float[] inner, float[] outer,
            float[] out) {
        Arrays.fill(out, 0f);
        float r = length(x, y);
        if (r > REACH) return;
        Parts parts = PARTS.get();
        parts.x = x;
        parts.y = y;
        parts.r = r;
        parts.dirX = r > 1e-5f ? x / r : 1f;
        parts.dirY = r > 1e-5f ? y / r : 0f;
        parts.fp = fp;
        parts.detail = detail;
        parts.motion = motion;
        parts.time = time;
        parts.seed = seed;
        float height = 0;
        ring(parts);
        if (Math.abs(r - 1) < 0.03f) height = profileSoft(parts.dirX, parts.dirY, fp, seed);
        parts.glow = 0;
        parts.fringe = 0;
        parts.valley = 0;
        parts.bed = 0;
        parts.fanX = 1;
        parts.fanY = 0;
        parts.raysX = 0;
        parts.raysY = 0;
        if (r > 1 - BEAD_REACH) {
            beads(parts);
            string(parts);
            if (parts.star >= 0) {
                rays(parts);
                parts.raysX *= 10 * parts.starPower;
                parts.raysY *= 10 * parts.starPower;
            }
            float lead = parts.best - parts.second - 0.001f;
            if (lead > 0) parts.fringe = 2 * (0.2f + detail) * lead * fringe(parts);
        }
        compose(parts, height * (1 - 0.9f * parts.bed), inner, outer, out);
    }

    private static void ring(Parts parts) {
        parts.chop = 0;
        parts.drops = 1;
        parts.uneven = 1;
        parts.spike = 0;
        parts.vein = 0;
        float v = parts.r - 1;
        if (Math.abs(v) >= 0.12f) return;
        float sway = cycle(170, 0, parts.motion, parts.time), fine = 0;
        for (int o = 0; o < RING.length; o++) {
            float[] k = RING[o];
            float clear = 1 - smooth(0.25f, 0.5f, parts.fp * k[0]);
            if (clear <= 0) continue;
            float n = Noise.noise(parts.dirX * k[0], parts.dirY * k[0], v * k[1] + k[2] + k[3] * sway,
                    parts.seed + (o < 4 ? 20 : 23) + o);
            if (o == 0) parts.chop = n * clear;
            else if (o < 3) fine += n * clear * (o == 1 ? 1.07f : 0.53f);
            else if (o == 3) parts.drops = (2.6f * smooth(-0.40f, 0.95f, n + 0.22f * fine) - 1) * clear + 1;
            else if (o == 4) parts.uneven += 1.2f * n;
            else if (o < 7) parts.spike += (0.45f - 1.8f * Math.abs(n)) * clear;
            else parts.vein = n * clear;
        }
        parts.uneven = Math.max(parts.uneven + 0.8f * parts.chop + 0.15f * fine, 0.12f);
    }

    private static void beads(Parts parts) {
        float x = parts.x, y = parts.y, dirX = parts.dirX, dirY = parts.dirY, motion = parts.motion, time = parts.time;
        float v = parts.r - SUN;
        parts.best = 0;
        parts.second = 0;
        parts.lane = 0;
        parts.star = -1;
        for (int i = 0; i < BEADS; i++) {
            float[] b = BEAD[i];
            int o = Noise.hash(i, 2, 0, parts.seed);
            float at = b[0] + 0.05f * (dice(o, 24) - 0.5f);
            float ex = (float) Math.cos(at), ey = (float) Math.sin(at);
            float dx = x - ex * SUN, dy = y - ey * SUN;
            float far = length(dx, dy);
            if (far > BEAD_REACH) continue;
            float u = dirY * ex - dirX * ey;
            float power = b[2] * (1 + 0.16f * cycle(560 + 500 * dice(o, 16), dice(o, 8), motion, time)
                    + 0.10f * cycle(1300 + 900 * dice(o, 8), dice(o, 16), motion, time));
            float broken = 1 + (parts.drops - 1) * exp(-Math.abs(v) / 0.007f);
            parts.bed = Math.max(parts.bed, gauss(0.7f * u / b[1]));
            parts.valley += gauss(u / b[1]) * (0.0020f + 0.0090f * b[2]) * parts.drops;
            float beside = Math.max(Math.abs(u) - 0.5f * b[1], 0f), near = length(beside, v);
            float n = near / (0.0055f + 0.0100f * b[2]), fall = 1 - smooth(0.15f, 0.8f, far / BEAD_REACH);
            parts.glow += power * fall * broken * 11 / ((1 + n * n) * (1 + 0.5f * n));
            float fan = power * fall * exp(-near / (0.007f + 0.048f * b[2] * b[2]));
            parts.second = Math.max(parts.second, Math.min(fan, parts.best));
            if (fan > parts.best) {
                parts.best = fan;
                parts.fanX = dx;
                parts.fanY = dy;
                parts.lane = 3.7f * i;
            }
            // The stars are too far apart to overlap.
            if (i < STARS && far < 0.5f * (float) Math.sqrt(b[2]) + 0.05f) {
                parts.star = i;
                parts.starX = dx;
                parts.starY = dy;
                parts.starOutX = ex;
                parts.starOutY = ey;
                parts.starPower = power;
                parts.starSize = 0.46f * (float) Math.sqrt(b[2]);
            }
        }
    }

    // A string of small beads between the large ones, dense along the lower and right edge.
    private static void string(Parts parts) {
        float fp = parts.fp, v = parts.r - SUN;
        float turn = (float) Math.atan2(parts.dirY, parts.dirX) / TAU * STRING;
        float where = smooth(-0.55f, 0.75f, parts.dirX * 0.42f - parts.dirY * 0.90f);
        for (int i = -1; i <= 1; i++) {
            int cell = (int) Math.floor(turn) + i;
            int o = Noise.hash(Noise.repeat(cell, STRING), 3, 0, parts.seed);
            float ox = dice(o, 24), ow = dice(o, 0), big = ox * ox * ox;
            float u = (turn - cell - 0.15f - 0.7f * dice(o, 16)) / STRING * TAU;
            float power = (0.04f + 0.75f * big) * smooth(0.75f - 0.75f * where, 0.95f, dice(o, 8) + 0.2f * where)
                    * (1 + 0.22f * cycle(500 + 700 * ow, dice(o, 16), parts.motion, parts.time));
            float size = 0.0035f + 0.0060f * big, beside = Math.max(Math.abs(u) - 0.012f * ow * ox, 0f);
            float x2 = (beside * beside + v * v) / (size * size + 0.2f * fp * fp);
            parts.glow += power * 11 / ((1 + x2) * (1 + 0.25f * x2)) * (1 - smooth(0.03f, 0.06f, Math.abs(v)));
            parts.bed = Math.max(parts.bed, Math.min(4 * power, 1f) * gauss(u / (0.014f + 0.012f * ow)));
            parts.valley += 0.006f * Math.min(5 * power, 1f) * gauss(u / (0.006f + 0.010f * ow));
        }
    }

    private static void compose(Parts parts, float height, float[] inner, float[] outer, float[] out) {
        float r = parts.r, fp = parts.fp, dirX = parts.dirX, dirY = parts.dirY, rich = 0.2f + parts.detail, uneven = parts.uneven;
        float edge = 1 + height - parts.valley;
        float cover = clamp01((edge - r) / fp + 0.5f);
        float sun = Math.max(clamp01((SUN - r) / fp + 0.5f) - cover, 0f) * smooth(0.0002f, 0.0012f, parts.valley);
        float[] warm = parts.warm, fire = parts.fire;
        float most = Math.max(Math.max(outer[0], outer[1]), Math.max(outer[2], 1e-3f));
        for (int c = 0; c < 3; c++) {
            warm[c] = outer[c] / most;
            fire[c] = 0;
        }
        float glow = parts.glow;
        if (cover > 0) {
            face(parts);
            // The beads light the ground around them at a grazing angle.
            float facing = (parts.slope[0] * parts.fanX + parts.slope[1] * parts.fanY) / Math.max(length(parts.fanX, parts.fanY), 1e-4f);
            glow *= 1 + (Math.max(0.35f, Math.min(1.9f, 1 + 1.2f * facing)) - 1) * cover;
        }
        float burn = 5 + 28 * smooth(0, 0.005f, SUN - r), near = glow + parts.fringe + parts.raysX - parts.raysY;
        for (int c = 0; c < 3; c++) {
            out[c] = -(float) Math.log(1 - 0.9999f * sun * (1 - exp(-burn * HOT[c]))) + near * warm[c] + parts.raysY * warm[c] * EMBER[c];
        }
        float v = r - 1, veil = 0;
        if (Math.abs(v) < 0.08f) {
            float side = 0.35f + 0.65f * smooth(-0.7f, 0.8f, dirX * 0.42f - dirY * 0.9f);
            // A low shell of fire around the sun: the mountains hide it, the valleys and plains let it through.
            float high = RIM * side * uneven * Math.max(1 + 1.2f * rich * parts.spike, 0.2f), wide = Math.max(high, 0.45f * fp);
            float shell = high / wide * exp(-Math.max(v, 0f) / wide) * (1 - smooth(0.045f, 0.08f, v));
            veil = 1 - exp(-2.2f * shell);
            float flow = (0.7f + 5 * shell * shell) * Math.max(1 + 1.1f * parts.vein + 0.4f * parts.chop, 0.2f);
            // Light that spills over the edge.
            float spill = cover * exp(-Math.max(edge - r, 0f) / Math.max(0.0012f, 0.5f * fp)) * exp(-Math.max(height, 0f) / 0.0035f)
                    * Math.min(0.0012f / fp, 1f);
            float ember = side * side * uneven * (0.20f * exp(-Math.abs(v) / 0.008f) + 0.10f * exp(-Math.abs(v) / 0.022f));
            float toWarm = 0.25f + 0.6f * side * Math.min(uneven, 1f), toTint = Math.min(1.3f * shell, 1f);
            for (int c = 0; c < 3; c++) {
                float tint = ROSE[c] + (warm[c] - ROSE[c]) * toWarm;
                fire[c] = veil * flow * (ROSE[c] + (tint - ROSE[c]) * toTint);
                out[c] += spill * (0.35f * inner[c] + 1.6f * side * uneven * tint) + ember * warm[c] * EMBER[c];
            }
        }
        if (v > -0.02f && v < PLASMA_REACH && cover < 1) {
            float u = 0, nearest = 0.9f;
            int which = -1;
            for (int i = 0; i < PROMINENCES; i++) {
                float toX = (float) Math.cos(PROMINENCE[i][0]), toY = (float) Math.sin(PROMINENCE[i][0]);
                float facing = dirX * toX + dirY * toY;
                if (facing > nearest) {
                    nearest = facing;
                    u = r * (dirY * toX - dirX * toY);
                    which = i;
                }
            }
            if (which >= 0 && Math.abs(u) < 0.24f) {
                plume(parts, u, Math.max(v, 0f), PROMINENCE[which], parts.seed + 60 + 100 * which);
                float thick = 0.99f * (1 - exp(-8 * parts.plumeX));
                for (int c = 0; c < 3; c++) {
                    float tint = ROSE[c] + (FLAME[c] - ROSE[c]) * parts.plumeY;
                    fire[c] = fire[c] * (1 - thick) + thick * (0.45f + 1.1f * parts.plumeX) * tint;
                }
                veil += (1 - veil) * thick;
            }
        }
        // The edge counts after the shoulder of the film, or the bright corona behind it would turn it into stairs.
        float hide = 1 + (float) Math.log(1 - (1 - exp(-BEHIND)) * (1 - cover)) / BEHIND;
        for (int c = 0; c < 3; c++) out[c] += (cover > 0 ? cover * parts.face[c] : 0) + (1 - hide) * fire[c];
        out[3] = hide + (1 - hide) * veil;
    }
}

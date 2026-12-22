package dev.albedo.core.sky;

final class Noise {
    static final float LACUNARITY = 2.03f, FBM_GAIN = 1.6f;
    static final int OCTAVE_SEED = 1013;
    static final float RIDGED_LACUNARITY = 2.1f;
    static final int RIDGED_SEED = 7919;

    private Noise() {}

    // An integer hash for the noise pattern. sky_noise.glsl has the same one, so that both draw the same sky.
    static int hash(int x, int y, int z, int seed) {
        int h = seed * 0x27D4EB2D ^ x * 0x165667B1 ^ y * 0x1B873593 ^ z * 0x6C8E9CF5;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return h;
    }

    static float unit(int hash) {
        return (hash >>> 8) / 16777216f;
    }

    private static float grad(int h, float x, float y, float z) {
        switch (h & 15) {
            case 0: return x + y;
            case 1: return -x + y;
            case 2: return x - y;
            case 3: return -x - y;
            case 4: return x + z;
            case 5: return -x + z;
            case 6: return x - z;
            case 7: return -x - z;
            case 8: return y + z;
            case 9: return -y + z;
            case 10: return y - z;
            case 11: return -y - z;
            case 12: return x + y;
            case 13: return -x + y;
            case 14: return -y + z;
            default: return -y - z;
        }
    }

    static float fade(float t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float noise(float x, float y, float z, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
        float xf = x - xi, yf = y - yi, zf = z - zi;
        float u = fade(xf), v = fade(yf), w = fade(zf);
        float x00 = lerp(grad(hash(xi, yi, zi, seed), xf, yf, zf), grad(hash(xi + 1, yi, zi, seed), xf - 1, yf, zf), u);
        float x10 = lerp(grad(hash(xi, yi + 1, zi, seed), xf, yf - 1, zf), grad(hash(xi + 1, yi + 1, zi, seed), xf - 1, yf - 1, zf), u);
        float x01 = lerp(grad(hash(xi, yi, zi + 1, seed), xf, yf, zf - 1), grad(hash(xi + 1, yi, zi + 1, seed), xf - 1, yf, zf - 1), u);
        float x11 = lerp(grad(hash(xi, yi + 1, zi + 1, seed), xf, yf - 1, zf - 1),
                grad(hash(xi + 1, yi + 1, zi + 1, seed), xf - 1, yf - 1, zf - 1), u);
        return lerp(lerp(x00, x10, v), lerp(x01, x11, v), w);
    }

    static float value(float x, float y, int periodX, int periodY, int seed) {
        float fx = (float) Math.floor(x), fy = (float) Math.floor(y);
        int x0 = repeat((int) fx, periodX), x1 = repeat((int) fx + 1, periodX), y0 = repeat((int) fy, periodY), y1 = repeat((int) fy + 1, periodY);
        float u = fade(x - fx), v = fade(y - fy);
        float a = unit(hash(x0, y0, 0, seed)), b = unit(hash(x1, y0, 0, seed));
        float c = unit(hash(x0, y1, 0, seed)), d = unit(hash(x1, y1, 0, seed));
        float top = a + (b - a) * u, bottom = c + (d - c) * u;
        return top + (bottom - top) * v;
    }

    static int repeat(int i, int n) {
        return n > 0 ? Math.floorMod(i, n) : i;
    }

    static boolean cellPoint(int hx, int hy, int hz, int hash, float n, float[] out) {
        float vx = hx + ((hash >>> 22) + 0.5f) / 1024f;
        float vy = hy + (((hash >>> 12) & 1023) + 0.5f) / 1024f;
        float vz = hz + (((hash >>> 2) & 1023) + 0.5f) / 1024f;
        float len = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (len < 1e-3f) return false;
        float x = vx / len, y = vy / len, z = vz / len;
        // The point of the cell moved onto the sphere, and the cell keeps it only when it stays in the cell.
        if ((int) Math.floor(x * n) != hx || (int) Math.floor(y * n) != hy || (int) Math.floor(z * n) != hz) return false;
        out[0] = x;
        out[1] = y;
        out[2] = z;
        return true;
    }

    static float fbm(float x, float y, float z, int seed, int octaves) {
        return fbmSoft(x, y, z, seed, octaves, 0);
    }

    static float fbmSoft(float x, float y, float z, int seed, int octaves, float footprint) {
        // The sum of the weights of all octaves, the same as in fbm, also when the fine octaves are gone.
        float sum = 0, amp = 1, norm = norm(octaves), f = footprint;
        for (int o = 0; o < octaves; o++) {
            float t = Math.max(0f, Math.min(1f, (f - 0.25f) / 0.25f));
            // Each finer octave has a larger footprint, so all octaves from here are gone.
            if (t >= 1) break;
            sum += noise(x, y, z, seed + o * OCTAVE_SEED) * amp * (1 - t * t * (3 - 2 * t));
            amp *= 0.5f;
            x *= LACUNARITY;
            y *= LACUNARITY;
            z *= LACUNARITY;
            f *= LACUNARITY;
        }
        return sum / norm * FBM_GAIN;
    }

    static float fbmPart(float x, float y, float z, int seed, int first, int last, int octaves) {
        float sum = 0, amp = 1;
        for (int o = 0; o < last; o++) {
            if (o >= first) sum += noise(x, y, z, seed + o * OCTAVE_SEED) * amp;
            amp *= 0.5f;
            x *= LACUNARITY;
            y *= LACUNARITY;
            z *= LACUNARITY;
        }
        return sum / norm(octaves) * FBM_GAIN;
    }

    private static float norm(int octaves) {
        return 2 - 2 * (float) Math.pow(0.5, octaves);
    }

    static float ridged(float x, float y, float z, int seed, int octaves) {
        float sum = 0, amp = 0.5f, norm = 0, prev = 1;
        for (int o = 0; o < octaves; o++) {
            float n = 1 - Math.abs(noise(x, y, z, seed + o * RIDGED_SEED));
            n *= n;
            sum += n * amp * prev;
            norm += amp;
            prev = n;
            amp *= 0.5f;
            x *= RIDGED_LACUNARITY;
            y *= RIDGED_LACUNARITY;
            z *= RIDGED_LACUNARITY;
        }
        return Math.min(1f, sum / norm);
    }
}

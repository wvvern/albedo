package dev.albedo.core.sky;

final class SkyMath {
    private SkyMath() {
    }

    static float smooth(float a, float b, float t) {
        float x = clamp01((t - a) / (b - a));
        return x * x * (3 - 2 * x);
    }

    static float wave(float turns) {
        return (float) Math.sin(2 * Math.PI * (turns - Math.floor(turns)));
    }

    static float gauss(float v) {
        return (float) Math.exp(-v * v);
    }

    static float clamp01(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }
}

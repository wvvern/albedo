package dev.albedo.core.config;

final class Range {
    private Range() {
    }

    static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}

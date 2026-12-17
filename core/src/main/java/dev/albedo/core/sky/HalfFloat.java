package dev.albedo.core.sky;

final class HalfFloat {
    private HalfFloat() {
    }

    static short encodeSigned(float v) {
        return v < 0 ? (short) (encode(-v) | 0x8000) : encode(v);
    }

    static short encode(float v) {
        // This test is also false for NaN, which then gives 0 as a negative value does.
        if (!(v > 0)) return 0;
        int bits = Float.floatToIntBits(Math.min(65504f, v));
        int exp = (bits >>> 23) - 127 + 15;
        int mantissa = bits & 0x7FFFFF;
        if (exp > 0) return (short) (((exp << 10) | (mantissa >> 13)) + ((mantissa >> 12) & 1));
        // A value below the smallest normal half float is a subnormal: its mantissa with the hidden bit, moved right.
        if (exp < -10) return 0;
        int shift = 14 - exp;
        return (short) (((mantissa | 0x800000) + (1 << (shift - 1))) >> shift);
    }

    static float decode(short bits) {
        int exp = (bits >> 10) & 0x1F, mantissa = bits & 0x3FF;
        float v = exp == 0 ? mantissa / 16777216f : (float) ((1 + mantissa / 1024.0) * Math.pow(2, exp - 15));
        return (bits & 0x8000) != 0 ? -v : v;
    }
}

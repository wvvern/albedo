package dev.albedo.core.texture;

final class ColorCache {
    private static final int MAX_SIZE = 1 << 13;
    private final int[] keys, values;
    private final boolean[] used;
    private final int mask;
    private int count;
    private int spare;

    ColorCache(int pixels) {
        int size = Integer.highestOneBit(Math.max(4, Math.min(MAX_SIZE, pixels * 2) - 1)) << 1;
        keys = new int[size];
        values = new int[size];
        used = new boolean[size];
        mask = size - 1;
    }

    int slot(int argb) {
        int i = (argb * 0x9E3779B9 >>> 16) & mask;
        while (used[i] && keys[i] != argb) i = (i + 1) & mask;
        return i;
    }

    boolean has(int slot) {
        return used[slot];
    }

    void store(int slot, int argb, int result) {
        if (count * 2 >= keys.length) {
            spare = result;
            return;
        }
        used[slot] = true;
        keys[slot] = argb;
        values[slot] = result;
        count++;
    }

    int value(int slot, int argb) {
        return used[slot] && keys[slot] == argb ? values[slot] : spare;
    }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

import java.util.ArrayList;
import java.util.List;

public abstract class Blur<T> {
    private static final float DEVIATIONS = 1.75f;
    private static final int RESULT = 2;
    private final List<T> pictures = new ArrayList<>();
    private T sharp;
    private int width, height;
    private float deviation;

    protected abstract T make(int width, int height);

    protected abstract void free(T picture);

    protected abstract void copy(T from, T to);

    public final boolean use(int windowWidth, int windowHeight, float standardDeviation) {
        if (windowWidth <= 0 || windowHeight <= 0 || !Float.isFinite(standardDeviation) || standardDeviation <= 0) {
            throw new IllegalArgumentException("blur dimensions");
        }
        if (!pictures.isEmpty() && width == windowWidth && height == windowHeight && deviation == standardDeviation) return false;
        free();
        width = windowWidth;
        height = windowHeight;
        deviation = standardDeviation;
        float pixel = deviation * DEVIATIONS;
        int lastWidth = Math.max(1, Math.round(width / pixel)), lastHeight = Math.max(1, Math.round(height / pixel)), larger = 1;
        while (width >= 4 * lastWidth * larger) larger *= 2;
        for (; larger > 0; larger /= 2) pictures.add(make(lastWidth * larger, lastHeight * larger));
        return true;
    }

    public final void keep(boolean isSharp) {
        if (isSharp == (sharp != null)) return;
        if (isSharp) sharp = make(width, height);
        else freeSharp();
    }

    private void freeSharp() {
        if (sharp != null) free(sharp);
        sharp = null;
    }

    public final T sharp() { return sharp; }

    public final T result() { return pictures.get(Math.min(RESULT, pictures.size() - 1)); }

    public final void run() {
        if (sharp != null) copy(null, sharp);
        for (int i = 0; i < pictures.size(); i++) copy(i == 0 ? null : pictures.get(i - 1), pictures.get(i));
        for (int i = pictures.size() - 2; i >= RESULT; i--) copy(pictures.get(i + 1), pictures.get(i));
    }

    public final void free() {
        pictures.forEach(this::free);
        pictures.clear();
        freeSharp();
    }
}

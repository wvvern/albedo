// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

import java.util.ArrayList;
import java.util.List;

/**
 * Blurs the picture of the game as a Gaussian curve does. It copies it into smaller and smaller pictures, each half as large as the one before,
 * and back into some of them. The graphics card does this with nothing but smooth copies, and all of them together are smaller than the window.
 */
public abstract class Blur<T> {
    /** The smallest picture has one pixel for so many standard deviations. */
    private static final float DEVIATIONS = 1.75f;
    /** Which picture is the result: smaller ones would show their pixels. */
    private static final int RESULT = 2;
    private final List<T> pictures = new ArrayList<>();
    /** The game as it is, or null. */
    private T sharp;
    private int width, height;
    private float deviation;

    /** With any pixels. */
    protected abstract T make(int width, int height);

    protected abstract void free(T picture);

    /** Fills a picture with another one, which is larger or smaller. from: null for the game. */
    protected abstract void copy(T from, T to);

    /** Prepares the pictures for a window. Returns true when the result is another one than before. */
    public final boolean use(int windowWidth, int windowHeight, float standardDeviation) {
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

    /** After use: whether sharp gives the game as it is. */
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

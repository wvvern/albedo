// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

/** Corners, shadows and ramps as white pixels that are more or less see-through, so that each takes any color. */
final class Masks {
    private static final int WHITE = 0xFFFFFF;

    interface Cover {
        float at(float x, float y);
    }

    private Masks() {}

    static int white(float cover) { return Math.round(255 * Math.max(0, Math.min(1, cover))) << 24 | WHITE; }

    static int[] of(int width, int height, Cover cover) {
        int[] mask = new int[width * height];
        for (int i = 0; i < mask.length; i++) mask[i] = white(cover.at(i % width + 0.5f, i / width + 0.5f));
        return mask;
    }

    /** The upper left corner of a round box. */
    static Cover corner(float radius) {
        return (x, y) -> x >= radius || y >= radius ? 1 : radius - (float) Math.hypot(radius - x, radius - y) + 0.5f;
    }

    /** The same of its border. */
    static Cover border(float radius, float thick) {
        Cover outer = corner(radius), inner = corner(Math.max(0, radius - thick));
        return (x, y) -> clamp(outer.at(x, y)) - (x < thick || y < thick ? 0 : clamp(inner.at(x - thick, y - thick)));
    }

    /** How much of the border in a corner has the color of the upper side: all at the top, nothing at the left. */
    static float upper(float radius, float x, float y) {
        if (x >= radius) return 1;
        return y >= radius ? 0 : (float) (Math.atan2(radius - y, radius - x) / (Math.PI / 2));
    }

    /** The upper left quarter of the shadow of a round box. reach: how far it goes out. size: of the quarter, with the part under the box. */
    static int[] shadow(float radius, float blur, int reach, int size) {
        int step = Math.max(1, (int) (blur / 3)), coarse = size / step + 3;
        Cover box = corner(radius);
        float[] sharp = new float[coarse * coarse];
        for (int i = 0; i < sharp.length; i++) {
            float x = (i % coarse + 0.5f) * step - reach, y = (i / coarse + 0.5f) * step - reach;
            sharp[i] = x < 0 || y < 0 ? 0 : clamp(box.at(x, y));
        }
        float[] soft = blur(blur(sharp, coarse, blur / step), coarse, blur / step);
        return of(size, size, (x, y) -> between(soft, coarse, x / step - 0.5f, y / step - 0.5f));
    }

    /** Each row, and the result turned, so that the second time does the columns. Beyond the end the box goes on. */
    private static float[] blur(float[] from, int size, float sigma) {
        int reach = (int) Math.ceil(sigma * 3);
        float[] weights = new float[2 * reach + 1], to = new float[from.length];
        float all = 0;
        for (int i = 0; i < weights.length; i++) all += weights[i] = (float) Math.exp(-(i - reach) * (i - reach) / (2 * sigma * sigma));
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                float sum = 0;
                for (int i = Math.max(0, reach - column); i < weights.length; i++) {
                    sum += weights[i] * from[row * size + Math.min(size - 1, column + i - reach)];
                }
                to[column * size + row] = sum / all;
            }
        }
        return to;
    }

    private static float between(float[] from, int size, float x, float y) {
        float left = Math.max(0, x), top = Math.max(0, y);
        int column = Math.min(size - 2, (int) left), row = Math.min(size - 2, (int) top), at = row * size + column;
        float across = left - column, down = top - row;
        float upper = from[at] * (1 - across) + from[at + 1] * across, lower = from[at + size] * (1 - across) + from[at + size + 1] * across;
        return upper * (1 - down) + lower * down;
    }

    static float clamp(float cover) { return Math.max(0, Math.min(1, cover)); }
}

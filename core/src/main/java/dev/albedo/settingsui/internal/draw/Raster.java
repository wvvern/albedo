// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

/** Fills an outline: for each pixel, how much of it lies inside. Each line adds its signed area to the pixels right of it. */
final class Raster {
    /** How far the middle of a curve may lie beside the line that stands for it, in pixels. */
    private static final float FLAT = 0.05f;

    private final int width, height;
    private final float[] change;
    private float x, y;

    /** Nothing of the outline may lie left or right of it. */
    Raster(int width, int height) {
        this.width = width;
        this.height = height;
        change = new float[width * height + 2];
    }

    void move(float toX, float toY) {
        x = toX;
        y = toY;
    }

    void curve(float controlX, float controlY, float toX, float toY) {
        float bend = Math.max(Math.abs(x - 2 * controlX + toX), Math.abs(y - 2 * controlY + toY)), fromX = x, fromY = y;
        int steps = (int) Math.ceil(Math.sqrt(bend / 4 / FLAT));
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps, s = 1 - t;
            line(s * s * fromX + 2 * s * t * controlX + t * t * toX, s * s * fromY + 2 * s * t * controlY + t * t * toY);
        }
        line(toX, toY);
    }

    void line(float toX, float toY) {
        float sign = y < toY ? 1 : -1, topX = y < toY ? x : toX, top = Math.min(y, toY), bottom = Math.max(y, toY);
        float slope = top == bottom ? 0 : (toX - x) / (toY - y);
        x = toX;
        y = toY;
        for (int row = Math.max(0, (int) top); row < height && row < bottom; row++) {
            float from = Math.max(row, top), to = Math.min(row + 1, bottom);
            if (to > from) row(row * width, topX + (from - top) * slope, topX + (to - top) * slope, (to - from) * sign);
        }
    }

    /** A piece of a line in one row. high: how much of the row it crosses, with its sign. */
    private void row(int start, float fromX, float toX, float high) {
        float left = Math.min(fromX, toX), right = Math.max(fromX, toX);
        int first = (int) left, last = Math.max(first + 1, (int) Math.ceil(right));
        if (last == first + 1) {
            float before = (left + right) / 2 - first;
            change[start + first] += high * (1 - before);
            change[start + last] += high * before;
            return;
        }
        float each = high / (right - left), inside = 0;
        for (int column = first; column < last; column++) {
            float from = Math.max(column, left), to = Math.min(column + 1, right), part = (to - from) * each;
            float before = (from + to) / 2 - column;
            change[start + column] += inside + part * (1 - before);
            inside = part * before;
        }
        change[start + last] += inside;
    }

    int[] mask() {
        int[] mask = new int[width * height];
        float sum = 0;
        for (int i = 0; i < mask.length; i++) {
            if (i % width == 0) sum = 0;
            sum += change[i];
            mask[i] = Masks.white(Math.abs(sum));
        }
        return mask;
    }
}

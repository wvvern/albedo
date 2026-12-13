// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.internal.port.Surface;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What is drawn, in real pixels: rectangles of one texture after the other, cut at the clip. It can be sent again as often as needed. */
final class Sheet {
    private static final int NUMBERS = 8, FIRST = 256;

    private interface Part {
        void send(Surface surface);
    }

    private final List<Part> parts = new ArrayList<>();
    private String texture;
    private float[] at;
    private int[] argb;
    private int count;
    private int left, top, right, bottom;

    void start(int width, int height) {
        parts.clear();
        count = 0;
        clip(new int[] {0, 0, width, height});
    }

    int[] clip() { return new int[] {left, top, right, bottom}; }

    void clip(int[] to) {
        left = to[0];
        top = to[1];
        right = to[2];
        bottom = to[3];
    }

    /** Inside of the clip that there is. */
    void clip(int x0, int y0, int x1, int y1) {
        left = Math.max(left, x0);
        top = Math.max(top, y0);
        right = Math.min(right, x1);
        bottom = Math.min(bottom, y1);
    }

    /** Whether nothing of it would show. */
    boolean isHidden(int x0, int y0, int x1, int y1) { return x1 <= left || x0 >= right || y1 <= top || y0 >= bottom; }

    /** u, v: from 0 to 1 in the texture. They may go backwards. */
    void quad(String of, int x0, int y0, int x1, int y1, float u0, float v0, float u1, float v1, int color) {
        if (color >>> 24 == 0 || x0 >= x1 || y0 >= y1 || isHidden(x0, y0, x1, y1)) return;
        if (!of.equals(texture)) finish();
        texture = of;
        if (count == 0) {
            at = new float[FIRST * NUMBERS];
            argb = new int[FIRST];
        } else if (count == argb.length) {
            at = Arrays.copyOf(at, at.length * 2);
            argb = Arrays.copyOf(argb, argb.length * 2);
        }
        int fromX = Math.max(x0, left), fromY = Math.max(y0, top), toX = Math.min(x1, right), toY = Math.min(y1, bottom), i = count * NUMBERS;
        float perX = (u1 - u0) / (x1 - x0), perY = (v1 - v0) / (y1 - y0);
        at[i] = fromX;
        at[i + 1] = fromY;
        at[i + 2] = toX;
        at[i + 3] = toY;
        at[i + 4] = u0 + (fromX - x0) * perX;
        at[i + 5] = v0 + (fromY - y0) * perY;
        at[i + 6] = u1 + (toX - x1) * perX;
        at[i + 7] = v1 + (toY - y1) * perY;
        argb[count++] = color;
    }

    void gameText(String text, boolean shadow, int x, int y, int size, int color) {
        finish();
        int x0 = left, y0 = top, x1 = right, y1 = bottom;
        if (x0 < x1 && y0 < y1) parts.add(surface -> surface.text(text, shadow, x, y, size, color, x0, y0, x1, y1));
    }

    /** Another sheet, which changes in each frame. */
    void add(Runnable draw, Sheet other) {
        finish();
        parts.add(surface -> {
            draw.run();
            other.send(surface);
        });
    }

    private void finish() {
        if (count == 0) return;
        String of = texture;
        float[] places = at;
        int[] colors = argb;
        int quads = count;
        parts.add(surface -> surface.quads(of, places, colors, quads));
        count = 0;
    }

    void send(Surface surface) {
        finish();
        for (int i = 0; i < parts.size(); i++) parts.get(i).send(surface);
    }
}

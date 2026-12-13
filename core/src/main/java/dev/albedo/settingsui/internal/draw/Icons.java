// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.api.Icon;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Draws the icons, which are lines with round ends in a box of 24. tools/bake.py writes them. */
final class Icons {
    private static final float BOX = 24, LINE = 1.75f, DOTS = 2.6f;
    private static final int CURVE_STEPS = 12;
    /** For each icon its lines, four numbers for each. */
    private static final Map<Icon, List<float[]>> ALL = load();

    private Icons() {}

    private static Map<Icon, List<float[]>> load() {
        Map<Icon, List<float[]>> all = new EnumMap<>(Icon.class);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(Icons.class.getResourceAsStream("icons.txt"), StandardCharsets.US_ASCII))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                String[] words = line.split(" ");
                all.put(Icon.valueOf(words[0]), lines(words));
            }
            return all;
        } catch (IOException broken) {
            throw new UncheckedIOException(broken);
        }
    }

    private static List<float[]> lines(String[] words) {
        List<float[]> lines = new ArrayList<>();
        float x = 0, y = 0;
        for (int i = 1; i < words.length;) {
            boolean isCurve = words[i].equals("C"), isMove = words[i].equals("M");
            float[] p = new float[isCurve ? 6 : 2];
            for (int n = 0; n < p.length; n++) p[n] = Float.parseFloat(words[i + 1 + n]);
            i += 1 + p.length;
            float startX = x, startY = y;
            int steps = isMove ? 0 : isCurve ? CURVE_STEPS : 1;
            for (int step = 1; step <= steps; step++) {
                float t = (float) step / steps, s = 1 - t, a = s * s * s, b = 3 * s * s * t, c = 3 * s * t * t, d = t * t * t;
                float nextX = isCurve ? a * startX + b * p[0] + c * p[2] + d * p[4] : p[0];
                float nextY = isCurve ? a * startY + b * p[1] + c * p[3] + d * p[5] : p[1];
                lines.add(new float[] {x, y, nextX, nextY});
                x = nextX;
                y = nextY;
            }
            if (isMove) {
                x = p[0];
                y = p[1];
            }
        }
        return lines;
    }

    /** size: its width in pixels. */
    static int[] draw(Icon icon, float size) {
        float unit = size / BOX, half = (icon == Icon.GRIP || icon == Icon.MORE ? DOTS : LINE) / 2 * unit;
        int pixels = (int) Math.ceil(size);
        List<float[]> lines = ALL.get(icon);
        return Masks.of(pixels, pixels, (x, y) -> {
            float nearest = Float.MAX_VALUE;
            for (float[] line : lines) nearest = Math.min(nearest, distance(line, x / unit, y / unit));
            return half - (float) Math.sqrt(nearest) * unit + 0.5f;
        });
    }

    /** From a line to a point, squared. */
    private static float distance(float[] line, float x, float y) {
        float dx = line[2] - line[0], dy = line[3] - line[1], long2 = dx * dx + dy * dy;
        float t = long2 == 0 ? 0 : Masks.clamp(((x - line[0]) * dx + (y - line[1]) * dy) / long2);
        float awayX = line[0] + t * dx - x, awayY = line[1] + t * dy - y;
        return awayX * awayX + awayY * awayY;
    }
}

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

final class Icons {
    private static final float BOX = 24, LINE = 1.75f, DOTS = 2.6f;
    private static final int CURVE_STEPS = 12;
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
            String cmd = words[i++];
            if (cmd.equals("C")) {
                float c1x = Float.parseFloat(words[i++]), c1y = Float.parseFloat(words[i++]);
                float c2x = Float.parseFloat(words[i++]), c2y = Float.parseFloat(words[i++]);
                float endX = Float.parseFloat(words[i++]), endY = Float.parseFloat(words[i++]);
                float startX = x, startY = y;
                for (int step = 1; step <= CURVE_STEPS; step++) {
                    float t = (float) step / CURVE_STEPS, inv = 1 - t;
                    float w0 = inv * inv * inv, w1 = 3 * inv * inv * t, w2 = 3 * inv * t * t, w3 = t * t * t;
                    float nextX = w0 * startX + w1 * c1x + w2 * c2x + w3 * endX;
                    float nextY = w0 * startY + w1 * c1y + w2 * c2y + w3 * endY;
                    lines.add(new float[] {x, y, nextX, nextY});
                    x = nextX;
                    y = nextY;
                }
            } else {
                float nextX = Float.parseFloat(words[i++]), nextY = Float.parseFloat(words[i++]);
                if (!cmd.equals("M")) lines.add(new float[] {x, y, nextX, nextY});
                x = nextX;
                y = nextY;
            }
        }
        return lines;
    }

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

    private static float distance(float[] line, float x, float y) {
        float dx = line[2] - line[0], dy = line[3] - line[1], long2 = dx * dx + dy * dy;
        float t = long2 == 0 ? 0 : Masks.clamp(((x - line[0]) * dx + (y - line[1]) * dy) / long2);
        float awayX = line[0] + t * dx - x, awayY = line[1] + t * dy - y;
        return awayX * awayX + awayY * awayY;
    }
}

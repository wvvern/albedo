// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.internal.draw.Atlas.Spot;
import dev.albedo.settingsui.internal.draw.Letters.Letter;

import java.util.HashMap;
import java.util.Map;

public final class Writer {
    private static final float SPACED = 1.4f;
    public static final float LINE = 19.6f;
    private static final float BASELINE = (SPACED + (float) (Letters.ASCENT - Letters.DESCENT) / Letters.EM) / 2;
    private static final int SHIFTS = 4;
    private static final char CELLS = 0xE100;
    private static final int GAME_LINE = 16, GAME_STEP = 2;

    private final Pen pen;
    private final Map<Long, Letters.Picture> pictures = new HashMap<>();

    Writer(Pen pen) {
        this.pen = pen;
    }

    public static String digits(String text) {
        char[] same = text.toCharArray();
        for (int i = 0; i < same.length; i++) if (same[i] >= '0' && same[i] <= '9') same[i] += Letters.TABULAR - '0';
        return new String(same);
    }

    public static String code(String text) {
        char[] same = text.toCharArray();
        for (int i = 0; i < same.length; i++) if (same[i] < 128 && Character.digit(same[i], 16) >= 0) same[i] += CELLS;
        return new String(same);
    }

    private static boolean isCell(char c) { return c >= CELLS && c < CELLS + 128; }

    private static Letter find(Letters letters, char c) { return letters.get(isCell(c) ? c - CELLS : c); }

    void forget() { pictures.clear(); }

    public float width(String text, Weight weight) { return run(text, weight, 0, 0, 0, false) / pen.scale; }

    public void write(String text, Weight weight, float x, float y, int argb) {
        run(text, weight, x * pen.scale, (int) Math.floor((y + BASELINE * weight.size) * pen.scale), pen.color(argb), true);
    }

    private float run(String text, Weight weight, float x, int baseline, int argb, boolean draw) {
        Letters letters = Letters.of(weight.font);
        float unit = weight.size * pen.scale / Letters.EM, at = x;
        Letter before = null;
        for (int i = 0; i < text.length();) {
            char c = text.charAt(i);
            Letter letter = find(letters, c);
            if (letter == null) {
                int end = foreign(text, i, letters);
                at += game(text.substring(i, end), weight, Math.round(at), baseline, argb, draw);
                before = null;
                i = end;
                continue;
            }
            boolean isCell = isCell(c);
            float around = isCell ? (letters.cell - letter.advance) * unit / 2 : 0;
            if (before != null && !isCell) at += letters.distance(before, letter) * unit;
            if (draw) letter(letter, weight, isCell ? c - CELLS : c, at + around, baseline, argb);
            at += letter.advance * unit + 2 * around;
            before = isCell ? null : letter;
            i++;
        }
        return at - x;
    }

    private static int foreign(String text, int from, Letters letters) {
        int end = from;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (find(letters, c) == null) end = i + 1;
            else if (c != ' ') break;
        }
        return end;
    }

    private float game(String text, Weight weight, int x, int baseline, int argb, boolean draw) {
        int size = Math.max(1, Math.round(weight.size * pen.scale / GAME_LINE)) * GAME_STEP;
        if (draw) pen.sheet.gameText(text, false, x, baseline - 7 * size, size, argb);
        return pen.surface.textWidth(text) * size;
    }

    private void letter(Letter letter, Weight weight, int code, float x, int baseline, int argb) {
        if (letter.isEmpty()) return;
        int quarters = Math.round(x * SHIFTS), shift = Math.floorMod(quarters, SHIFTS);
        long key = Images.key(Images.LETTER, weight.ordinal(), shift, code);
        Letters.Picture picture = pictures.computeIfAbsent(key, unknown -> Letters.draw(letter, weight.size * pen.scale, (float) shift / SHIFTS));
        Spot spot = pen.images.spot(key, picture.width, picture.height, () -> picture.mask);
        pen.images.part(pen.sheet, spot, Math.floorDiv(quarters, SHIFTS) + picture.x, baseline + picture.y, argb);
    }
}

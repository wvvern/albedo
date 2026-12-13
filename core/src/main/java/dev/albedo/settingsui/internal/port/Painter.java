// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Image;

import java.text.Bidi;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Turns what a page draws into rectangles of one texture after the other, in real pixels, and clips them itself. It keeps them, so a frame
 * in which nothing changed only sends them again.
 */
public final class Painter implements Canvas {
    private static final int NUMBERS = 8, EDGES = 4;
    private static final String CODES = "0123456789abcdef", PICTURE = "image/";
    private static final char SECTION = '\u00a7';

    private static final class Part {
        String texture;
        float[] at;
        int[] argb;
        int count;
        // The game's text: its place, its color and its clip.
        String text;
        boolean unifont, shadow;
        int[] place;
    }

    private final List<Part> parts = new ArrayList<>();
    /** The textures that the game has, and those of the pictures that are drawn now. */
    private final Map<String, Long> uploaded = new HashMap<>();
    private final Set<String> pictures = new HashSet<>();
    private Surface surface;
    private int scale;
    private Letters letters;
    private String lettersTexture;

    private String texture;
    private float[] at = new float[NUMBERS * 1024];
    private int[] argb = new int[1024];
    private int count;

    private int[] clips = new int[EDGES * 8];
    private int clip;
    private float originX, originY;
    private ToIntFunction<Role> colors;

    /** Forgets what was drawn and starts again. pixels: real ones for each unit. theme: its colors. */
    public void begin(Surface to, int pixels, ToIntFunction<Role> theme) {
        surface = to;
        colors = theme;
        if (letters == null || scale != pixels) {
            scale = pixels;
            int fine = Letters.fineFor(scale);
            if (letters == null || letters.fine != fine) letters = new Letters(fine);
            lettersTexture = "letters" + fine;
            if (uploaded.put(lettersTexture, 0L) == null) surface.upload(lettersTexture, Letters.WIDTH, letters.height, letters.argb);
        }
        parts.clear();
        pictures.clear();
        texture = lettersTexture;
        count = 0;
        clip = 0;
        originX = originY = 0;
        clips[0] = clips[1] = 0;
        clips[2] = surface.width();
        clips[3] = surface.height();
    }

    public void end() {
        flush();
        freeOthers();
    }

    /** The menu closes: nothing is drawn any more. */
    public void clear() {
        parts.clear();
        pictures.clear();
        freeOthers();
    }

    /** Most pictures belong to one page or are out of view after scrolling. */
    private void freeOthers() {
        for (String name : new ArrayList<>(uploaded.keySet())) {
            if (!name.startsWith(PICTURE) || pictures.contains(name)) continue;
            uploaded.remove(name);
            surface.free(name);
        }
    }

    /** Shows what was drawn between begin and end. */
    public void show(Surface to) {
        for (Part part : parts) {
            int[] p = part.place;
            if (part.text == null) to.quads(part.texture, part.at, part.argb, part.count);
            else to.text(part.text, part.unifont, part.shadow, p[0], p[1], scale, p[2], p[3], p[4], p[5], p[6]);
        }
    }

    /** The picture of a page, which nobody sees outside of its box. Gives back the clip also when it throws. */
    public void draw(Drawing drawing, float x, float y, float w, float h) {
        int before = clip;
        clip(x, y, x + w, y + h);
        originX = x;
        originY = y;
        try {
            drawing.draw(this, w, h);
        } finally {
            originX = originY = 0;
            clip = before;
        }
    }

    @Override public int scale() { return scale; }

    @Override public int color(Role role) { return colors.applyAsInt(role); }

    @Override public float thin() { return Math.max(1, scale / 2) / (float) scale; }

    @Override
    public void fill(float x0, float y0, float x1, float y1, int argb) {
        // The first pixels of the texture are white.
        float u = 1f / Letters.WIDTH, v = 1f / letters.height;
        use(lettersTexture);
        quad(pixelX(x0), pixelY(y0), pixelX(x1), pixelY(y1), u, v, u, v, argb);
    }

    @Override
    public void image(String id, Image image, float x, float y, float w, float h) { image(id, image, x, y, w, h, -1); }

    public void image(String id, Image image, float x, float y, float w, float h, int argb) {
        String name = PICTURE + id;
        pictures.add(name);
        Long shown = uploaded.get(name);
        if (shown == null || shown != image.serial) {
            surface.upload(name, image.width, image.height, image.argb());
            uploaded.put(name, image.serial);
        }
        use(name);
        quad(pixelX(x), pixelY(y), pixelX(x + w), pixelY(y + h), 0, 0, 1, 1, argb);
    }

    /** Inside the clip around it. Each clip needs its unclip. */
    public void clip(float x0, float y0, float x1, float y1) {
        int from = clip;
        clip += EDGES;
        if (clip == clips.length) clips = Arrays.copyOf(clips, clips.length * 2);
        clips[clip] = Math.max(clips[from], pixelX(x0));
        clips[clip + 1] = Math.max(clips[from + 1], pixelY(y0));
        clips[clip + 2] = Math.min(clips[from + 2], pixelX(x1));
        clips[clip + 3] = Math.min(clips[from + 3], pixelY(y1));
    }

    public void unclip() {
        clip -= EDGES;
    }

    /** The menu's own letters. Capitals start at y, the baseline is y + 7, the line is 9 high. Color codes of the game, bold and reset apply. */
    public void text(String text, float x, float y, int argb) {
        run(text, pixelX(x), pixelY(y), argb, true);
    }

    public float textWidth(String text) {
        return run(text, 0, 0, 0, false);
    }

    @Override
    public void gameText(String text, float x, float y, int argb, boolean shadow) {
        game(text, false, shadow, pixelX(x), pixelY(y), argb);
    }

    @Override
    public float gameTextWidth(String text) {
        return surface.textWidth(text, false);
    }

    // The one way through a text, for its width and for its letters, so both always agree. Gives the width in units.
    private int run(String text, int x, int y, int argb, boolean draw) {
        if (!readsFromRight(text)) return run(text, 0, text.length(), x, y, argb, draw);
        Bidi order = new Bidi(text, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT);
        Integer[] parts = new Integer[order.getRunCount()];
        byte[] levels = new byte[parts.length];
        for (int i = 0; i < parts.length; i++) {
            parts[i] = i;
            levels[i] = (byte) order.getRunLevel(i);
        }
        Bidi.reorderVisually(levels, 0, parts, 0, parts.length);
        int pen = 0;
        for (int part : parts) {
            int from = order.getRunStart(part), to = order.getRunLimit(part), at = x + pen * scale;
            pen += order.getRunLevel(part) % 2 == 0 ? run(text, from, to, at, y, argb, draw) : foreign(text, from, to, false, at, y, argb, draw);
        }
        return pen;
    }

    private int run(String text, int start, int end, int x, int y, int argb, boolean draw) {
        int color = argb, pen = 0;
        boolean bold = false;
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);
            if (c == SECTION && i + 1 < end) {
                char code = Character.toLowerCase(text.charAt(++i));
                int known = CODES.indexOf(code);
                if (known >= 0) color = argb & 0xFF000000 | colorOf(known);
                else if (code == 'r') color = argb;
                if (known >= 0 || code == 'r') bold = false;
                else if (code == 'l') bold = true;
                continue;
            }
            Letters.Glyph glyph = letters.glyph(c);
            if (glyph == Letters.FOREIGN) {
                int next = i + 1;
                while (next < end && letters.glyph(text.charAt(next)) == Letters.FOREIGN) next++;
                pen += foreign(text, i, next, bold, x + pen * scale, y, color, draw);
                i = next - 1;
                continue;
            }
            if (draw) {
                letter(glyph, x + pen * scale, y, color, 0, 0);
                // An accent gets half of the weight, or the two dots of an umlaut would touch.
                if (bold) letter(glyph, x + pen * scale, y, color, scale, scale / 2);
            }
            pen += glyph.advance + (bold ? 1 : 0);
        }
        return pen;
    }

    private int foreign(String text, int from, int to, boolean bold, int x, int y, int argb, boolean draw) {
        String part = text.substring(from, to);
        if (bold) part = SECTION + "l" + part;
        if (draw) game(part, true, false, x, y, argb);
        return surface.textWidth(part, true);
    }

    // Hebrew and Arabic. The game joins and turns their letters.
    private static boolean readsFromRight(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u0590' && c <= '\u08ff' || c >= '\ufb1d' && c <= '\ufefc') return true;
        }
        return false;
    }

    private static int colorOf(int code) {
        int light = (code >> 3) * 0x55;
        int red = (code >> 2 & 1) * 0xAA + light + (code == 6 ? 0x55 : 0), green = (code >> 1 & 1) * 0xAA + light, blue = (code & 1) * 0xAA + light;
        return red << 16 | green << 8 | blue;
    }

    private void letter(Letters.Glyph first, int x, int y, int argb, int moved, int accentMoved) {
        int size = scale / letters.fine;
        float u = 1f / Letters.WIDTH, v = 1f / letters.height;
        use(lettersTexture);
        for (Letters.Glyph g = first; g != null; g = g.next) {
            if (g.h == 0) continue;
            int left = x + g.dx * size + (g == first ? moved : accentMoved), top = y + g.dy * size;
            quad(left, top, left + g.w * size, top + g.h * size, g.u * u, g.v * v, (g.u + g.w) * u, (g.v + g.h) * v, argb);
        }
    }

    private void game(String text, boolean unifont, boolean shadow, int x, int y, int argb) {
        if (x >= clips[clip + 2] || y >= clips[clip + 3] || y + 2 * 9 * scale <= clips[clip + 1]) return;
        flush();
        Part part = new Part();
        part.text = text;
        part.unifont = unifont;
        part.shadow = shadow;
        part.place = new int[] {x, y, argb, clips[clip], clips[clip + 1], clips[clip + 2], clips[clip + 3]};
        parts.add(part);
    }

    private int pixelX(float x) { return pixel((originX + x) * scale); }

    private int pixelY(float y) { return pixel((originY + y) * scale); }

    /** The middle between two pixels goes to the next one, also when adding up thin lines ended a little before it. Else parts have gaps. */
    private static int pixel(float at) { return Math.round(at + 0.01f); }

    private void use(String next) {
        if (next.equals(texture)) return;
        flush();
        texture = next;
    }

    private void flush() {
        if (count > 0) {
            Part part = new Part();
            part.texture = texture;
            part.at = Arrays.copyOf(at, count * NUMBERS);
            part.argb = Arrays.copyOf(argb, count);
            part.count = count;
            parts.add(part);
        }
        count = 0;
    }

    private void quad(int x0, int y0, int x1, int y1, float u0, float v0, float u1, float v1, int color) {
        int left = Math.max(x0, clips[clip]), top = Math.max(y0, clips[clip + 1]);
        int right = Math.min(x1, clips[clip + 2]), bottom = Math.min(y1, clips[clip + 3]);
        if (left >= right || top >= bottom || color >>> 24 == 0) return;
        if (count == argb.length) {
            argb = Arrays.copyOf(argb, count * 2);
            at = Arrays.copyOf(at, count * 2 * NUMBERS);
        }
        float perX = (u1 - u0) / (x1 - x0), perY = (v1 - v0) / (y1 - y0);
        int i = count * NUMBERS;
        at[i] = left;
        at[i + 1] = top;
        at[i + 2] = right;
        at[i + 3] = bottom;
        at[i + 4] = u0 + (left - x0) * perX;
        at[i + 5] = v0 + (top - y0) * perY;
        at[i + 6] = u0 + (right - x0) * perX;
        at[i + 7] = v0 + (bottom - y0) * perY;
        argb[count++] = color;
    }
}

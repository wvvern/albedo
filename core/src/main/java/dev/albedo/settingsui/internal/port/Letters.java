// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The letters of the menu, cut for one number of pixels for each unit, and the texture that holds them. */
final class Letters {
    static final int WIDTH = 1024;
    private static final int LINE_ROWS = 9, CHARS = 0x2800;
    private static final String DOTTED = "ij", DOTLESS = "\u0131\u0237";
    // Vietnamese: at the right shoulder of the letter.
    private static final char HORN = '\u031b';
    // A letter that the menu has not.
    static final Glyph FOREIGN = new Glyph(0);

    static final class Glyph {
        // In units, with the empty column after the letter.
        final int advance;
        // The rectangle in the texture, and its place from the top left corner of the letter, in texture pixels.
        int u, v, w, h, dx, dy;
        // An accent.
        Glyph next;

        Glyph(int advance) {
            this.advance = advance;
        }

        Glyph at(int x, int y, Glyph then) {
            Glyph moved = new Glyph(advance);
            moved.u = u;
            moved.v = v;
            moved.w = w;
            moved.h = h;
            moved.dx = x;
            moved.dy = y;
            moved.next = then;
            return moved;
        }
    }

    // Texture pixels for each unit.
    final int fine;
    int height;
    int[] argb = new int[0];
    private final Glyph[] glyphs = new Glyph[CHARS];
    private int penX = 2, penY;

    // Twice as fine at even scales. An odd scale has no half units, so there a letter has every real pixel.
    static int fineFor(int scale) {
        return scale % 2 == 0 ? 2 : scale;
    }

    Letters(int fine) {
        this.fine = fine;
        List<String[]> aliases = new ArrayList<>();
        for (String line : lines()) {
            String[] words = line.split(" ");
            if (words[1].startsWith("=")) {
                aliases.add(words);
                continue;
            }
            boolean byHand = fine == 2 && words.length > 3;
            String[] rows = words[2].split("/");
            boolean[][] pixels = byHand ? pixels(words[3].split("/")) : Cut.finer(pixels(rows), fine, words[1]);
            glyphs[letter(words[0])] = place(pixels, pixels(rows)[0].length + 1);
        }
        for (String[] words : aliases) glyphs[letter(words[0])] = glyphs[letter(words[1].substring(1))];
        glyphs[' '] = new Glyph(4);
        glyphs['\u00a0'] = glyphs[' '];
        for (int y = 0; y < 2; y++) argb[y * WIDTH] = argb[y * WIDTH + 1] = -1;
    }

    Glyph glyph(char c) {
        if (c >= CHARS) return FOREIGN;
        Glyph known = glyphs[c];
        if (known == null) glyphs[c] = known = withAccents(Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD));
        return known;
    }

    private Glyph withAccents(String parts) {
        if (parts.length() < 2) return FOREIGN;
        Glyph base = glyph(parts.charAt(0)), accents = null;
        int dotted = DOTTED.indexOf(parts.charAt(0));
        boolean above = false;
        int top = base.dy;
        for (int i = 1; i < parts.length(); i++) {
            Glyph mark = glyph(parts.charAt(i));
            if (base == FOREIGN || mark == FOREIGN) return FOREIGN;
            int letterWidth = (base.advance - 1) * fine, x = (letterWidth - mark.w) / 2;
            if (parts.charAt(i) == HORN) {
                accents = mark.at(letterWidth - fine, base.dy - fine, accents);
                continue;
            }
            boolean below = mark.dy >= LINE_ROWS / 2 * fine;
            if (!below) {
                if (!above && dotted >= 0) base = glyph(DOTLESS.charAt(dotted));
                top = (above ? top : base.dy) - fine - mark.h;
                above = true;
            }
            accents = mark.at(x, below ? mark.dy : top, accents);
        }
        return base.at(base.dx, base.dy, accents);
    }

    private Glyph place(boolean[][] pixels, int advance) {
        int first = 0, last = pixels.length, w = pixels[0].length;
        while (first < last && empty(pixels[first])) first++;
        while (last > first && empty(pixels[last - 1])) last--;
        int shelf = (LINE_ROWS + 1) * fine;
        if (penX + w + 1 > WIDTH) {
            penX = 0;
            penY += shelf;
        }
        if (penY + shelf > height) {
            height = penY + shelf;
            argb = Arrays.copyOf(argb, WIDTH * height);
        }
        Glyph glyph = new Glyph(advance);
        glyph.u = penX;
        glyph.v = penY;
        glyph.w = w;
        glyph.h = last - first;
        glyph.dy = first;
        for (int y = 0; y < glyph.h; y++) {
            for (int x = 0; x < w; x++) if (pixels[first + y][x]) argb[(penY + y) * WIDTH + penX + x] = -1;
        }
        penX += w + 1;
        return glyph;
    }

    private static boolean empty(boolean[] row) {
        for (boolean pixel : row) if (pixel) return false;
        return true;
    }

    private static char letter(String word) {
        return word.length() > 1 ? (char) Integer.parseInt(word.substring(2), 16) : word.charAt(0);
    }

    private static boolean[][] pixels(String[] rows) {
        int width = 0;
        for (String row : rows) width = Math.max(width, row.length());
        boolean[][] pixels = new boolean[rows.length][width];
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) pixels[y][x] = rows[y].charAt(x) == '#';
        }
        return pixels;
    }

    private static List<String> lines() {
        List<String> lines = new ArrayList<>();
        try (InputStream in = Letters.class.getResourceAsStream("letters.txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) lines.add(line);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return lines;
    }
}

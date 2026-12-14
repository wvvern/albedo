// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.zip.GZIPInputStream;

/**
 * The outlines of the font of the menu in one weight. tools/bake.py writes them, so the menu needs no font of the system, and the letters look
 * the same on every computer.
 */
final class Letters {
    static final int EM = 1000, ASCENT = 1005, DESCENT = 295;
    /** Digits of one width stand from here on. */
    static final int TABULAR = 0xE000;
    private static final int END = 0, LINE = 1, START = 4;
    private static final Letters[] ALL = load();

    static final class Letter {
        int advance;
        /** Its row and its column in the table of distances. */
        private int row, column;
        /** For each step its kind and then its places, in units of the font, up from the baseline. */
        private short[] steps;
        private int left = Integer.MAX_VALUE, top = Integer.MIN_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MAX_VALUE;

        boolean isEmpty() { return right < left; }

        private void read(DataInputStream in) throws IOException {
            short[] all = new short[16];
            int count = 0;
            for (int kind = in.readByte(); kind != END; kind = in.readByte()) {
                if (count + 5 > all.length) all = java.util.Arrays.copyOf(all, all.length * 2);
                all[count++] = (short) kind;
                for (int points = kind == LINE || kind == (LINE | START) ? 1 : 2; points > 0; points--) {
                    short x = in.readShort(), y = in.readShort();
                    all[count++] = x;
                    all[count++] = y;
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.max(top, y);
                    bottom = Math.min(bottom, y);
                }
            }
            steps = java.util.Arrays.copyOf(all, count);
        }
    }

    /** A letter at one size. x, y: from the start of the letter on the baseline to its upper left pixel. */
    static final class Picture {
        final int x, y, width, height;
        final int[] mask;

        private Picture(int x, int y, int width, int height, int[] mask) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.mask = mask;
        }
    }

    private final Letter[] letters = new Letter[0x10000];
    private short[][] distances;
    /** As wide as the widest digit of a color code, A to F too. */
    final int cell;

    /** weight: 0 for text, 1 for buttons, 2 for the name of the page. */
    static Letters of(int weight) { return ALL[weight]; }

    private static Letters[] load() {
        try (InputStream file = Letters.class.getResourceAsStream("letters.bin"); DataInputStream in = new DataInputStream(new GZIPInputStream(file,
            1 << 16))) {
            Letters[] all = new Letters[in.readByte()];
            for (int i = 0; i < all.length; i++) all[i] = new Letters(in);
            return all;
        } catch (IOException broken) {
            throw new UncheckedIOException(broken);
        }
    }

    private Letters(DataInputStream in) throws IOException {
        Letter[] inOrder = new Letter[in.readUnsignedShort()];
        for (int i = 0; i < inOrder.length; i++) {
            Letter letter = inOrder[i] = letters[in.readUnsignedShort()] = new Letter();
            letter.advance = in.readUnsignedShort();
            letter.read(in);
        }
        distances = new short[in.readUnsignedShort()][in.readUnsignedShort()];
        for (Letter letter : inOrder) letter.row = in.readUnsignedByte();
        for (Letter letter : inOrder) letter.column = in.readUnsignedByte();
        for (short[] row : distances) for (int i = 0; i < row.length; i++) row[i] = in.readShort();
        int widest = 0;
        for (char digit : "0123456789ABCDEF".toCharArray()) widest = Math.max(widest, letters[digit].advance);
        cell = widest;
    }

    /** Null for one that the font does not have. */
    Letter get(int code) { return code < letters.length ? letters[code] : null; }

    /** How much nearer or farther the second one stands. */
    int distance(Letter first, Letter second) { return distances[first.row][second.column]; }

    /** size: pixels for each em. shift: how far right of a whole pixel it starts. */
    static Picture draw(Letter letter, float size, float shift) {
        float unit = size / EM;
        int x = (int) Math.floor(letter.left * unit + shift), y = (int) Math.floor(-letter.top * unit);
        int width = (int) Math.ceil(letter.right * unit + shift) - x + 1, height = (int) Math.ceil(-letter.bottom * unit) - y;
        Raster raster = new Raster(width, height);
        short[] s = letter.steps;
        float dx = shift - x;
        for (int i = 0; i < s.length;) {
            int kind = s[i];
            float px = s[i + 1] * unit + dx, py = -s[i + 2] * unit - y;
            i += 3;
            if (kind == LINE) raster.line(px, py);
            else if (kind == (LINE | START)) raster.move(px, py);
            else {
                raster.curve(px, py, s[i] * unit + dx, -s[i + 1] * unit - y);
                i += 2;
            }
        }
        return new Picture(x, y, width, height, raster.mask());
    }
}

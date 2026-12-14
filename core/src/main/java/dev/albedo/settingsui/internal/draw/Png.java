// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.api.Image;

import java.io.ByteArrayOutputStream;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** Reads a PNG file. Java's own reader belongs to its desktop part, which does not get along with the window of the game everywhere. */
public final class Png {
    private static final int HEADER = 0x49484452, PALETTE = 0x504C5445, CLEAR = 0x74524E53, DATA = 0x49444154, END = 0x49454E44;
    private static final int GRAY = 0, RGB = 2, INDEXED = 3, GRAY_ALPHA = 4, RGBA = 6, MOST = 4096;
    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private final ByteArrayOutputStream packed = new ByteArrayOutputStream();
    private int width, height, type;
    /** Of each number. */
    private int bits;
    /** Red, green and blue of each color, and their opacity, which can be shorter. */
    private byte[] palette = {}, clear = {};

    private Png() {}

    /** Throws IllegalArgumentException for what is no PNG file, or one that is made to show a coarse picture first. */
    public static Image read(byte[] file) {
        try {
            Png png = new Png();
            png.parts(ByteBuffer.wrap(file));
            return png.image();
        } catch (DataFormatException | IndexOutOfBoundsException | BufferUnderflowException broken) {
            throw new IllegalArgumentException("broken PNG file", broken);
        }
    }

    private void parts(ByteBuffer file) {
        for (byte each : SIGNATURE) if (file.get() != each) throw new IllegalArgumentException("no PNG file");
        while (true) {
            int length = file.getInt(), part = file.getInt();
            if (length < 0 || length > file.remaining()) throw new IllegalArgumentException("broken PNG file");
            byte[] bytes = new byte[length];
            file.get(bytes);
            file.getInt();
            if (part == HEADER) header(ByteBuffer.wrap(bytes));
            else if (part == PALETTE) palette = bytes;
            else if (part == CLEAR && type == INDEXED) clear = bytes;
            else if (part == DATA) packed.write(bytes, 0, length);
            else if (part == END) return;
        }
    }

    private void header(ByteBuffer header) {
        width = header.getInt();
        height = header.getInt();
        bits = header.get();
        type = header.get();
        boolean isInterlaced = header.get(header.limit() - 1) != 0;
        if (width <= 0 || height <= 0 || width > MOST || height > MOST) throw new IllegalArgumentException(width + " x " + height + " pixels");
        if (isInterlaced) throw new IllegalArgumentException("an interlaced PNG file");
        if (Integer.bitCount(bits) != 1 || bits > 16) throw new IllegalArgumentException("broken PNG file");
    }

    private int channels() {
        switch (type) {
            case GRAY:
            case INDEXED:
                return 1;
            case GRAY_ALPHA:
                return 2;
            case RGB:
                return 3;
            case RGBA:
                return 4;
            default:
                throw new IllegalArgumentException("a PNG file of another kind: " + type);
        }
    }

    private Image image() throws DataFormatException {
        int channels = channels(), line = (width * channels * bits + 7) / 8, back = Math.max(1, channels * bits / 8);
        byte[] rows = unpacked((line + 1) * height), row = new byte[line], before = new byte[line];
        int[] argb = new int[width * height];
        for (int y = 0; y < height; y++) {
            int from = y * (line + 1);
            for (int i = 0; i < line; i++) {
                int left = i < back ? 0 : row[i - back] & 255, up = before[i] & 255, corner = i < back ? 0 : before[i - back] & 255;
                row[i] = (byte) (rows[from + 1 + i] + guess(rows[from], left, up, corner));
            }
            for (int x = 0; x < width; x++) argb[y * width + x] = pixel(row, x * channels);
            byte[] old = before;
            before = row;
            row = old;
        }
        return new Image(width, height, argb);
    }

    private byte[] unpacked(int size) throws DataFormatException {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(packed.toByteArray());
            byte[] all = new byte[size];
            int done = 0;
            while (done < size) {
                int more = inflater.inflate(all, done, size - done);
                if (more == 0) throw new DataFormatException("too short");
                done += more;
            }
            return all;
        } finally {
            inflater.end();
        }
    }

    /** What the filter of a row expects at a place, from its neighbors. */
    private static int guess(int filter, int left, int up, int corner) {
        switch (filter) {
            case 0:
                return 0;
            case 1:
                return left;
            case 2:
                return up;
            case 3:
                return (left + up) / 2;
            case 4:
                int sum = left + up - corner, a = Math.abs(sum - left), b = Math.abs(sum - up), c = Math.abs(sum - corner);
                return a <= b && a <= c ? left : b <= c ? up : corner;
            default:
                throw new IllegalArgumentException("broken PNG file");
        }
    }

    /** The number at a place, or its upper 8 bits. */
    private int number(byte[] row, int index) {
        if (bits >= 8) return row[index * bits / 8] & 255;
        int at = index * bits;
        return (row[at / 8] & 255) >> 8 - bits - at % 8 & (1 << bits) - 1;
    }

    private int pixel(byte[] row, int at) {
        switch (type) {
            case GRAY:
                int gray = bits < 8 ? number(row, at) * 255 / ((1 << bits) - 1) : number(row, at);
                return argb(255, gray, gray, gray);
            case GRAY_ALPHA:
                return argb(number(row, at + 1), number(row, at), number(row, at), number(row, at));
            case INDEXED:
                int index = number(row, at);
                return argb(index < clear.length ? clear[index] : 255, palette[3 * index], palette[3 * index + 1], palette[3 * index + 2]);
            case RGB:
                return argb(255, number(row, at), number(row, at + 1), number(row, at + 2));
            default:
                return argb(number(row, at + 3), number(row, at), number(row, at + 1), number(row, at + 2));
        }
    }

    private static int argb(int alpha, int red, int green, int blue) {
        return (alpha & 255) << 24 | (red & 255) << 16 | (green & 255) << 8 | blue & 255;
    }
}

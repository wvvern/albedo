// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.internal.port.Surface;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** One texture for letters, icons, corners and small pictures, so that nearly all of the menu goes to the game at once. */
final class Atlas {
    static final String TEXTURE = "parts";
    private static final int FIRST = 1024, LARGEST = 4096;

    /** Where a part is. */
    static final class Spot {
        final int x, y, width, height;

        Spot(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    /** Four pixels that are white, for plain rectangles: their middle has no other color near it. */
    static final Spot WHITE = new Spot(0, 0, 2, 2);

    private final Map<Long, Spot> spots = new HashMap<>();
    private int size;
    private int[] pixels;
    /** The row of parts that is filled now. */
    private int rowX, rowY, rowHeight;
    private int left, top, right, bottom;
    private boolean isFull;

    Atlas() {
        start(FIRST);
    }

    int size() { return size; }

    private void start(int pixelsWide) {
        size = pixelsWide;
        pixels = new int[size * size];
        spots.clear();
        rowX = WHITE.width + 1;
        rowY = 0;
        rowHeight = WHITE.height;
        isFull = false;
        for (int y = 0; y < WHITE.height; y++) for (int x = 0; x < WHITE.width; x++) pixels[y * size + x] = -1;
        left = top = 0;
        right = WHITE.width;
        bottom = WHITE.height;
    }

    /** Null when it has no room left. */
    Spot get(long key, int width, int height, Supplier<int[]> draw) {
        Spot known = spots.get(key);
        if (known != null) return known;
        if (rowX + width > size) {
            rowY += rowHeight + 1;
            rowX = rowHeight = 0;
        }
        if (width > size || rowY + height > size) {
            isFull = true;
            return null;
        }
        Spot spot = new Spot(rowX, rowY, width, height);
        int[] from = draw.get();
        for (int y = 0; y < height; y++) System.arraycopy(from, y * width, pixels, (rowY + y) * size + rowX, width);
        left = Math.min(left, rowX);
        top = Math.min(top, rowY);
        right = Math.max(right, rowX + width);
        bottom = Math.max(bottom, rowY + height);
        rowX += width + 1;
        rowHeight = Math.max(rowHeight, height);
        spots.put(key, spot);
        return spot;
    }

    void send(Surface surface) {
        if (left < right) surface.upload(TEXTURE, size, size, pixels, left, top, right, bottom);
        left = top = size;
        right = bottom = 0;
    }

    /** Something had no room, so all must be drawn again after grow. */
    boolean isFull() { return isFull; }

    /** Empty and larger. */
    void grow() { start(Math.min(LARGEST, size * 2)); }
}

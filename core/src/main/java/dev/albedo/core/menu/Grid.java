package dev.albedo.core.menu;

/** Where the textures of a preview stand: each pixel of them has a whole number of real pixels, and the last row is centered. */
final class Grid {
    /** In units of the menu. */
    private static final int GAP = 14, SIDE = 24, TOP = 16, HIGH = 180, MOST_ROWS = 5, LARGEST = 10;

    /** How many real pixels a pixel of a texture has. */
    final int step;
    final int columns, shown;
    private final int width, tileW, tileH, gap, rows, top;

    /** @param tileH the height of a texture, which is 16 wide */
    Grid(int count, int tileH, int width, int height, float scale) {
        int rowsNow = 1, best = 0, across = Math.round(SIDE * scale), down = Math.round(TOP * scale);
        gap = Math.round(GAP * scale);
        boolean high = height > HIGH * scale;
        if (high) {
            for (int n = 1; n <= MOST_ROWS && n <= count; n++) {
                int in = (count + n - 1) / n;
                int fits = Math.min(Math.min(fits(height - down, n, tileH), (width - across - (in - 1) * gap) / (in * 16)), (int) (LARGEST * scale));
                if (fits <= best) continue;
                best = fits;
                rowsNow = n;
            }
        } else {
            rowsNow = tileH == 16 && fits(height - down, 2, tileH) > 2 ? 2 : 1;
            best = fits(height - down, rowsNow, tileH);
        }
        step = Math.max(1, best);
        tileW = 16 * step;
        this.tileH = tileH * step;
        this.width = width;
        int across1 = Math.max(1, (width - across + gap) / (tileW + gap));
        columns = high ? Math.min(across1, (count + rowsNow - 1) / rowsNow) : across1;
        shown = Math.min(count, columns * rowsNow);
        rows = shown == 0 ? 0 : (shown + columns - 1) / columns;
        top = Math.round((height - rows * this.tileH - Math.max(0, rows - 1) * (gap / 2f)) / 2);
    }

    /** The largest step for so many rows. */
    private int fits(int height, int rows, int tile) { return (height - (rows - 1) * gap / 2) / (tile * rows); }

    int x(int i) {
        int row = i / columns, in = row < rows - 1 ? columns : shown - row * columns;
        return (width - in * tileW - (in - 1) * gap) / 2 + i % columns * (tileW + gap);
    }

    int y(int i) { return top + i / columns * (tileH + gap / 2); }

    int tileWidth() { return tileW; }

    int tileHeight() { return tileH; }
}

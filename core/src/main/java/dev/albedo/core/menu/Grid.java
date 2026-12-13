package dev.albedo.core.menu;

/** Where the textures of a preview stand: each pixel of them has a whole number of real pixels, and the last row is centered. */
final class Grid {
    /** In units of the menu. */
    private static final int GAP = 14, SIDE = 24, TOP = 16, HIGH = 180, LARGEST = 10;
    private static final int TILE = 16, MOST_ROWS = 5;

    /** How many real pixels a pixel of a texture has. */
    final int step;
    final int columns, shown;
    private final int width, tileWidth, tileHeight, gap, rows, top;

    /**
     * A high preview shows all textures as large as it can, a low one fills its rows with as many as fit.
     *
     * @param tile the height of a texture, which is 16 wide
     */
    Grid(int count, int tile, int width, int height, float scale) {
        this.width = width;
        gap = Math.round(GAP * scale);
        int across = width - Math.round(SIDE * scale), down = height - Math.round(TOP * scale);
        boolean high = height > HIGH * scale;
        int lines = 1, best = 0;
        if (high) {
            for (int n = 1; n <= MOST_ROWS && n <= count; n++) {
                int in = lines(count, n), fits = Math.min(stepFor(down, n, tile), (across - (in - 1) * gap) / (in * TILE));
                fits = Math.min(fits, (int) (LARGEST * scale));
                if (fits <= best) continue;
                best = fits;
                lines = n;
            }
        } else {
            lines = tile == TILE && stepFor(down, 2, tile) > 2 ? 2 : 1;
            best = stepFor(down, lines, tile);
        }
        step = Math.max(1, best);
        tileWidth = TILE * step;
        tileHeight = tile * step;
        int fit = Math.max(1, (across + gap) / (tileWidth + gap));
        columns = high ? Math.max(1, Math.min(fit, lines(count, lines))) : fit;
        shown = Math.min(count, columns * lines);
        rows = lines(shown, columns);
        top = Math.round((height - rows * tileHeight - Math.max(0, rows - 1) * (gap / 2f)) / 2);
    }

    /** How many lines of so many it takes for all. */
    private static int lines(int count, int in) { return (count + in - 1) / in; }

    /** The largest step for so many rows. */
    private int stepFor(int height, int rows, int tile) { return (height - (rows - 1) * gap / 2) / (tile * rows); }

    int x(int i) {
        int row = i / columns, in = row < rows - 1 ? columns : shown - row * columns;
        return (width - in * tileWidth - (in - 1) * gap) / 2 + i % columns * (tileWidth + gap);
    }

    int y(int i) { return top + i / columns * (tileHeight + gap / 2); }
}

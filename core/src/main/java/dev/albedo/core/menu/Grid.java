package dev.albedo.core.menu;

final class Grid {
    private static final int GAP = 14, SIDE = 24, TOP = 16, TALL_TOP = 12, HIGH = 180, LARGEST = 10;
    private static final int TILE = 16, MOST_ROWS = 5, LEAST_STEP = 3;

    final int step;
    final int columns, shown;
    private final int width, tileWidth, tileHeight, gap, rows, top;

    Grid(int count, int tile, int width, int height, float scale) {
        this.width = width;
        gap = Math.round(GAP * scale);
        boolean high = height > HIGH * scale, tall = tile > TILE;
        int across = width - Math.round(SIDE * scale), down = height - Math.round((tall ? TALL_TOP : TOP) * scale);
        int maxRows = high ? MOST_ROWS : tall ? 1 : 2;
        int maxStep = (int) (LARGEST * scale);
        int lines = 1, best = 0;
        for (int n = 1; n <= maxRows && n <= Math.max(1, count); n++) {
            int in = Math.max(1, lines(count, n));
            int fits = Math.min(Math.min(stepFor(down, n, tile), (across - (in - 1) * gap) / (in * TILE)), maxStep);
            if (fits > best) {
                best = fits;
                lines = n;
            }
        }
        int full = high ? LEAST_STEP : tall ? stepFor(down, 1, tile) : Math.max(stepFor(down, 2, tile), LEAST_STEP);
        boolean cut = best < Math.min(full, maxStep);
        if (cut) {
            lines = maxRows;
            while (lines > 1 && stepFor(down, lines, tile) < LEAST_STEP) lines--;
            int rowStep = stepFor(down, lines, tile);
            best = high ? Math.min(LEAST_STEP, rowStep) : rowStep;
        }
        step = Math.max(1, best);
        tileWidth = TILE * step;
        tileHeight = tile * step;
        int fit = Math.max(1, (across + gap) / (tileWidth + gap));
        columns = cut ? fit : Math.max(1, Math.min(fit, lines(count, lines)));
        shown = Math.min(count, columns * lines);
        rows = lines(shown, columns);
        top = Math.round((height - rows * tileHeight - Math.max(0, rows - 1) * (gap / 2f)) / 2);
    }

    private static int lines(int count, int in) { return (count + in - 1) / in; }

    private int stepFor(int height, int rows, int tile) { return (height - (rows - 1) * gap / 2) / (tile * rows); }

    int x(int i) {
        int row = i / columns, in = row < rows - 1 ? columns : shown - row * columns;
        return (width - in * tileWidth - (in - 1) * gap) / 2 + i % columns * (tileWidth + gap);
    }

    int y(int i) { return top + i / columns * (tileHeight + gap / 2); }
}

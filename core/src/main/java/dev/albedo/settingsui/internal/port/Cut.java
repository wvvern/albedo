// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

/** Scale2x for any whole factor: where two sides of a pixel meet in a step, its corner is filled or cut off, so stairs become curves. */
final class Cut {
    private Cut() {}

    // sharp: "S" keeps every corner of the letter, "L" those of its left stem, "-" none.
    static boolean[][] finer(boolean[][] from, int n, String sharp) {
        int h = from.length, w = from[0].length;
        boolean[][] out = new boolean[h * n][w * n];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean keep = from[y][x] && (sharp.equals("S") || sharp.equals("L") && x == 0);
                for (int j = 0; j < n; j++) {
                    for (int i = 0; i < n; i++) out[y * n + j][x * n + i] = keep ? from[y][x] : pixel(from, x, y, i, j, n);
                }
            }
        }
        return out;
    }

    private static boolean pixel(boolean[][] from, int x, int y, int i, int j, int n) {
        boolean self = at(from, x, y), up = at(from, x, y - 1), down = at(from, x, y + 1), left = at(from, x - 1, y), right = at(from, x + 1, y);
        if (up == down || left == right) return self;
        int sideX = 2 * i < n ? -1 : 1, sideY = 2 * j < n ? -1 : 1;
        boolean horizontal = sideX < 0 ? left : right, vertical = sideY < 0 ? up : down;
        int fromCorner = (sideX < 0 ? i : n - 1 - i) + (sideY < 0 ? j : n - 1 - j);
        if (horizontal != vertical || fromCorner >= n / 2) return self;
        // A stem that meets a bar keeps its right angle.
        if (!self && horizontal && at(from, x + sideX, y + sideY)) return false;
        return horizontal;
    }

    private static boolean at(boolean[][] from, int x, int y) {
        return y >= 0 && y < from.length && x >= 0 && x < from[0].length && from[y][x];
    }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

final class Sizes {
    private static final float WIDTH = 1300, HEIGHT = 860, MOST = 5;
    private static final int COMPACT_WIDTH = 700, COMPACT_HEIGHT = 540, TINY_WIDTH = 560;
    static final float CONTROL = 32, FIELD = 34, ICON = 16, SMALL_BUTTON = 30, GAP = 12, NEAR = 8, SCROLL_BAR = 8;
    static final float TILE = 38, TILE_GAP = 6;

    final float scale;
    final float width, height, x, y, w, h;
    final boolean compact, narrow, tiny;
    final float bar, foot, side, place, placeGap, row, padding, top, bottom, left;

    private final int realWidth, realHeight;

    Sizes(int realWidth, int realHeight, float home) {
        this.realWidth = realWidth;
        this.realHeight = realHeight;
        scale = Math.max(1, Math.min(MOST, Math.min(realHeight / HEIGHT, realWidth / WIDTH)));
        width = realWidth / scale;
        height = realHeight / scale;
        narrow = width <= COMPACT_WIDTH;
        tiny = width <= TINY_WIDTH;
        compact = narrow || height <= COMPACT_HEIGHT;
        boolean isHome = home > 0;
        float margin = tiny ? 8 : compact ? 10 : 16;
        w = Math.min(isHome ? 560 : 900, width - 2 * margin);
        bar = compact ? 46 : 52;
        foot = isHome ? bar : 0;
        h = Math.min(isHome ? home + bar + foot + 2 : 620, height - 2 * margin);
        x = (width - w) / 2;
        y = (height - h) / 2;
        side = isHome || tiny ? 0 : compact ? 150 : 188;
        place = compact ? 32 : 34;
        placeGap = compact ? 3 : 4;
        row = compact ? 42 : 46;
        padding = isHome ? (compact ? 14 : 16) : compact ? 14 : 20;
        top = isHome ? padding : 12;
        bottom = isHome ? padding : compact ? 14 : 20;
        left = compact ? 180 : 210;
    }

    boolean isFor(int windowWidth, int windowHeight) { return realWidth == windowWidth && realHeight == windowHeight; }

    float innerX() { return x + 1; }

    float innerW() { return w - 2; }

    float pageX() { return innerX() + side; }

    float pageY() { return y + 1 + bar; }

    float pageW() { return innerW() - side; }

    float pageH() { return h - 2 - bar - foot; }
}

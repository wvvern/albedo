// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

/** Every length of the menu that depends on the window of the game, in units. */
final class Sizes {
    /** The window for which one unit is one real pixel. It grows with a larger one, and never shrinks. */
    private static final float WIDTH = 1300, HEIGHT = 860, MOST = 5;
    private static final int COMPACT_WIDTH = 700, COMPACT_HEIGHT = 540, TINY_WIDTH = 560;
    static final float CONTROL = 32, FIELD = 34, ICON = 16, SMALL_BUTTON = 30, GAP = 12, NEAR = 8, SCROLL_BAR = 8, TILE = 38, TILE_GAP = 6;
    static final float ROUND = 6, ROUND_CARD = 8, ROUND_POPUP = 10, ROUND_WINDOW = 12;

    /** Real pixels for each unit. */
    final float scale;
    /** The window of the game, and the menu in it. */
    final float width, height, x, y, w, h;
    /** Less room, a window of less than 700, and one without a list at the side. */
    final boolean compact, narrow, tiny;
    final float bar, foot, side, place, placeGap, row, padding, top, bottom, left;

    private final int realWidth, realHeight;

    /** home: the height of the first page, or 0 for the menu of a mod. */
    Sizes(int realWidth, int realHeight, float home) {
        this.realWidth = realWidth;
        this.realHeight = realHeight;
        scale = Math.max(1, Math.min(MOST, Math.min(realHeight / HEIGHT, realWidth / WIDTH)));
        width = realWidth / scale;
        height = realHeight / scale;
        narrow = width <= COMPACT_WIDTH;
        tiny = width <= TINY_WIDTH;
        compact = narrow || height <= COMPACT_HEIGHT;
        float margin = tiny ? 8 : compact ? 10 : 16;
        w = Math.min(home > 0 ? 560 : 900, width - 2 * margin);
        bar = compact ? 46 : 52;
        foot = home > 0 ? bar : 0;
        h = Math.min(home > 0 ? home + bar + foot + 2 : 620, height - 2 * margin);
        x = (width - w) / 2;
        y = (height - h) / 2;
        side = home > 0 || tiny ? 0 : compact ? 150 : 188;
        place = compact ? 32 : 34;
        placeGap = compact ? 3 : 4;
        row = compact ? 42 : 46;
        padding = home > 0 ? (compact ? 14 : 16) : compact ? 14 : 20;
        top = home > 0 ? padding : 12;
        bottom = home > 0 ? padding : compact ? 14 : 20;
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

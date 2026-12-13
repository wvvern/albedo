// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

/** All sizes of one window, in GUI units. */
final class Sizes {
    private static final int MAX_WIDTH = 760, MAX_HEIGHT = 460;
    /** The height of a control. */
    static final int CONTROL = 14;

    final float width, height, left, top, right, bottom;
    /** The smallest window, and one in which rows stand closer. */
    final boolean tiny, low, big, tall;
    final float side, x, body, head, foot = 22, gap, section, name;

    private Sizes(float width, float height, float side, float body, float x, float name, float gap, float section, boolean big) {
        this.width = width;
        this.height = height;
        float inset = width < 440 || height < 260 ? 4 : 8, w = Math.min(width - 2 * inset, MAX_WIDTH), h = Math.min(height - 2 * inset, MAX_HEIGHT);
        left = (float) Math.floor((width - w) / 2);
        top = (float) Math.floor((height - h) / 2);
        right = left + w;
        bottom = top + h;
        tiny = w < 330;
        low = h < 240;
        tall = h >= 420;
        this.big = big;
        head = big ? 24 : 20;
        this.side = side;
        this.body = body;
        this.x = x;
        this.name = name;
        this.gap = gap;
        this.section = section;
    }

    /** longNames: the side list has names from outside, such as those of fonts. */
    static Sizes of(float width, float height, boolean longNames) {
        Sizes window = new Sizes(width, height, 0, 0, 0, 0, 0, 0, false);
        float w = window.right - window.left;
        boolean tiny = window.tiny, big = w >= 700, close = tiny || window.low;
        float side = (tiny ? 80 : w < 440 ? 90 : big ? 128 : 100) + (longNames ? tiny ? 26 : 20 : 0), pad = tiny ? 9 : 14;
        float body = w - side - pad - (tiny ? 9 : 12);
        return new Sizes(width, height, side, body, window.left + side + pad, tiny ? 86 : big ? 124 : 102, close ? 5 : big ? 8 : 6,
            close ? 10 : big ? 18 : 13, big);
    }

    /** The home page has no side list, and its rows stand in the middle. */
    static Sizes ofHome(float width, float height, float most) {
        Sizes window = new Sizes(width, height, 0, 0, 0, 0, 0, 0, false);
        float w = window.right - window.left, body = Math.min(w - 28, most);
        return new Sizes(width, height, 0, body, window.left + (float) Math.floor((w - body) / 2), 70, window.low ? 5 : 6, 13, false);
    }

    float menuWidth() { return right - left; }

    float menuHeight() { return bottom - top; }
}

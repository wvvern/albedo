// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import java.util.function.IntConsumer;

/** A part that takes the mouse or the keyboard, as it was drawn. */
final class Hit {
    interface Point {
        void at(float x, float y);
    }

    final String id;
    final float x, y, w, h;
    /** The part of it that shows, from left to right and from top to bottom. */
    private final float left, top, right, bottom;
    /** Null for one that does nothing. */
    Point click, drag;
    Runnable release;
    /** A click that counts when the button is free again, if the mouse stayed in place and nothing scrolled. */
    Runnable tap;
    /** A step with the arrow keys, 1 or -1. */
    IntConsumer step;
    /** The arrow keys go from one to the next of the same group, and choose it at once except in a menu. */
    String group;
    /** What a press on the right button, or the key Delete, opens. Null for nothing. */
    Runnable more;
    boolean hasFocus = true, isField;
    /** It moves when the page scrolls. */
    boolean scrolls;
    /** How far that ring goes beyond it. */
    float ringX = 3, ringY = 3;
    /** What the narrator says. */
    String spoken = "";

    Hit(String id, float x, float y, float w, float h, float[] area) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        left = Math.max(x, area[0]);
        top = Math.max(y, area[1]);
        right = Math.min(x + w, area[2]);
        bottom = Math.min(y + h, area[3]);
    }

    boolean has(float px, float py) { return px >= left && py >= top && px < right && py < bottom; }

    boolean isSeen() { return left < right && top < bottom; }

    void click() { click.at(x + w / 2, y + h / 2); }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import java.util.function.IntConsumer;

final class Hit {
    interface Point {
        void at(float x, float y);
    }

    final String id;
    final float x, y, w, h;
    private final float left, top, right, bottom;
    Point click, drag;
    Runnable release;
    Runnable tap;
    IntConsumer step;
    String group;
    Runnable more;
    boolean hasFocus = true, isField;
    boolean scrolls;
    float ringX = 3, ringY = 3;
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

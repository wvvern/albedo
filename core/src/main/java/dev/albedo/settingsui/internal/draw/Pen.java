// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.internal.port.Surface;

/** What everything that draws has in common: where it goes, and how units become real pixels. */
final class Pen {
    final Sheet sheet = new Sheet();
    Images images;
    Surface surface;
    /** Real pixels for each unit. */
    float scale;
    float opacity = 1;

    int pixel(float unit) { return Math.round(unit * scale); }

    /**
     * The size of one pixel of the menu in real pixels: about two units, and always whole. Every line is as thick, and every corner is made of
     * them. Nothing else says how large they are.
     */
    int step() { return Math.round(2 * scale); }

    int color(int argb) { return opacity == 1 ? argb : Math.round((argb >>> 24) * opacity) << 24 | argb & 0xFFFFFF; }
}

// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.internal.port.Surface;

final class Pen {
    final Sheet sheet = new Sheet();
    Images images;
    Surface surface;
    float scale;
    float opacity = 1;

    int pixel(float unit) { return Math.round(unit * scale); }

    int step() { return Math.round(2 * scale); }

    int color(int argb) { return opacity == 1 ? argb : Math.round((argb >>> 24) * opacity) << 24 | argb & 0xFFFFFF; }
}

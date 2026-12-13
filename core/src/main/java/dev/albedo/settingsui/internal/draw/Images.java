// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.internal.draw.Atlas.Spot;
import dev.albedo.settingsui.internal.port.Surface;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** Puts parts on a sheet: those of the atlas, and large pictures of the mods, each of which is a texture of its own. */
final class Images {
    /** What each number in the first bits of a key stands for. */
    static final long IMAGE = 0, LETTER = 1, ICON = 2, CORNER = 3, BORDER = 4, UPPER = 5, SIDES = 6, SHADOW = 7, RAMP = 8, SQUARES = 9;
    private static final int KIND = 56, SMALL = 64;

    private final Map<Long, String> textures = new HashMap<>();
    private final Set<Long> used = new HashSet<>();
    private final Atlas atlas;
    private Surface surface;

    Images(int size) {
        atlas = new Atlas(size);
    }

    void use(Surface to) { surface = to; }

    static long key(long kind, long a, long b, long c) { return kind << KIND | a << 36 | b << 16 | c; }

    Spot spot(long key, int width, int height, Supplier<int[]> draw) { return atlas.get(key, width, height, draw); }

    void fill(Sheet sheet, int x0, int y0, int x1, int y1, int argb) {
        float middle = 1f / atlas.size();
        sheet.quad(Atlas.TEXTURE, x0, y0, x1, y1, middle, middle, middle, middle, argb);
    }

    /** across, down: turn the part around. */
    void part(Sheet sheet, Spot spot, int x0, int y0, int x1, int y1, boolean across, boolean down, int argb) {
        if (spot == null) return;
        float unit = 1f / atlas.size(), u0 = spot.x * unit, v0 = spot.y * unit, u1 = (spot.x + spot.width) * unit, v1 = (spot.y + spot.height) * unit;
        sheet.quad(Atlas.TEXTURE, x0, y0, x1, y1, across ? u1 : u0, down ? v1 : v0, across ? u0 : u1, down ? v0 : v1, argb);
    }

    void part(Sheet sheet, Spot spot, int x, int y, int argb) {
        if (spot != null) part(sheet, spot, x, y, x + spot.width, y + spot.height, false, false, argb);
    }

    void draw(Sheet sheet, Image image, int x0, int y0, int x1, int y1, int argb) {
        if (sheet.isHidden(x0, y0, x1, y1)) return;
        if (image.width <= SMALL && image.height <= SMALL) {
            part(sheet, spot(key(IMAGE, 0, 0, 0) | image.serial, image.width, image.height, image::argb), x0, y0, x1, y1, false, false, argb);
            return;
        }
        used.add(image.serial);
        String texture = textures.computeIfAbsent(image.serial, serial -> {
            String name = "image" + serial;
            surface.upload(name, image.width, image.height, image.argb(), 0, 0, image.width, image.height);
            return name;
        });
        sheet.quad(texture, x0, y0, x1, y1, 0, 0, 1, 1, argb);
    }

    /** Sends what is new to the game. */
    void send() { atlas.send(surface); }

    boolean isFull() { return atlas.isFull(); }

    void grow() { atlas.grow(); }

    /** Frees the pictures that nobody drew since the last call. */
    void freeOthers() {
        for (Iterator<Map.Entry<Long, String>> all = textures.entrySet().iterator(); all.hasNext();) {
            Map.Entry<Long, String> each = all.next();
            if (used.contains(each.getKey())) continue;
            surface.free(each.getValue());
            all.remove();
        }
        used.clear();
    }

    void freeAll() {
        used.clear();
        freeOthers();
        surface.free(Atlas.TEXTURE);
    }
}

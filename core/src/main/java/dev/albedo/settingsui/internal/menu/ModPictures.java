// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.internal.draw.Png;
import dev.albedo.settingsui.internal.meet.Meeting;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** The real icons of the mods, each at the size at which it is drawn. */
final class ModPictures {
    private static final class Picture {
        /** Null for a mod without one. */
        final Image whole;
        int size;
        Image drawn;

        Picture(Image whole) {
            this.whole = whole;
        }
    }

    private final Map<String, Picture> all = new HashMap<>();
    private final BiConsumer<String, Throwable> log;

    ModPictures(BiConsumer<String, Throwable> log) {
        this.log = log;
    }

    /** size: of its longer side, in real pixels. Null when the mod has none. */
    Image of(Meeting.Mod mod, int size) {
        Picture picture = all.computeIfAbsent(mod.id, id -> new Picture(read(mod)));
        if (picture.whole != null && picture.size != size) {
            picture.size = size;
            picture.drawn = scaled(picture.whole, size);
        }
        return picture.drawn;
    }

    private Image read(Meeting.Mod mod) {
        byte[] file = mod.picture();
        if (file == null) return null;
        try {
            return Png.read(file);
        } catch (IllegalArgumentException broken) {
            log.accept("Cannot read the icon of " + mod.id, broken);
            return null;
        }
    }

    /** Each pixel is the mean of all that it covers, so that thin lines stay. */
    private static Image scaled(Image whole, int size) {
        int width = whole.width, height = whole.height, longer = Math.max(width, height);
        int w = Math.max(1, Math.round((float) width * size / longer)), h = Math.max(1, Math.round((float) height * size / longer));
        int[] from = whole.argb(), argb = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                argb[y * w + x] = mean(from, width, (float) x * width / w, (float) (x + 1) * width / w, (float) y * height / h,
                    (float) (y + 1) * height / h);
            }
        }
        return new Image(w, h, argb);
    }

    private static int mean(int[] from, int width, float left, float right, float top, float bottom) {
        float alpha = 0, red = 0, green = 0, blue = 0, area = 0;
        for (int y = (int) top; y < bottom && y * width < from.length; y++) {
            for (int x = (int) left; x < right && x < width; x++) {
                float part = (Math.min(x + 1, right) - Math.max(x, left)) * (Math.min(y + 1, bottom) - Math.max(y, top));
                int argb = from[y * width + x];
                float covered = part * (argb >>> 24);
                area += part;
                alpha += covered;
                red += covered * (argb >> 16 & 255);
                green += covered * (argb >> 8 & 255);
                blue += covered * (argb & 255);
            }
        }
        if (alpha <= 0) return 0;
        return Math.round(alpha / area) << 24 | Math.round(red / alpha) << 16 | Math.round(green / alpha) << 8 | Math.round(blue / alpha);
    }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.internal.port.Surface;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

public final class Painter {
    private final Pen pen = new Pen();
    private static final float DEVIATION = 24;
    private boolean isGlass;
    private final Deque<int[]> clips = new ArrayDeque<>();
    private final Deque<Float> fades = new ArrayDeque<>();
    public final Shapes shapes = new Shapes(pen);
    public final Writer writer = new Writer(pen);

    public boolean blur(Surface surface, float scale, boolean fades) {
        boolean was = isGlass;
        isGlass = surface.blur(DEVIATION * scale, fades);
        return was != isGlass;
    }

    public boolean isGlass() { return isGlass; }

    public void begin(Surface surface, float scale) {
        if (scale != pen.scale) forget();
        pen.scale = scale;
        pen.opacity = 1;
        pen.surface = surface;
        if (pen.images == null) pen.images = new Images();
        pen.images.use(surface);
        clips.clear();
        fades.clear();
        pen.sheet.start(surface.width(), surface.height());
    }

    public boolean end() {
        boolean fits = !pen.images.isFull();
        if (!fits) pen.images.grow();
        pen.images.send();
        pen.images.freeOthers();
        return fits;
    }

    public boolean isFull() { return pen.images != null && pen.images.isFull(); }

    public void show(Surface surface) {
        pen.surface = surface;
        pen.images.use(surface);
        pen.sheet.send(surface);
    }

    public void clear() {
        forget();
        if (isGlass) pen.surface.free(Surface.GAME);
        isGlass = false;
    }

    private void forget() {
        if (pen.images != null) pen.images.freeAll();
        pen.images = null;
        writer.forget();
        pen.sheet.start(0, 0);
    }

    public float scale() { return pen.scale; }

    public float pixel() { return pen.step() / pen.scale; }

    public float pixels(float length) { return Math.max(1, Math.round(length / pixel())) * pixel(); }

    public void fade(float part) {
        fades.push(pen.opacity);
        pen.opacity *= part;
    }

    public void unfade() { pen.opacity = fades.pop(); }

    public void clip(float x, float y, float width, float height) {
        clips.push(pen.sheet.clip());
        pen.sheet.clip(pen.pixel(x), pen.pixel(y), pen.pixel(x + width), pen.pixel(y + height));
    }

    public void unclip() { pen.sheet.clip(clips.pop()); }

    public void fill(float x, float y, float width, float height, int argb) {
        pen.images.fill(pen.sheet, pen.pixel(x), pen.pixel(y), pen.pixel(x + width), pen.pixel(y + height), pen.color(argb));
    }

    public void line(float x, float y, float width, int argb) {
        int top = pen.pixel(y);
        pen.images.fill(pen.sheet, pen.pixel(x), top, pen.pixel(x + width), top + pen.step(), pen.color(argb));
    }

    public void upright(float x, float y, float height, int argb) {
        int left = pen.pixel(x);
        pen.images.fill(pen.sheet, left, pen.pixel(y), left + pen.step(), pen.pixel(y + height), pen.color(argb));
    }

    public void cursor(float x, float y, float height, int argb) {
        int left = pen.pixel(x);
        pen.images.fill(pen.sheet, left, pen.pixel(y), left + Math.max(1, (int) pen.scale), pen.pixel(y + height), pen.color(argb));
    }

    public void frame(float x, float y, float width, float height, int argb) {
        float thin = pixel();
        line(x, y, width, argb);
        line(x, y + height - thin, width, argb);
        upright(x, y + thin, height - 2 * thin, argb);
        upright(x + width - thin, y + thin, height - 2 * thin, argb);
    }

    public void icon(Icon icon, float x, float y, float size, int argb) {
        float pixels = size * pen.scale;
        int wide = (int) Math.ceil(pixels);
        Atlas.Spot spot = pen.images.spot(Images.key(Images.ICON, icon.ordinal(), Math.round(pixels * 16), 0), wide, wide, () -> Icons.draw(icon,
            pixels));
        pen.images.part(pen.sheet, spot, pen.pixel(x), pen.pixel(y), pen.color(argb));
    }

    public void image(Image image, float x, float y, float width, float height, int argb) {
        pen.images.draw(pen.sheet, image, pen.pixel(x), pen.pixel(y), pen.pixel(x + width), pen.pixel(y + height), pen.color(argb));
    }

    public void image(Image image, float x, float y, int argb) {
        int left = pen.pixel(x), top = pen.pixel(y);
        pen.images.draw(pen.sheet, image, left, top, left + image.width, top + image.height, pen.color(argb));
    }

    public void draw(Drawing drawing, float x, float y, float width, float height) {
        clip(x, y, width, height);
        try {
            draw(drawing, pen.sheet, pen.pixel(x), pen.pixel(y), pen.pixel(x + width), pen.pixel(y + height));
        } finally {
            unclip();
        }
    }

    public void moving(Drawing drawing, float x, float y, float width, float height, Consumer<Throwable> failed) {
        clip(x, y, width, height);
        int[] clip = pen.sheet.clip();
        unclip();
        int left = pen.pixel(x), top = pen.pixel(y), right = pen.pixel(x + width), bottom = pen.pixel(y + height);
        Sheet sheet = new Sheet();
        pen.sheet.add(() -> {
            sheet.start(0, 0);
            sheet.clip(clip);
            try {
                draw(drawing, sheet, left, top, right, bottom);
            } catch (Exception | LinkageError problem) {
                failed.accept(problem);
            }
            pen.images.send();
        }, sheet);
    }

    private void draw(Drawing drawing, Sheet sheet, int left, int top, int right, int bottom) {
        drawing.draw(new Picture(sheet, pen.images, pen, writer, left, top), right - left, bottom - top);
    }
}

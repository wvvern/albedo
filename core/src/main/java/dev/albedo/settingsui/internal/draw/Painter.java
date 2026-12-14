// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.internal.port.Surface;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

/**
 * Draws the menu. Places are units, and each edge goes to the nearest real pixel, so that neighbors never overlap or leave a gap. It keeps what
 * was drawn: a frame in which nothing changed only sends it again.
 */
public final class Painter {
    private final Pen pen = new Pen();
    private static final float DEVIATION = 24;
    private boolean isGlass;
    private final Deque<int[]> clips = new ArrayDeque<>();
    private final Deque<Float> fades = new ArrayDeque<>();
    public final Shapes shapes = new Shapes(pen);
    public final Writer writer = new Writer(pen);

    /** For each frame, before anything else: the game behind the menu, blurred. Returns true when all must be drawn again. fades: for veil. */
    public boolean blur(Surface surface, float scale, boolean fades) {
        boolean was = isGlass;
        isGlass = surface.blur(DEVIATION * scale, fades);
        return was != isGlass;
    }

    /** Whether shapes.glass shows the game. */
    public boolean isGlass() { return isGlass; }

    /** Forgets what was drawn and starts again. scale: real pixels for each unit. */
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

    /** Returns false when it must be drawn again, because there was no room for all letters and pictures. */
    public boolean end() {
        boolean fits = !pen.images.isFull();
        if (!fits) pen.images.grow();
        pen.images.send();
        pen.images.freeOthers();
        return fits;
    }

    /** A picture that moves found no room: time to draw all again. */
    public boolean isFull() { return pen.images != null && pen.images.isFull(); }

    /** Shows what was drawn between begin and end. */
    public void show(Surface surface) {
        pen.surface = surface;
        pen.images.use(surface);
        pen.sheet.send(surface);
    }

    /**
     * The game as it is, over all that was shown, so that the menu is one picture and its parts do not show through each other. part: from 0 to 1,
     * how much of the menu it hides. Nothing where the game cannot be blurred.
     */
    public void veil(Surface surface, float part) {
        int argb = Math.round(255 * part) << 24 | 0xFFFFFF;
        if (isGlass) surface.quads(Surface.SHARP, new float[] {0, 0, surface.width(), surface.height(), 0, 0, 1, 1}, new int[] {argb}, 1);
    }

    /** The menu closes: nothing is drawn any more. */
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

    /** One pixel of the menu, which is also the thickness of every line, in units. */
    public float pixel() { return pen.step() / pen.scale; }

    /** The whole number of them that is closest to a length, in units. */
    public float pixels(float length) { return Math.max(1, Math.round(length / pixel())) * pixel(); }

    /** For all that comes next: weaker by this part, 1 as it is. Each needs its unfade. */
    public void fade(float part) {
        fades.push(pen.opacity);
        pen.opacity *= part;
    }

    public void unfade() { pen.opacity = fades.pop(); }

    /** Inside of the clip that there is. Each needs its unclip. */
    public void clip(float x, float y, float w, float h) {
        clips.push(pen.sheet.clip());
        pen.sheet.clip(pen.pixel(x), pen.pixel(y), pen.pixel(x + w), pen.pixel(y + h));
    }

    public void unclip() { pen.sheet.clip(clips.pop()); }

    public void fill(float x, float y, float w, float h, int argb) {
        pen.images.fill(pen.sheet, pen.pixel(x), pen.pixel(y), pen.pixel(x + w), pen.pixel(y + h), pen.color(argb));
    }

    /** Below a place. */
    public void line(float x, float y, float w, int argb) {
        int top = pen.pixel(y);
        pen.images.fill(pen.sheet, pen.pixel(x), top, pen.pixel(x + w), top + pen.step(), pen.color(argb));
    }

    /** The same to the right of a place. */
    public void upright(float x, float y, float h, int argb) {
        int left = pen.pixel(x);
        pen.images.fill(pen.sheet, left, pen.pixel(y), left + pen.step(), pen.pixel(y + h), pen.color(argb));
    }

    /** Where the next letter goes. It belongs to the letters, so it is as thin as they are. */
    public void cursor(float x, float y, float h, int argb) {
        int left = pen.pixel(x);
        pen.images.fill(pen.sheet, left, pen.pixel(y), left + Math.max(1, (int) pen.scale), pen.pixel(y + h), pen.color(argb));
    }

    /** Inside of a rectangle. */
    public void frame(float x, float y, float w, float h, int argb) {
        float thin = pixel();
        line(x, y, w, argb);
        line(x, y + h - thin, w, argb);
        upright(x, y + thin, h - 2 * thin, argb);
        upright(x + w - thin, y + thin, h - 2 * thin, argb);
    }

    public void icon(Icon icon, float x, float y, float size, int argb) {
        float pixels = size * pen.scale;
        int wide = (int) Math.ceil(pixels);
        Atlas.Spot spot = pen.images.spot(Images.key(Images.ICON, icon.ordinal(), Math.round(pixels * 16), 0), wide, wide, () -> Icons.draw(icon,
            pixels));
        pen.images.part(pen.sheet, spot, pen.pixel(x), pen.pixel(y), pen.color(argb));
    }

    public void image(Image image, float x, float y, float w, float h, int argb) {
        pen.images.draw(pen.sheet, image, pen.pixel(x), pen.pixel(y), pen.pixel(x + w), pen.pixel(y + h), pen.color(argb));
    }

    /** One pixel of it for each real pixel. */
    public void image(Image image, float x, float y, int argb) {
        int left = pen.pixel(x), top = pen.pixel(y);
        pen.images.draw(pen.sheet, image, left, top, left + image.width, top + image.height, pen.color(argb));
    }

    /** A picture of a mod, which nobody sees outside of its box. Gives back the clip also when it throws. */
    public void draw(Drawing drawing, float x, float y, float w, float h) {
        clip(x, y, w, h);
        try {
            draw(drawing, pen.sheet, pen.pixel(x), pen.pixel(y), pen.pixel(x + w), pen.pixel(y + h));
        } finally {
            unclip();
        }
    }

    /** The same in each frame. failed: gets what it throws. */
    public void moving(Drawing drawing, float x, float y, float w, float h, Consumer<Throwable> failed) {
        clip(x, y, w, h);
        int[] clip = pen.sheet.clip();
        unclip();
        int left = pen.pixel(x), top = pen.pixel(y), right = pen.pixel(x + w), bottom = pen.pixel(y + h);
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
        drawing.draw(new Picture(sheet, pen.images, pen, left, top), right - left, bottom - top);
    }
}

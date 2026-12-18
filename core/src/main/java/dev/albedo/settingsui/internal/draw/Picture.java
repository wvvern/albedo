// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.internal.port.Surface;

/** Where a mod draws, see Drawing. */
final class Picture implements Canvas {
    private final Sheet sheet;
    private final Images images;
    private final Writer writer;
    private final Surface surface;
    private final float scale;
    private final int pixel;
    private final int left, top;

    /** left, top: the real pixel that is (0, 0) for the mod. */
    Picture(Sheet sheet, Images images, Pen pen, Writer writer, int left, int top) {
        this.sheet = sheet;
        this.images = images;
        this.writer = writer;
        surface = pen.surface;
        scale = pen.scale;
        pixel = pen.step();
        this.left = left;
        this.top = top;
    }

    @Override public float scale() { return scale; }

    @Override public int pixel() { return pixel; }

    @Override public void fill(int x, int y, int w, int h, int argb) { images.fill(sheet, left + x, top + y, left + x + w, top + y + h, argb); }

    @Override
    public void image(Image image, int x, int y, int w, int h, int argb) {
        images.draw(sheet, image, left + x, top + y, left + x + w, top + y + h, argb);
    }

    @Override
    public void gameText(String text, int x, int y, int size, int argb, boolean shadow) {
        sheet.gameText(text, shadow, left + x, top + y, size, argb);
    }

    @Override public int gameTextWidth(String text) { return surface.textWidth(text); }

    @Override
    public void text(String text, int x, int y, int argb) {
        if (text == null || text.isEmpty()) return;
        writer.writePixels(sheet, text, Weight.SMALL, left + x, top + y, argb);
    }

    @Override
    public int textWidth(String text) {
        return text == null || text.isEmpty() ? 0 : Math.round(writer.widthPixels(text, Weight.SMALL));
    }
}

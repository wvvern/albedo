// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.internal.draw.Atlas.Spot;
import dev.albedo.settingsui.internal.port.Surface;

/** Boxes, their borders and their shadows. They are made of square pixels, as everything in the game: a corner is a few steps. */
public final class Shapes {
    /** How many pixels each row stays away from the side, from the outermost row to the first that reaches it. */
    public enum Corner {
        WINDOW(4, 2, 1, 1, 0), CARD(2, 1, 0), KEY(1, 0), SHARP(0);

        private final int[] steps;

        Corner(int... steps) {
            this.steps = steps;
        }
    }

    private interface Part {
        void draw(int x0, int y0, int x1, int y1);
    }

    /** A shadow ends after so many times its softness. */
    private static final float REACH = 2.6f;

    private final Pen pen;

    Shapes(Pen pen) {
        this.pen = pen;
    }

    /** A box in real pixels. */
    private final class Box {
        final int left, top, right, bottom, step = pen.step();
        private final int[] steps;

        Box(float x, float y, float w, float h, Corner corner) {
            left = pen.pixel(x);
            top = pen.pixel(y);
            right = pen.pixel(x + w);
            bottom = pen.pixel(y + h);
            steps = corner.steps;
        }

        /** Rows at the top and at the bottom, and all between them. */
        void inside(Part part) {
            int rows = steps.length * step;
            for (int i = 0; i < steps.length; i++) {
                int in = steps[i] * step, down = i * step;
                part.draw(left + in, top + down, right - in, top + down + step);
                part.draw(left + in, bottom - down - step, right - in, bottom - down);
            }
            part.draw(left, top + rows, right, bottom - rows);
        }

        /** What the steps leave free of the four corners. */
        void outside(Part part) {
            for (int i = 0; i < steps.length - 1; i++) {
                int in = steps[i] * step, down = i * step;
                for (int y : new int[] {top + down, bottom - down - step}) {
                    part.draw(left, y, left + in, y + step);
                    part.draw(right - in, y, right, y + step);
                }
            }
        }

        /** One pixel thick: what is open to above, and all the rest. */
        void border(Part above, Part rest) {
            above.draw(left + steps[0] * step, top, right - steps[0] * step, top + step);
            rest.draw(left + steps[0] * step, bottom - step, right - steps[0] * step, bottom);
            for (int i = 1; i < steps.length; i++) {
                int in = steps[i] * step, out = Math.max(in + step, steps[i - 1] * step), down = i * step;
                Part upper = steps[i] < steps[i - 1] ? above : rest;
                upper.draw(left + in, top + down, left + out, top + down + step);
                upper.draw(right - out, top + down, right - in, top + down + step);
                rest.draw(left + in, bottom - down - step, left + out, bottom - down);
                rest.draw(right - out, bottom - down - step, right - in, bottom - down);
            }
            int rows = steps.length * step;
            rest.draw(left, top + rows, left + step, bottom - rows);
            rest.draw(right - step, top + rows, right, bottom - rows);
        }
    }

    private Part fill(int argb) {
        int color = pen.color(argb);
        return (x0, y0, x1, y1) -> pen.images.fill(pen.sheet, x0, y0, x1, y1, color);
    }

    private Part game(String texture, int argb) {
        float w = pen.surface.width(), h = pen.surface.height();
        return (x0, y0, x1, y1) -> pen.sheet.quad(texture, x0, y0, x1, y1, x0 / w, y0 / h, x1 / w, y1 / h, argb);
    }

    public void box(float x, float y, float w, float h, Corner corner, int argb) { new Box(x, y, w, h, corner).inside(fill(argb)); }

    /** Draws something once for each part of the box, cut at it. */
    public void inside(float x, float y, float w, float h, Corner corner, Runnable draw) {
        new Box(x, y, w, h, corner).inside((x0, y0, x1, y1) -> within(x0, y0, x1, y1, draw));
    }

    private void within(int x0, int y0, int x1, int y1, Runnable draw) {
        int[] before = pen.sheet.clip();
        pen.sheet.clip(x0, y0, x1, y1);
        draw.run();
        pen.sheet.clip(before);
    }

    /** What lies outside of the corners of a box gets the color of what is around it. */
    public void cut(float x, float y, float w, float h, Corner corner, int argb) { new Box(x, y, w, h, corner).outside(fill(argb)); }

    /** The game behind the menu, blurred, in this shape. Only where the painter says so. argb: white leaves it as it is. */
    public void glass(float x, float y, float w, float h, Corner corner, int argb) { new Box(x, y, w, h, corner).inside(game(Surface.GAME, argb)); }

    /** The same outside of the corners of a box. */
    public void cutGlass(float x, float y, float w, float h, Corner corner, int argb) {
        new Box(x, y, w, h, corner).outside(game(Surface.GAME, argb));
    }

    /** The game as it is, over a box that fades in. It is one picture then, whose parts do not show through each other. */
    public void veil(float x, float y, float w, float h, Corner corner, int argb) {
        new Box(x, y, w, h, corner).inside(game(Surface.SHARP, argb));
    }

    /** Inside of a box. top: the color of what is open to above. */
    public void border(float x, float y, float w, float h, Corner corner, int argb, int top) {
        new Box(x, y, w, h, corner).border(fill(top), fill(argb));
    }

    /** Every second square, as behind colors that are see-through. side: of a square. */
    public void squares(float x, float y, float w, float h, float side, int argb) {
        int left = pen.pixel(x), top = pen.pixel(y), wide = pen.pixel(x + w) - left, high = pen.pixel(y + h) - top;
        int step = Math.max(1, pen.pixel(side));
        Spot spot = pen.images.spot(Images.key(Images.SQUARES, wide, high, step), wide, high, () -> Masks.of(wide, high, (px, py) ->
            ((int) px / step + (int) py / step) % 2));
        pen.images.part(pen.sheet, spot, left, top, pen.color(argb));
    }

    /**
     * What a box throws on what is around it, and not on what shows through it. round: of its soft corners. down: how much lower it lies. blur: as
     * in CSS. spread: how much larger it is.
     */
    public void shadow(float x, float y, float w, float h, Corner corner, float round, float down, float blur, float spread, int argb) {
        Box box = new Box(x, y, w, h, corner), below = new Box(x - spread, y - spread + down, w + 2 * spread, h + 2 * spread, Corner.SHARP);
        float soft = Math.max(0.5f, blur / 2 * pen.scale), radius = Math.max(0, round + spread) * pen.scale;
        int reach = (int) Math.ceil(soft * REACH), half = Math.min(below.right - below.left, below.bottom - below.top) / 2;
        int size = reach + Math.min(half, (int) Math.ceil(radius) + reach), color = pen.color(argb);
        Spot spot = pen.images.spot(Images.key(Images.SHADOW, Math.round(radius), size, Math.round(soft * 16)), size, size, () ->
            Masks.shadow(radius, soft, reach, size));
        if (spot == null) return;
        int left = below.left - reach, top = below.top - reach, right = below.right + reach, bottom = below.bottom + reach;
        Spot column = new Spot(spot.x + size - 1, spot.y, 1, size), row = new Spot(spot.x, spot.y + size - 1, size, 1);
        Part visible = (x0, y0, x1, y1) -> within(x0, y0, x1, y1, () -> {
            for (int i = 0; i < 4; i++) {
                boolean across = i % 2 == 1, low = i > 1;
                int px = across ? right - size : left, py = low ? bottom - size : top;
                pen.images.part(pen.sheet, spot, px, py, px + size, py + size, across, low, color);
            }
            pen.images.part(pen.sheet, column, left + size, top, right - size, top + size, false, false, color);
            pen.images.part(pen.sheet, column, left + size, bottom - size, right - size, bottom, false, true, color);
            pen.images.part(pen.sheet, row, left, top + size, left + size, bottom - size, false, false, color);
            pen.images.part(pen.sheet, row, right - size, top + size, right, bottom - size, true, false, color);
        });
        visible.draw(left, top, right, box.top);
        visible.draw(left, box.top, box.left, box.bottom);
        visible.draw(box.right, box.top, right, box.bottom);
        visible.draw(left, box.bottom, right, bottom);
        box.outside(visible);
    }

    /** From nothing at the left, or at the top, to the whole color at the other side. */
    public void ramp(float x, float y, float w, float h, boolean across, int argb) {
        int left = pen.pixel(x), top = pen.pixel(y), right = pen.pixel(x + w), bottom = pen.pixel(y + h), length = across ? right - left
            : bottom - top;
        int wide = across ? length : 1, high = across ? 1 : length;
        Spot spot = pen.images.spot(Images.key(Images.RAMP, across ? 1 : 0, length, 0), wide, high, () ->
            Masks.of(wide, high, (px, py) -> (across ? px : py) / length));
        pen.images.part(pen.sheet, spot, left, top, right, bottom, false, false, pen.color(argb));
    }
}

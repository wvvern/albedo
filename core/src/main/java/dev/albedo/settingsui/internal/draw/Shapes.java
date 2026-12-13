// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.draw;

import dev.albedo.settingsui.internal.draw.Atlas.Spot;

/** Boxes with round corners, their borders and their shadows. Only one corner of each size is a picture; the others are the same turned around. */
public final class Shapes {
    /** Round sizes are kept in steps of this part of a pixel. */
    private static final int FINE = 4;
    /** A shadow ends after so many times its softness. */
    private static final float REACH = 2.6f;

    private final Pen pen;

    Shapes(Pen pen) {
        this.pen = pen;
    }

    /** A box in real pixels. */
    private final class Box {
        final int left, top, right, bottom, radius, corner;

        Box(float x, float y, float w, float h, float round) {
            left = pen.pixel(x);
            top = pen.pixel(y);
            right = pen.pixel(x + w);
            bottom = pen.pixel(y + h);
            int small = Math.min(right - left, bottom - top);
            float pixels = Math.min(small / 2f, round * pen.scale);
            radius = Math.round(pixels * FINE);
            corner = Math.min(small / 2, (int) Math.ceil(pixels));
        }

        Spot spot(long kind, int more, Masks.Cover cover) {
            return pen.images.spot(Images.key(kind, radius, corner, more), corner, corner, () -> Masks.of(corner, corner, cover));
        }

        void upper(Spot spot, int argb) {
            part(spot, left, top, false, false, argb);
            part(spot, right - corner, top, true, false, argb);
        }

        void lower(Spot spot, int argb) {
            part(spot, left, bottom - corner, false, true, argb);
            part(spot, right - corner, bottom - corner, true, true, argb);
        }

        private void part(Spot spot, int x, int y, boolean across, boolean down, int argb) {
            pen.images.part(pen.sheet, spot, x, y, x + corner, y + corner, across, down, argb);
        }
    }

    private void fill(int x0, int y0, int x1, int y1, int argb) { pen.images.fill(pen.sheet, x0, y0, x1, y1, argb); }

    public void round(float x, float y, float w, float h, float radius, int argb) {
        Box box = new Box(x, y, w, h, radius);
        int color = pen.color(argb), c = box.corner;
        Spot corner = box.spot(Images.CORNER, 0, Masks.corner((float) box.radius / FINE));
        box.upper(corner, color);
        box.lower(corner, color);
        fill(box.left + c, box.top, box.right - c, box.top + c, color);
        fill(box.left, box.top + c, box.right, box.bottom - c, color);
        fill(box.left + c, box.bottom - c, box.right - c, box.bottom, color);
    }

    /** What lies outside of the round corners of a box gets the color of what is around it. */
    public void cut(float x, float y, float w, float h, float radius, int argb) {
        Box box = new Box(x, y, w, h, radius);
        Masks.Cover corner = Masks.corner((float) box.radius / FINE);
        Spot outside = box.spot(Images.CORNER, 1, (px, py) -> 1 - Masks.clamp(corner.at(px, py)));
        box.upper(outside, pen.color(argb));
        box.lower(outside, pen.color(argb));
    }

    /** Every second square of a round box, as behind colors that are see-through. side: of a square. */
    public void squares(float x, float y, float w, float h, float radius, float side, int argb) {
        Box box = new Box(x, y, w, h, radius);
        int wide = box.right - box.left, high = box.bottom - box.top, step = Math.max(1, pen.pixel(side));
        Masks.Cover corner = Masks.corner((float) box.radius / FINE);
        Spot spot = pen.images.spot(Images.key(Images.SQUARES, wide, high, box.radius << 6 | step), wide, high, () -> Masks.of(wide, high, (px, py) ->
            ((int) px / step + (int) py / step) % 2 == 0 ? 0 : Masks.clamp(corner.at(Math.min(px, wide - px), Math.min(py, high - py)))));
        pen.images.part(pen.sheet, spot, box.left, box.top, pen.color(argb));
    }

    /** A border inside of a round box. thick: real pixels. top: the color of the upper side, which turns into the other over the corners. */
    public void border(float x, float y, float w, float h, float radius, int thick, int argb, int top) {
        Box box = new Box(x, y, w, h, radius);
        float round = (float) box.radius / FINE;
        Masks.Cover border = Masks.border(round, thick);
        int sides = pen.color(argb), above = pen.color(top), c = box.corner;
        box.upper(box.spot(Images.UPPER, thick, (px, py) -> border.at(px, py) * Masks.upper(round, px, py)), above);
        box.upper(box.spot(Images.SIDES, thick, (px, py) -> border.at(px, py) * (1 - Masks.upper(round, px, py))), sides);
        box.lower(box.spot(Images.BORDER, thick, border), sides);
        fill(box.left + c, box.top, box.right - c, box.top + thick, above);
        fill(box.left + c, box.bottom - thick, box.right - c, box.bottom, sides);
        fill(box.left, box.top + c, box.left + thick, box.bottom - c, sides);
        fill(box.right - thick, box.top + c, box.right, box.bottom - c, sides);
    }

    /** What a round box throws on what is around it. down: how much lower it lies. blur: as in CSS. spread: how much larger it is. */
    public void shadow(float x, float y, float w, float h, float radius, float down, float blur, float spread, int argb) {
        Box box = new Box(x - spread, y - spread + down, w + 2 * spread, h + 2 * spread, Math.max(0, radius + spread));
        float soft = Math.max(0.5f, blur / 2 * pen.scale), round = (float) box.radius / FINE;
        int reach = (int) Math.ceil(soft * REACH), half = Math.min(box.right - box.left, box.bottom - box.top) / 2;
        int size = reach + Math.min(half, box.corner + reach), color = pen.color(argb);
        Images images = pen.images;
        Spot spot = images.spot(Images.key(Images.SHADOW, box.radius, size, Math.round(soft * 16)), size, size, () ->
            Masks.shadow(round, soft, reach, size));
        if (spot == null) return;
        int left = box.left - reach, top = box.top - reach, right = box.right + reach, bottom = box.bottom + reach;
        for (int i = 0; i < 4; i++) {
            boolean across = i % 2 == 1, low = i > 1;
            int x0 = across ? right - size : left, y0 = low ? bottom - size : top;
            images.part(pen.sheet, spot, x0, y0, x0 + size, y0 + size, across, low, color);
        }
        Spot column = new Spot(spot.x + size - 1, spot.y, 1, size), row = new Spot(spot.x, spot.y + size - 1, size, 1);
        images.part(pen.sheet, column, left + size, top, right - size, top + size, false, false, color);
        images.part(pen.sheet, column, left + size, bottom - size, right - size, bottom, false, true, color);
        images.part(pen.sheet, row, left, top + size, left + size, bottom - size, false, false, color);
        images.part(pen.sheet, row, right - size, top + size, right, bottom - size, true, false, color);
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

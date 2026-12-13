// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Canvas.Role;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;
import dev.albedo.settingsui.internal.menu.State.Hit;
import dev.albedo.settingsui.internal.page.RowData;

/** What the row of a color shows: its palette, and the square and the hues when it is open. */
final class Colors {
    static final int[] PALETTE = {
        0xFFFFFF, 0xC8C8C8, 0x8C8C8C, 0x1A1A1A, 0x6D4C41, 0xE53935, 0xFB8C00, 0xFDD835, 0x43A047, 0x00ACC1, 0x1E88E5, 0x8E24AA
    };
    /** The square and the hues under it. */
    static final int HEIGHT = 73;
    private static final int CONTROL = Sizes.CONTROL, RGB = 0xFFFFFF, OPAQUE = 0xFF000000;
    private static final int SQUARE = 56, HUE = 12;
    private static Image squareOf;
    private static float squareHue;

    private final Ui ui;
    private final Rows rows;

    Colors(Ui ui, Rows rows) {
        this.ui = ui;
        this.rows = rows;
    }

    static int rgbOf(RowData row) {
        Integer argb = row.<Integer>value().get();
        return argb == null ? -1 : argb & RGB;
    }

    /** Keeps the opacity. */
    static void setRgb(RowData row, int rgb) {
        Integer before = row.<Integer>value().get();
        row.<Integer>value().set((before == null || !row.opacity ? OPAQUE : before & OPAQUE) | rgb);
    }

    /** The place in the palette, or -1. */
    static int paletteIndex(RowData row) {
        for (int i = 0; i < PALETTE.length; i++) if (PALETTE[i] == rgbOf(row)) return i;
        return -1;
    }

    void palette(RowData row, int rgb, float x, float y, float right) {
        int each = 12, n = Math.min(PALETTE.length, (int) ((right - x + 3) / each));
        if (n <= 3) return;
        for (int i = 0; i < n; i++) {
            int color = PALETTE[i];
            float left = x + i * each;
            Hit hit = rows.rowHit(row, "#p" + i, left - 1, y, each, CONTROL, (px, py) -> setRgb(row, color));
            hit.spoken = Ui.say("color", row.name.get(), String.format("#%06X", color));
            if (ui.over(hit) || color == rgb) ui.frame(left - 1.5f, y + 1, 12, 12, ui.color(Role.TEXT), ui.t);
            ui.frame(left - ui.t, y + 2.5f - ui.t, 9 + 2 * ui.t, 9 + 2 * ui.t, ui.color(Role.LINE), ui.t);
            ui.fill(left, y + 2.5f, 9, 9, OPAQUE | color);
        }
    }

    void square(RowData row, float x, float y, float w) {
        ui.state.hsv = Hsv.of(Math.max(0, rgbOf(row)), ui.state.hsv);
        Hsv hsv = ui.state.hsv;
        State.Point go = (px, py) -> {
            float saturation = Math.max(0, Math.min(1, (px - x) / (w - 1))), value = 1 - Math.max(0, Math.min(1, (py - y) / (SQUARE - 1)));
            put(row, new Hsv(ui.state.hsv.hue, saturation, value));
        };
        Hit hit = rows.rowHit(row, "#square", x, y, w, SQUARE, go);
        hit.drag = go;
        // A picture for each two degrees is fine enough.
        float shade = Math.round(hsv.hue * 180) / 180f;
        if (squareOf == null || squareHue != shade) {
            squareHue = shade;
            squareOf = Hsv.square(shade);
        }
        ui.c.image("square", squareOf, x, y, w, SQUARE);
        float knobX = Math.max(x + 3, Math.min(x + w - 3, x + Math.round(hsv.saturation * (w - 1))));
        float knobY = Math.max(y + 3, Math.min(y + SQUARE - 3, y + Math.round((1 - hsv.value) * (SQUARE - 1))));
        ui.frame(knobX - 3, knobY - 3, 6, 6, Ui.BLACK, 1);
        ui.frame(knobX - 2.5f, knobY - 2.5f, 5, 5, Ui.WHITE, 1);
        hue(row, x, y + SQUARE + 5, w);
    }

    private void put(RowData row, Hsv next) {
        ui.state.hsv = next;
        setRgb(row, next.rgb());
    }

    private void hue(RowData row, float x, float y, float w) {
        State.Point go = (px, py) -> {
            put(row, new Hsv(Math.max(0, Math.min(1, (px - x - 2) / (w - 4))) * 359 / 360, ui.state.hsv.saturation, ui.state.hsv.value));
        };
        Hit hit = rows.rowHit(row, "#hue", x, y, w, HUE, go);
        hit.drag = go;
        float middle = y + HUE / 2f, knob = Math.round((x + (w - 4) * Math.min(1, ui.state.hsv.hue * 360 / 359)) * 2) / 2f;
        for (float i = 0; i < w; i++) ui.fill(x + i, middle - 4, Math.min(1, w - i), 8, OPAQUE | new Hsv(i / (w - 1) * 0.999f, 1, 1).rgb());
        ui.round(knob - 1, middle - 6, 6, 12, Ui.BLACK);
        ui.soft(knob, middle - 5, 4, 10, Ui.WHITE);
    }

    /** The opacity of a color, as a slider below its square. */
    static RowData alphaOf(RowData color) {
        Value<Double> percent = new Value<Double>() {
            @Override
            public Double get() {
                Integer argb = color.<Integer>value().get();
                return argb == null ? null : (double) Math.round((argb >>> 24) / 2.55);
            }

            @Override
            public void set(Double next) {
                color.<Integer>value().set((int) Math.round(next * 2.55) << 24 | Math.max(0, rgbOf(color)));
            }
        };
        Row row = Row.slider(Text.of("albedo.ui.opacity"), percent, 0, 100, 1).id(color.id + Rows.ALPHA).shown(Text::percent);
        return (RowData) row;
    }
}

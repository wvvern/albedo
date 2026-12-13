// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;

/** A square for saturation and brightness, a strip for the hue, the code, and some colors that people often want. */
final class ColorPicker {
    private static final float PADDING = 13, GAP = 12, INSIDE = 206, SQUARE = 132, HUE = 12, QUICK_GAP = 6, RING = 14;
    private static final int QUICK_COLUMNS = 8, OPAQUE = 255, HUES = 6, WHITE = 0xFFFFFFFF, BLACK = 0xFF000000, RING_SHADE = 0x66000000;
    private static final int[] QUICK = {0xFFFFFF, 0xA1A1AA, 0x18181B, 0xEF4444, 0xF97316, 0xFACC15, 0x4ADE80, 0x16A34A,
        0x2DD4BF, 0x38BDF8, 0x3B82F6, 0x6366F1, 0xA855F7, 0xEC4899, 0xFDA4AF, 0xFDE68A};
    private static final float CHIP = (INSIDE - (QUICK_COLUMNS - 1) * QUICK_GAP) / QUICK_COLUMNS;
    static final float WIDTH = INSIDE + 2 * PADDING;
    private static final float HEIGHT = 2 * PADDING + SQUARE + HUE + Sizes.FIELD + 2 * CHIP + QUICK_GAP + 3 * GAP;

    private final Ui ui;
    private final Fields fields;
    private final Value<Integer> value;
    private final boolean isSeeThrough;

    ColorPicker(Ui ui, Fields fields, Value<Integer> value, boolean isSeeThrough) {
        this.ui = ui;
        this.fields = fields;
        this.value = value;
        this.isSeeThrough = isSeeThrough;
    }

    float height() { return HEIGHT + (isSeeThrough ? HUE + GAP : 0); }

    private void put(Hsv color) {
        ui.state.hsv = color;
        put(color.rgb());
    }

    private void put(int rgb) { value.edit(now -> (now == null ? BLACK : now & BLACK) | rgb); }

    void draw(float left, float top) {
        Integer argb = value.get();
        int rgb = argb == null ? 0x808080 : argb & 0xFFFFFF;
        Hsv now = ui.state.hsv = Hsv.of(rgb, ui.state.hsv);
        float x = left + PADDING, y = top + PADDING;
        if (ui.state.over.isNew) ui.state.focus = "color/hex";
        square(now, rgb, x, y);
        y += SQUARE + GAP;
        hue(now, x, y);
        y += HUE + GAP;
        if (isSeeThrough) {
            opacity(argb == null ? BLACK : argb, x, y);
            y += HUE + GAP;
        }
        Edit.Field code = new Edit.Field(Hsv.code(rgb), true, Hsv.code(0).length(), text -> {
            Integer read = Hsv.read(text);
            if (read != null) put(read);
            return read != null;
        });
        fields.line("color/hex", "#", null, "#", code, x, y, INSIDE);
        if (isSeeThrough) {
            ui.text(Writer.digits(percent(argb == null ? BLACK : argb).get()), false, Weight.TEXT, x, y, INSIDE - PADDING, Sizes.FIELD,
                ui.theme.quiet, 1);
        }
        y += Sizes.FIELD + GAP;
        for (int i = 0; i < QUICK.length; i++) quick(i, x + i % QUICK_COLUMNS * (CHIP + QUICK_GAP), y + i / QUICK_COLUMNS * (CHIP + QUICK_GAP));
    }

    private void square(Hsv now, int rgb, float x, float y) {
        Hit.Point put = (px, py) -> put(new Hsv(now().hue, Math.max(0, Math.min(1, (px - x) / INSIDE)), 1 - Math.max(0, Math.min(1,
            (py - y) / SQUARE))));
        Hit hit = ui.hit("color/square", x, y, INSIDE, SQUARE, put);
        hit.drag = put;
        hit.hasFocus = false;
        ui.c.fill(x, y, INSIDE, SQUARE, WHITE);
        ui.c.shapes.ramp(x, y, INSIDE, SQUARE, true, BLACK | new Hsv(now.hue, 1, 1).rgb());
        ui.c.shapes.ramp(x, y, INSIDE, SQUARE, false, BLACK);
        ui.c.shapes.cut(x, y, INSIDE, SQUARE, Sizes.ROUND, ui.theme.popup);
        knob(x + now.saturation * INSIDE, y + (1 - now.value) * SQUARE, rgb);
    }

    private Hsv now() { return ui.state.hsv; }

    private void hue(Hsv now, float x, float y) {
        Hit.Point put = (px, py) -> put(new Hsv(Math.max(0, Math.min(0.9999f, (px - x) / INSIDE)), now().saturation, now().value));
        Hit hit = ui.hit("color/hue", x, y, INSIDE, HUE, put);
        hit.drag = put;
        hit.step = steps -> put(new Hsv((now().hue + steps / 360f + 1) % 1, now().saturation, now().value));
        hit.spoken = Ui.say("slider", Text.of("albedo.ui.hue").get(), Text.degrees(Math.round(now.hue * 360)).get());
        for (int i = 0; i < HUES; i++) {
            float from = x + INSIDE * i / HUES, wide = INSIDE / HUES;
            ui.c.fill(from, y, wide, HUE, BLACK | new Hsv((float) i / HUES, 1, 1).rgb());
            ui.c.shapes.ramp(from, y, wide, HUE, true, BLACK | new Hsv((i + 1f) / HUES % 1, 1, 1).rgb());
        }
        ui.c.shapes.cut(x, y, INSIDE, HUE, Sizes.ROUND, ui.theme.popup);
        knob(x + now.hue * INSIDE, y + HUE / 2, new Hsv(now.hue, 1, 1).rgb());
    }

    private static Text percent(int argb) { return Text.percent(Math.round((argb >>> 24) * 100f / OPAQUE)); }

    private void opacity(int argb, float x, float y) {
        Hit.Point put = (px, py) -> {
            int alpha = Math.round(OPAQUE * Math.max(0, Math.min(1, (px - x) / INSIDE)));
            value.edit(now -> alpha << 24 | (now == null ? 0 : now & 0xFFFFFF));
        };
        Hit hit = ui.hit("color/opacity", x, y, INSIDE, HUE, put);
        hit.drag = put;
        hit.step = steps -> {
            int alpha = Math.max(0, Math.min(OPAQUE, (argb >>> 24) + Math.round(steps * OPAQUE / 100f)));
            value.edit(now -> alpha << 24 | argb & 0xFFFFFF);
        };
        hit.spoken = Ui.say("slider", Text.of("albedo.ui.opacity").get(), percent(argb).get());
        ui.squares(x, y, INSIDE, HUE, Sizes.ROUND);
        ui.c.shapes.ramp(x, y, INSIDE, HUE, true, BLACK | argb);
        ui.c.shapes.cut(x, y, INSIDE, HUE, Sizes.ROUND, ui.theme.popup);
        knob(x + (argb >>> 24) / (float) OPAQUE * INSIDE, y + HUE / 2, argb & 0xFFFFFF);
    }

    private void knob(float x, float y, int rgb) {
        float half = RING / 2;
        ui.c.shapes.round(x - half - 1, y - half - 1, RING + 2, RING + 2, half + 1, RING_SHADE);
        ui.c.shapes.round(x - half, y - half, RING, RING, half, WHITE);
        ui.c.shapes.round(x - half + 2, y - half + 2, RING - 4, RING - 4, half - 2, BLACK | rgb);
    }

    private void quick(int index, float x, float y) {
        int rgb = QUICK[index];
        Hit hit = ui.hit("color/" + index, x, y, CHIP, CHIP, () -> put(rgb));
        hit.round = 5;
        hit.group = "menu";
        hit.spoken = Ui.say("button", Hsv.code(rgb));
        ui.over(hit);
        ui.c.shapes.round(x, y, CHIP, CHIP, 5, BLACK | rgb);
        ui.c.shapes.border(x + 1, y + 1, CHIP - 2, CHIP - 2, 4, ui.c.thin(), 0, 0x33FFFFFF);
        ui.c.shapes.border(x, y, CHIP, CHIP, 5, ui.c.thin(), ui.theme.edge, ui.theme.edge);
    }
}

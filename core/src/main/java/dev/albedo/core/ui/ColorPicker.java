package dev.albedo.core.ui;

import dev.albedo.core.Colors;

import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;

/** The color settings of the screen: a button in the row of each, and one popover that edits the color of the clicked one. */
final class ColorPicker {
    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFC8C8C8, 0xFF8C8C8C, 0xFF000000, 0xFF6D4C41, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835,
            0xFF43A047, 0xFF00ACC1, 0xFF1E88E5, 0xFF8E24AA,
    };
    private static final int OPAQUE = 0xFF000000;
    static final int BUTTON_W = 84;
    private static final int W = 256, H = 84, PAD = 4, SQUARE_W = 84, SQUARE_H = 46, HEX_W = 62, BOX_W = 26;
    private static final String[] CHANNELS = {"Red", "Green", "Blue", "Opacity"};
    private static final int[] SHIFTS = {16, 8, 0, 24};
    /** The widget id of a text field of the popover, before its index: the hex input is 0 and the channels follow. */
    private static final String FIELD = "color.field.";

    private final Ui ui;
    private final TextField[] fields = new TextField[1 + CHANNELS.length];
    /** The id of the color setting whose popover is open, or null. */
    private String open;
    /** The color when the popover opened. */
    private int before;
    /** The button, the color and the setter of the open setting in this frame; the setter is null until its row draws. */
    private Rect button;
    private int color;
    private boolean opacity;
    private IntConsumer set;
    /** Where the popover was last drawn. */
    private Rect area;
    /** Kept apart from the color, so that the hue survives at zero saturation or brightness, and the RGB that these values show. */
    private float hue, sat, val;
    private int hsvOf;

    ColorPicker(Ui ui) {
        this.ui = ui;
        fields[0] = new TextField(9, c -> Character.digit(c, 16) >= 0 || c == '#');
        for (int i = 1; i < fields.length; i++) fields[i] = new TextField(3, c -> c >= '0' && c <= '9');
    }

    /** Closes the popover on Esc or a click outside, else keeps its area from the widgets of the page, which draw after this. */
    void beginFrame() {
        set = null;
        if (open == null) return;
        if (ui.dismissed(area, button)) open = null;
        else ui.reserveOverlay(area);
    }

    /**
     * The button of a color setting, which shows the color and opens or closes its popover.
     *
     * @param opacity whether the alpha of the color has an effect; without it the color shows and is set opaque
     * @param set gets each change of the color while the popover is open
     */
    void button(String id, int x, int y, int argb, boolean opacity, IntConsumer set) {
        int shown = opacity ? argb : argb | OPAQUE;
        if (ui.button(id, x, y, BUTTON_W, Ui.H, "", Ui.Style.NORMAL, true, "Change the color")) {
            open = id.equals(open) ? null : id;
            before = shown;
            hue = 0;
            hsvOf = -1; // no RGB, so that the square takes its values from the color
            if (open != null) focus(0, shown);
        }
        ui.swatch(x + 2, y + 2, 20, 10, shown);
        ui.text(Colors.format(shown), x + 26, y + 3, Ui.TEXT);
        if (!id.equals(open)) return;
        ui.outline(x, y, BUTTON_W, Ui.H, Ui.ACCENT);
        button = new Rect(x, y, BUTTON_W, Ui.H);
        color = shown;
        this.opacity = opacity;
        this.set = set;
    }

    /** Draws the open popover over the page, and closes it when the row of its setting did not draw in this frame. */
    void endFrame(Rect page) {
        if (set == null) open = null;
        if (open == null) return;
        // Above the button, so that the colors in the rows below it stay in reach, or under it when there is no room above.
        int above = button.y - 2 - H, y = above >= page.y ? above : Math.min(button.bottom() + 2, page.bottom() - H);
        area = new Rect(Math.min(button.x, page.x + page.w - W), y, W, H);
        ui.openOverlay(area);
        int next = controls(area.x + PAD, area.y + PAD, area.x + W - PAD);
        if (!opacity) next |= OPAQUE; // a typed #AARRGGBB
        if (next != color) set.accept(next);
    }

    /** Draws the controls between {@code x} and {@code right} and returns the color, which one of them at most changes in a frame. */
    private int controls(int x, int y, int right) {
        int rows = opacity ? 4 : 3;
        for (int i = 0; i <= rows; i++) {
            if (ui.isFocused(FIELD + i) && ui.takeKey(UiKey.TAB)) {
                focus(i == rows ? 0 : i + 1, color);
                break;
            }
        }
        int next = squareAndHue(x, y + 18, top(x, y, right));
        for (int i = 0; i < rows; i++) next = channel(i, x + SQUARE_W + 6, y + 17 + i * 15, right, next);
        return next;
    }

    /** The old and the new color, the hex input and the palette. */
    private int top(int x, int y, int right) {
        int next = color;
        ui.swatch(x, y, 15, Ui.H, before);
        ui.swatch(x + 14, y, 15, Ui.H, color);
        ui.tip(x, y, 14, Ui.H, "The color before. Click to go back to it.");
        if (ui.press("color.before", x, y, 14, Ui.H)) next = before;
        if (field(0, x + 33, y, HEX_W, "Type a color: #RGB, #RRGGBB or #AARRGGBB")) {
            try {
                next = Colors.parse(fields[0].text());
            } catch (IllegalArgumentException ignored) {
                // keep typing
            }
        }
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = right - (PALETTE.length - i) * 12;
            if (ui.button("color.palette." + i, sx, y + 1, 12, 12, "", Ui.Style.GHOST, true, Colors.format(PALETTE[i]))) {
                next = Colors.withAlpha(PALETTE[i], Colors.alpha(color));
            }
            ui.swatch(sx + 1, y + 2, 10, 10, PALETTE[i]);
        }
        return next;
    }

    /** The saturation (x) and brightness (y) square with the hue strip under it. */
    private int squareAndHue(int x, int y, int argb) {
        if (hsvOf != (argb & 0xFFFFFF)) {
            float[] hsv = Colors.toHsv(argb);
            if (hsv[1] > 0) hue = hsv[0];
            sat = hsv[1];
            val = hsv[2];
            hsvOf = argb & 0xFFFFFF;
        }
        for (int yy = 0; yy < SQUARE_H; yy += 3) {
            for (int xx = 0; xx < SQUARE_W; xx += 3) {
                int cell = Colors.fromHsv(hue, xx / (SQUARE_W - 1f), 1 - yy / (SQUARE_H - 1f));
                ui.fill(x + xx, y + yy, Math.min(3, SQUARE_W - xx), Math.min(3, SQUARE_H - yy), cell);
            }
        }
        int kx = x + Math.round(sat * (SQUARE_W - 1)), ky = y + Math.round((1 - val) * (SQUARE_H - 1));
        ui.outline(kx - 2, ky - 2, 5, 5, val > 0.5f ? 0xFF000000 : 0xFFFFFFFF);
        ui.tip(x, y, SQUARE_W, SQUARE_H, "Saturation and brightness");
        float[] sv = ui.dragArea("color.sv", x, y, SQUARE_W, SQUARE_H);
        float h = strip("color.hue", x, y + SQUARE_H + 2, SQUARE_W, hue, v -> Colors.fromHsv(v / 255f, 1, 1), "Hue");
        if (sv == null && h < 0) return argb;
        if (sv != null) {
            sat = sv[0];
            val = 1 - sv[1];
        } else {
            hue = h;
        }
        int next = Colors.withAlpha(Colors.fromHsv(hue, sat, val), Colors.alpha(argb));
        hsvOf = next & 0xFFFFFF;
        return next;
    }

    /** The letter, the strip and the 0-255 input of one channel. */
    private int channel(int i, int x, int y, int right, int argb) {
        int shift = SHIFTS[i], rest = argb & ~(0xFF << shift), value = argb >>> shift & 0xFF, w = right - BOX_W - 6 - x - 10;
        int behind = shift == 24 ? rest : rest | OPAQUE;
        ui.text("RGBA".substring(i, i + 1), x, y + 3, Ui.MUTED);
        if (shift == 24) ui.checker(x + 10, y + 2, w, 10);
        float at = strip("color.channel." + i, x + 10, y + 2, w, value / 255f, v -> behind | v << shift, CHANNELS[i]);
        if (at >= 0) value = Math.round(at * 255);
        if (field(1 + i, right - BOX_W, y, BOX_W, CHANNELS[i] + ", 0 to 255") && !fields[1 + i].text().isEmpty()) {
            value = Math.min(255, Integer.parseInt(fields[1 + i].text()));
        }
        return rest | value << shift;
    }

    /** A track painted with the color of each place from 0 to 255, which returns its drag in [0, 1], or -1. */
    private float strip(String id, int x, int y, int w, float at, IntUnaryOperator paint, String tip) {
        for (int xx = 0; xx < w; xx += 2) ui.fill(x + xx, y, Math.min(2, w - xx), 10, paint.applyAsInt(xx * 255 / (w - 1)));
        int kx = x + Math.round(at * (w - 1));
        ui.fill(kx - 2, y - 1, 5, 12, 0xFF000000);
        ui.fill(kx - 1, y - 1, 3, 12, 0xFFFFFFFF);
        ui.tip(x, y, w, 10, tip);
        float[] drag = ui.dragArea(id, x, y, w, 10);
        return drag == null ? -1 : drag[0];
    }

    /** A text field that shows its part of the color until it has the focus, and returns whether its text changed. */
    private boolean field(int i, int x, int y, int w, String tip) {
        boolean focused = ui.isFocused(FIELD + i);
        if (!focused) fields[i].set(text(i, color));
        boolean changed = ui.textField(FIELD + i, fields[i], x, y, w, Ui.H, "", tip);
        if (!focused && ui.isFocused(FIELD + i)) fields[i].selectAll(); // typing replaces the value
        return changed;
    }

    private void focus(int i, int argb) {
        fields[i].set(text(i, argb));
        fields[i].selectAll();
        ui.focus(FIELD + i);
    }

    private static String text(int i, int argb) {
        return i == 0 ? Colors.format(argb) : String.valueOf(argb >>> SHIFTS[i - 1] & 0xFF);
    }
}

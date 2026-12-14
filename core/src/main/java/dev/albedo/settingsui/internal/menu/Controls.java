// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.page.ControlData;
import dev.albedo.settingsui.internal.page.ControlData.Kind;

import java.util.List;
import java.util.function.IntConsumer;

/** Draws what stands in a row or a bar, and says how wide it is. */
final class Controls {
    private static final float SWITCH = 36, SWITCH_HEIGHT = 20, WAY = 16, SWITCH_KNOB = 14, SWITCH_EDGE = 3, TURN = 120;
    private static final float SEGMENT = 26, SEGMENT_EDGE = 3, SEGMENT_GAP = 2;
    private static final float KEY = 88, PICKER = 150, PICKER_IN_BAR = 118;
    private static final float CHIP = 18, CHIP_ROUND = 5, CHIP_PADDING = 8, CODE_PADDING = 11;
    private static final float KNOB = 16, TRACK = 4, NUMBER = 48, SLIDER_HEIGHT = 20;
    private static final float WORD = 60, LARGE_CHIP = 26, PICTURE = 24, PICTURE_GAP = 4, NOTE_GAP = 6;
    private static final int MOST_PICTURES = 5;

    private final MenuView view;
    private final Ui ui;
    private final Fields fields;
    private final Popovers over;
    private final float tabPadding;

    Controls(MenuView view, Ui ui, Fields fields, Popovers over) {
        this.view = view;
        this.ui = ui;
        this.fields = fields;
        this.over = over;
        tabPadding = ui.sizes.narrow ? 9 : 12;
    }

    /** How wide it is when there is room enough. 0: it takes what is left. inBar: not in a card. */
    float width(Control control, String id, float room, boolean inBar) {
        if (control instanceof Button) {
            Button button = (Button) control;
            return button.isSmall() ? Sizes.SMALL_BUTTON : ui.buttonWidth(button.name(), button.icon(), hasArrow(button));
        }
        ControlData data = (ControlData) control;
        switch (data.kind) {
            case TOGGLE:
                return SWITCH;
            case CHOICE:
                float wide = segments(data.options);
                return wide <= room ? wide : pickerWidth(data, inBar);
            case PICKER:
                return pickerWidth(data, inBar);
            case COLOR:
                return CHIP_PADDING + CHIP + Ui.ICON_GAP + ui.width(Writer.digits(data.words()), Weight.TEXT) + CODE_PADDING;
            case CHIP:
                return LARGE_CHIP;
            case KEY:
                return Math.max(KEY, ui.width(keyText(data, id), Weight.TEXT) + 2 * Ui.BUTTON_PADDING);
            case WORD:
                return ui.sizes.tiny ? -Sizes.GAP : Math.max(WORD, ui.width(data.name, Weight.TEXT));
            case NOTE:
                return inBar ? 0 : (data.icon == null ? 0 : Sizes.ICON + NOTE_GAP) + ui.width(data.name, Weight.TEXT);
            case PICTURES:
                int count = Math.min(data.images.size(), ui.sizes.narrow ? 3 : MOST_PICTURES);
                return count == 0 ? -Sizes.NEAR : count * (PICTURE + PICTURE_GAP) - PICTURE_GAP;
            default:
                return 0;
        }
    }

    static boolean isWide(Control control) {
        if (!(control instanceof ControlData)) return false;
        Kind kind = ((ControlData) control).kind;
        return kind == Kind.SLIDER || kind == Kind.FIELD || kind == Kind.SEARCH;
    }

    static float height(Control control) {
        if (control instanceof Button) return ((Button) control).isSmall() ? Sizes.SMALL_BUTTON : Sizes.CONTROL;
        switch (((ControlData) control).kind) {
            case FIELD:
            case SEARCH:
                return Sizes.FIELD;
            case CHIP:
                return LARGE_CHIP;
            case TOGGLE:
            case SLIDER:
            case WORD:
            case NOTE:
                return SLIDER_HEIGHT;
            default:
                return Sizes.CONTROL;
        }
    }

    private static boolean hasArrow(Button button) { return button.popup() != null && button.icon() == null; }

    /** x, y: its upper left corner. name: that of the row, for the narrator. quiet: the row is muted or hidden. */
    void draw(Control control, String id, Text name, boolean quiet, boolean inBar, float x, float y, float w) {
        if (control instanceof Button) {
            button((Button) control, id, x, y, w);
            return;
        }
        ControlData data = (ControlData) control;
        String says = data.name != null ? data.name.get() : name == null ? "" : name.get();
        switch (data.kind) {
            case TOGGLE:
                toggle(data, id, says, x, y);
                break;
            case CHOICE:
                if (segments(data.options) <= w + 1) segments(id, data, x, y);
                else picker(data, id, says, x, y, w);
                break;
            case PICKER:
                picker(data, id, says, x, y, w);
                break;
            case SLIDER:
                slider(data, id, says, quiet, x, y, w);
                break;
            case COLOR:
                color(data, id, says, x, y, w);
                break;
            case CHIP:
                chip(data, id, says, quiet, x, y, w);
                break;
            case KEY:
                key(data, id, says, x, y, w);
                break;
            case FIELD:
            case SEARCH:
                Value<String> text = data.value();
                fields.line(id, says, data.kind == Kind.SEARCH ? Icon.SEARCH : null, data.name.get(), new Edit.Field(data.words(), true, Edit.SHORT,
                    typed -> {
                    text.set(typed);
                    return true;
                }), x, y, w);
                break;
            case PICTURES:
                for (int i = 0; i * (PICTURE + PICTURE_GAP) < w; i++) picture(data.images.get(i), x + i * (PICTURE + PICTURE_GAP), y + 4, PICTURE);
                break;
            default:
                if (data.icon != null) ui.icon(data.icon, x, y, SLIDER_HEIGHT, Sizes.ICON, ui.theme.quiet);
                float lead = data.icon == null ? 0 : Sizes.ICON + NOTE_GAP;
                if (w > 0) ui.text(data.name, Weight.TEXT, x + lead, y, w - lead + 1, SLIDER_HEIGHT, ui.theme.quiet);
        }
    }

    void picture(Image image, float x, float y, float size) {
        if (image == null) return;
        float fit = size / Math.max(image.width, image.height), w = image.width * fit, h = image.height * fit;
        ui.c.image(image, x + (size - w) / 2, y + (size - h) / 2, w, h, -1);
    }

    private void button(Button button, String id, float x, float y, float w) {
        Runnable action = button.popup() != null ? () -> view.toggleOver(id) : button.action();
        if (button.popup() != null) over.offer(id, () -> over.popup(button.popup().get()));
        boolean isShort = button.icon() != null && w < ui.buttonWidth(button.name(), button.icon(), false) - 1;
        if (button.isSmall()) {
            ui.iconButton(id, button.icon(), button.name().get(), x, y, button.isRed() ? ui.theme.bad : ui.theme.quiet, action);
            return;
        }
        Hit hit = ui.button(id, button.icon(), isShort ? null : button.name(), hasArrow(button), button.isMain(), x, y, w, action);
        hit.spoken = Ui.say("button", button.name().get());
        if (isShort && ui.over(hit)) ui.tip(button.name().get(), hit);
    }

    private void toggle(ControlData data, String id, String says, float x, float y) {
        Value<Boolean> value = data.value();
        Hit hit = ui.hit(id, x, y, SWITCH, SWITCH_HEIGHT, () -> {
            view.turned(id);
            value.edit(now -> !Boolean.TRUE.equals(now));
        });
        hit.round = SWITCH_HEIGHT / 2;
        hit.spoken = Ui.say("switch", says, data.words());
        float on = Boolean.TRUE.equals(value.get()) ? view.turning(id) : 1 - view.turning(id);
        ui.c.shapes.round(x, y, SWITCH, SWITCH_HEIGHT, SWITCH_HEIGHT / 2, between(ui.theme.hover, ui.theme.accent, on));
        int edge = between(ui.theme.edge, ui.theme.edge & 0xFFFFFF, on);
        ui.c.shapes.border(x, y, SWITCH, SWITCH_HEIGHT, SWITCH_HEIGHT / 2, ui.c.thin(), edge, edge);
        int knob = between(ui.theme.quiet, ui.theme.onAccent, on);
        ui.c.shapes.round(x + SWITCH_EDGE + WAY * on, y + SWITCH_EDGE, SWITCH_KNOB, SWITCH_KNOB, SWITCH_KNOB / 2, knob);
    }

    /** How far a switch is on its way, from the time since it was turned. */
    static float way(long millis) {
        float t = Math.min(1, millis / TURN);
        return t * t * (3 - 2 * t);
    }

    private static int between(int from, int to, float part) {
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            mixed |= Math.round((from >>> shift & 255) * (1 - part) + (to >>> shift & 255) * part) << shift;
        }
        return mixed;
    }

    // One of a few, side by side. The tabs of a page look the same.

    private float segments(List<Text> names) {
        float wide = 2 * SEGMENT_EDGE - SEGMENT_GAP;
        for (Text name : names) wide += ui.width(name, Weight.TEXT) + 2 * tabPadding + SEGMENT_GAP;
        return wide;
    }

    private void segments(String id, ControlData data, float x, float y) { segments(id, data.options, data.chosen, "chosen", x, y, data::choose); }

    /** The tabs of a page, or a drop-down with them where they have no room. */
    void tabs(String id, List<Text> names, int chosen, float x, float y, float room, IntConsumer choose) {
        if (segments(names) <= room + 1) segments(id, names, chosen, "chosen_tab", x, y, choose);
        else picker(id, names, chosen, chosen < 0 ? "" : names.get(chosen).get(), "", x, y, room, choose);
    }

    private void segments(String id, List<Text> names, int chosen, String says, float x, float y, IntConsumer choose) {
        float wide = segments(names), at = x + SEGMENT_EDGE, top = y + SEGMENT_EDGE;
        ui.c.shapes.round(x, y, wide, Sizes.CONTROL, Sizes.ROUND_CARD, ui.theme.sunk);
        ui.c.shapes.border(x, y, wide, Sizes.CONTROL, Sizes.ROUND_CARD, ui.c.thin(), ui.theme.edge, ui.theme.edge);
        for (int i = 0; i < names.size(); i++) {
            int index = i;
            float each = ui.width(names.get(i), Weight.TEXT) + 2 * tabPadding;
            Hit hit = ui.hit(id + "/" + i, at, top, each, SEGMENT, () -> choose.accept(index));
            hit.group = id;
            hit.hasFocus = i == chosen || chosen < 0 && i == 0;
            hit.spoken = i == chosen ? Ui.say(says, names.get(i).get()) : Ui.say("button", names.get(i).get());
            boolean over = ui.over(hit);
            if (i == chosen) ui.card(at, top, each, SEGMENT, Sizes.ROUND, ui.theme.control);
            int ink = i == chosen || over ? ui.theme.ink : ui.theme.quiet;
            Weight weight = i == chosen ? Weight.STRONG : Weight.TEXT;
            // Bolder words are a little wider. They may go into the padding.
            ui.text(names.get(i), weight, at + 2, top, each - 4, SEGMENT, ink, 0.5f);
            at += each + SEGMENT_GAP;
        }
    }

    // One of many.

    private float pickerWidth(ControlData data, boolean inBar) {
        float words = ui.width(data.words(), Weight.TEXT) + 2 * Ui.BUTTON_PADDING + Ui.ICON_GAP + Ui.ARROW;
        return Math.max(inBar ? PICKER_IN_BAR : PICKER, Math.min(words, 2 * PICKER));
    }

    private void picker(ControlData data, String id, String says, float x, float y, float w) {
        picker(id, data.options, data.chosen, data.words(), says, x, y, w, data::choose);
    }

    private void picker(String id, List<Text> names, int chosen, String words, String says, float x, float y, float w, IntConsumer choose) {
        Hit hit = ui.hit(id, x, y, w, Sizes.CONTROL, () -> view.toggleOver(id));
        hit.spoken = Ui.say("choice", says, words);
        over.offer(id, () -> over.options(names, chosen, choose));
        ui.button(x, y, w, hit.h, ui.over(hit) ? ui.theme.hover : ui.theme.control);
        float room = w - 2 * Ui.BUTTON_PADDING - Ui.ARROW - Ui.ICON_GAP;
        ui.text(words, true, Weight.TEXT, x + Ui.BUTTON_PADDING, y, room + 1, hit.h, ui.theme.ink, 0);
        ui.icon(Icon.DOWN, x + w - Ui.BUTTON_PADDING - Ui.ARROW, y, hit.h, Ui.ARROW, ui.theme.faint);
    }

    // A number.

    private void slider(ControlData data, String id, String says, boolean quiet, float x, float y, float w) {
        Value<Double> value = data.value();
        float track = w - NUMBER - Sizes.GAP;
        Hit.Point put = (px, py) -> {
            double part = Math.max(0, Math.min(1, (px - x - KNOB / 2) / (track - KNOB)));
            value.set(data.min + Math.round(part * (data.max - data.min) / data.step) * data.step);
        };
        Hit hit = ui.hit(id, x, y, track, SLIDER_HEIGHT, put);
        hit.drag = put;
        hit.step = steps -> value.edit(now -> Math.max(data.min, Math.min(data.max, (now == null ? data.min : now) + steps * data.step)));
        hit.round = SLIDER_HEIGHT / 2;
        hit.spoken = Ui.say("slider", says, data.words());
        ui.over(hit);
        Double now = value.get();
        float part = now == null ? 0 : (float) Math.max(0, Math.min(1, (now - data.min) / (data.max - data.min))),
            top = y + (SLIDER_HEIGHT - TRACK) / 2;
        // Mixed with the row and not see-through, because the parts lie on each other.
        int full = quiet ? between(ui.theme.card, ui.theme.accent, Ui.OFF) : ui.theme.accent;
        ui.c.shapes.round(x, top, track, TRACK, TRACK / 2, quiet ? between(ui.theme.card, ui.theme.hover, Ui.OFF) : ui.theme.hover);
        if (part > 0) ui.c.shapes.round(x, top, Math.max(TRACK, track * part), TRACK, TRACK / 2, full);
        float knob = x + (track - KNOB) * part, knobTop = y + (SLIDER_HEIGHT - KNOB) / 2;
        if (!quiet) ui.c.shapes.shadow(knob, knobTop, KNOB, KNOB, KNOB / 2, 1, 3, 0, 0x44000000);
        ui.c.shapes.round(knob, knobTop, KNOB, KNOB, KNOB / 2, full);
        ui.c.shapes.round(knob + 2, knobTop + 2, KNOB - 4, KNOB - 4, KNOB / 2 - 2,
            quiet ? between(ui.theme.card, ui.theme.ground, Ui.OFF) : ui.theme.ground);
        ui.text(Writer.digits(data.words()), false, Weight.TEXT, x + w - NUMBER - Sizes.GAP, y, NUMBER + Sizes.GAP, SLIDER_HEIGHT, ui.theme.quiet, 1);
    }

    // A color.

    private void color(ControlData data, String id, String says, float x, float y, float w) {
        Hit hit = colorHit(data, id, says, x, y, w, Sizes.CONTROL);
        ui.button(x, y, w, hit.h, ui.over(hit) ? ui.theme.hover : ui.theme.control);
        swatch(data, x + CHIP_PADDING, y + (hit.h - CHIP) / 2, CHIP);
        ui.text(Writer.digits(data.words()), false, Weight.TEXT, x + CHIP_PADDING + CHIP + Ui.ICON_GAP, y, w, hit.h, ui.theme.ink, 0);
    }

    private void chip(ControlData data, String id, String says, boolean quiet, float x, float y, float w) {
        Hit hit = colorHit(data, id, says, x, y, w, w);
        hit.round = CHIP_ROUND;
        ui.over(hit);
        ui.c.fade(quiet ? Ui.OFF : 1);
        swatch(data, x, y, w);
        ui.c.unfade();
    }

    private Hit colorHit(ControlData data, String id, String says, float x, float y, float w, float h) {
        Hit hit = ui.hit(id, x, y, w, h, () -> view.toggleOver(id));
        hit.spoken = Ui.say("color", says, data.words());
        over.offer(id, () -> over.color(data.value(), data.isSeeThrough));
        return hit;
    }

    private void swatch(ControlData data, float x, float y, float size) {
        Integer argb = data.<Integer>value().get();
        if (argb != null && data.isSeeThrough) ui.squares(x, y, size, size, CHIP_ROUND);
        if (argb == null) ui.c.shapes.round(x, y, size, size, CHIP_ROUND, ui.theme.hover);
        else ui.c.shapes.round(x, y, size, size, CHIP_ROUND, data.isSeeThrough ? argb : 0xFF000000 | argb);
        ui.c.shapes.border(x + 1, y + 1, size - 2, size - 2, CHIP_ROUND - 1, ui.c.thin(), 0, 0x40FFFFFF);
        ui.c.shapes.border(x, y, size, size, CHIP_ROUND, ui.c.thin(), 0x4D000000, 0x4D000000);
    }

    // A key.

    private String keyText(ControlData data, String id) {
        if (id.equals(view.state.waiting)) return Text.of("albedo.ui.press").get();
        String key = data.<String>value().get();
        return key == null ? Text.of("albedo.ui.none").get() : view.host.game.nameOf(key);
    }

    private void key(ControlData data, String id, String says, float x, float y, float w) {
        Value<String> value = data.value();
        Hit hit = ui.hit(id, x, y, w, Sizes.CONTROL, () -> view.waitFor(id));
        boolean waits = id.equals(view.state.waiting), over = ui.over(hit);
        if (waits) view.takes(value::set);
        String words = keyText(data, id), key = value.get();
        hit.spoken = Ui.say("key", says, words);
        ui.button(x, y, w, hit.h, over ? ui.theme.hover : ui.theme.control);
        List<String> others = key == null || waits ? java.util.Collections.emptyList() : view.host.usesOf(key, data.name == null ? null
            : data.name.get());
        ui.text(words, true, Weight.TEXT, x + 4, y, w - 8, hit.h, others.isEmpty() ? ui.theme.ink : ui.theme.bad, 0.5f);
        if (!others.isEmpty() && over) ui.tip(Text.of("albedo.ui.also", String.join(", ", others)).get(), hit);
    }
}

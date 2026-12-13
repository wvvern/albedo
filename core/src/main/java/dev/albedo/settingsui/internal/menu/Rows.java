// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Canvas.Role;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;
import dev.albedo.settingsui.internal.menu.State.Hit;
import dev.albedo.settingsui.internal.page.CellData;
import dev.albedo.settingsui.internal.page.RowData;
import dev.albedo.settingsui.internal.page.RowData.Kind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** The rows of a page: how high each kind is, where they go, and how they look. */
final class Rows {
    static final int[] PALETTE = {
        0xFFFFFF, 0xC8C8C8, 0x8C8C8C, 0x1A1A1A, 0x6D4C41, 0xE53935, 0xFB8C00, 0xFDD835, 0x43A047, 0x00ACC1, 0x1E88E5, 0x8E24AA
    };
    static final String ALPHA = "#alpha", HEX = "#hex", NUMBER = "#n";
    private static final int CONTROL = Sizes.CONTROL, RGB = 0xFFFFFF, OPAQUE = 0xFF000000;
    /** The room for the word Reset in a row, for a number, and for the word Mute. */
    private static final int RESET = 34, NUMBER_WIDTH = 34, MUTE = 34;
    private static final int SQUARE = 56, HUE = 12;

    /** A button or a field in a row of them. */
    private static final class Item {
        // Null for the field.
        Button button;
        float x, y, w;
    }

    private final Ui ui;
    private final Sizes sizes;
    private final State state;
    private final Uses uses;
    private final Function<RowData, Runnable> folds;
    private final boolean cursor;
    private static Image squareOf;
    private static float squareHue;
    /** Room for the word Reset in the row that is drawn, if it stands there only for the mouse and the keyboard. */
    private float resetRoom;
    private boolean resetBelow;

    /** What else a key does. */
    interface Uses {
        List<String> of(RowData row, String key);

        String name(String key);
    }

    Rows(Ui ui, Uses uses, Function<RowData, Runnable> folds, boolean cursor) {
        this.ui = ui;
        this.sizes = ui.sizes;
        this.state = ui.state;
        this.uses = uses;
        this.folds = folds;
        this.cursor = cursor;
    }

    float height(RowData row, float w) {
        switch (row.kind) {
            case HEADING:
                return 9;
            case CHOICE:
                return isBeside(row, w) ? CONTROL : 13 + lines(optionsOf(row, w)) * (CONTROL + 2) - 2;
            case CELLS:
                return (row.count + columns(row, w) - 1) / columns(row, w) * (CONTROL + 2) - 2;
            case COLOR:
                return CONTROL + (row.id.equals(state.color) ? 5 + SQUARE + 5 + HUE + (row.opacity ? sizes.gap + CONTROL : 0) : 0);
            case FIELD:
            case BUTTONS:
            case PROBLEM:
                List<Item> items = items(row, w);
                return items.isEmpty() ? CONTROL : items.get(items.size() - 1).y + CONTROL;
            case KEY:
                return isClash(row) ? CONTROL + 11 : CONTROL;
            case SLIDER:
                return row.mute != null && isStacked(row, w) ? CONTROL + 11 : CONTROL;
            case MOD:
                return 18;
            default:
                return CONTROL;
        }
    }

    /** One under the other. Two halves share a line where there is room. */
    List<Spot> layout(List<RowData> rows, float w) {
        List<Spot> spots = new ArrayList<>();
        float halfWidth = (float) Math.floor((w - 20) / 2), y = 0;
        boolean twoFit = halfWidth >= sizes.name + 20;
        Spot left = null;
        for (RowData row : rows) {
            if (left != null && row.half && !row.section) {
                spots.add(new Spot(row, w - halfWidth, left.y, halfWidth, left.h));
                left = null;
                continue;
            }
            if (!spots.isEmpty()) y += row.section ? sizes.section : row.close ? 2 : sizes.gap;
            if (row.kind == Kind.LIST) {
                boolean[] stacked = stacked(row, w);
                for (int i = 0; i < row.count; i++) {
                    float h = stacked[i] ? CONTROL + 11 : CONTROL;
                    spots.add(new Spot(row, i, stacked[i], y, w, h));
                    y += h + sizes.gap;
                }
                y -= sizes.gap;
                continue;
            }
            boolean half = row.half && twoFit;
            float width = half ? halfWidth : w;
            Spot spot = new Spot(row, 0, y, width, height(row, hasResetWord(row) ? width - RESET - 2 : width));
            spots.add(spot);
            left = half ? spot : null;
            y += spot.h;
        }
        return spots;
    }

    /** Which rows of a long list need two lines. This asks for all of them, so it happens only after an input. */
    private boolean[] stacked(RowData list, float w) {
        boolean[] known = state.stacked;
        if (known != null && known.length == list.count && state.stackedWidth == w && (!state.hadInput || state.down)) return known;
        boolean[] stacked = new boolean[list.count];
        for (int i = 0; i < stacked.length; i++) {
            RowData row = (RowData) list.list.apply(i);
            stacked[i] = row.mute != null && isStacked(row, w);
        }
        state.stackedWidth = w;
        state.hadInput = false;
        return state.stacked = stacked;
    }

    int columns(RowData row, float w) {
        float wide = row.columnWidth;
        if (row.columns > 1 && row.count <= 64) {
            for (int i = 0; i < row.count; i++) {
                CellData cell = (CellData) row.cells.apply(i);
                if (!cell.name.isData()) wide = Math.max(wide, ui.width(cell.name.get()) + (cell.swatch == null ? 9 : 20));
            }
        }
        return Math.max(1, Math.min(row.columns, (int) ((w + 4) / (wide + 4))));
    }

    private boolean hasResetWord(RowData row) { return row.word && row.canReset() && row.kind != Kind.LINK; }

    private float optionWidth(RowData row, int i, float pad) { return ui.width(row.options.get(i).get()) + pad; }

    private float optionsWidth(RowData row, float pad) {
        float w = 0;
        for (int i = 0; i < row.options.size(); i++) w += optionWidth(row, i, pad);
        return w;
    }

    private boolean isBeside(RowData row, float w) { return optionsWidth(row, 6) <= w - sizes.name; }

    private static int lines(float[][] options) { return (int) options[options.length - 1][2] + 1; }

    /** For each option its x, its width and its line. */
    private float[][] optionsOf(RowData row, float w) {
        int n = row.options.size(), each = n, lines = 1;
        float pad = optionsWidth(row, 12) <= w ? 12 : 6;
        while (lines < n && !fits(row, each, pad, w)) each = (n + lines) / ++lines;
        float[][] places = new float[n][];
        for (int from = 0; from < n; from += each) {
            int to = Math.min(n, from + each);
            float sum = 0, x = 0;
            for (int i = from; i < to; i++) sum += optionWidth(row, i, pad);
            float spare = Math.max(0, w - sum) / (to - from);
            for (int i = from; i < to; i++) {
                float end = i == to - 1 ? w : Math.round(x + optionWidth(row, i, pad) + spare);
                places[i] = new float[] {x, end - x, from / each};
                x = end;
            }
        }
        return places;
    }

    private boolean fits(RowData row, int each, float pad, float w) {
        for (int from = 0; from < row.options.size(); from += each) {
            float sum = 0;
            for (int i = from; i < Math.min(row.options.size(), from + each); i++) sum += optionWidth(row, i, pad);
            if (sum > w) return false;
        }
        return true;
    }

    /** How many things in a row of fields and buttons the arrows reach. */
    static int count(RowData row) { return row.buttons.size() + (row.kind == Kind.FIELD ? 1 : 0); }

    private List<Item> items(RowData row, float w) {
        List<Item> items = new ArrayList<>();
        Item field = null;
        if (row.kind == Kind.FIELD) {
            field = new Item();
            field.w = 80;
            items.add(field);
        }
        for (Button button : row.buttons) {
            Item item = new Item();
            item.button = button;
            item.w = ui.buttonWidth(button.name().get());
            items.add(item);
        }
        float x = 0, y = 0;
        for (Item item : items) {
            if (x > 0 && x + item.w > w) {
                x = 0;
                y += CONTROL + 3;
            }
            item.x = x;
            item.y = y;
            x += item.w + 4;
        }
        if (field == null) return items;
        float used = 0;
        for (Item item : items) if (item.y == field.y && item != field) used += item.w + 4;
        for (Item item : items) if (item.y == field.y && item != field) item.x += w - used - field.w;
        field.w = w - used;
        return items;
    }

    private boolean isClash(RowData row) {
        String key = row.<String>value().get();
        return key != null && !uses.of(row, key).isEmpty();
    }

    private float soundName(float w) { return Math.round(sizes.tiny ? w * 0.42f : Math.min(w * 0.46f, 190)); }

    private float indent(RowData row) { return row.depth * 10 + (row.branch != null || row.depth > 0 ? 12 : 0); }

    private float actionWidth(RowData row) { return row.action == null ? 0 : ui.width(row.action.get()) + 6; }

    private boolean isStacked(RowData row, float w) {
        if (row.stacked != null) return row.stacked;
        return sizes.tiny && row.action != null || ui.width(row.name.get()) + indent(row) + (row.action == null ? 6 : 36) > soundName(w);
    }

    boolean isFocused(String id) { return state.byKey && state.region == State.Region.PAGE && id.equals(state.focus); }

    void draw(RowData row, float x, float y, float fullWidth, float h) {
        boolean cells = row.kind == Kind.CELLS, list = row.kind == Kind.FIELD || row.kind == Kind.BUTTONS || row.kind == Kind.PROBLEM;
        // Only whole rows.
        if (h <= 30 && !cells && y + h > ui.areaBottom()) return;
        boolean focused = isFocused(row.id), reset = row.canReset();
        float w = hasResetWord(row) ? fullWidth - RESET - 2 : fullWidth;
        resetRoom = reset && !row.word && (ui.over(x, y - 3, w, h + 7, null) || focused) ? RESET : 0;
        resetBelow = false;
        ui.keyed = focused && !cells;
        draw(row, x, y, w, h, x + sizes.name, w - sizes.name);
        ui.keyed = false;
        if (focused && !cells && !list) {
            ui.ring(x - 2, y, w + 4, Math.max(row.kind == Kind.COLOR ? CONTROL : h, CONTROL + (resetBelow ? 4 : 0)));
        }
        if (reset) mark(row, x, y, fullWidth);
    }

    /** The technical name under the name, and the name too when it was cut. */
    private void detail(String detail, String name, float x, float y, float w, float h, boolean focused) {
        if (detail != null && (focused || ui.over(x, y, w, h, null))) ui.tip(ui.width(name) > w ? name + "  " + detail : detail, x, y, h);
    }

    private void draw(RowData row, float x, float y, float w, float h, float controlX, float controlWidth) {
        switch (row.kind) {
            case HEADING:
            case NOTE:
                ui.text(row.name.get(), x, y, w, h, Role.QUIET);
                break;
            case FACT:
                ui.text(row.name.get(), x, y, sizes.name - 5, h, Role.QUIET);
                ui.text(row.text.get(), controlX, y, controlWidth, h, Role.QUIET);
                break;
            case TOGGLE:
                toggle(row, x, y, w, h, controlX);
                break;
            case CHOICE:
                choice(row, x, y, w, controlX, controlWidth);
                break;
            case DROPDOWN:
                dropdown(row, x, y, w, controlX, controlWidth);
                break;
            case SLIDER:
                if (row.mute != null) sound(row, x, y, w, h);
                else slider(row, x, y, w, controlX, controlWidth);
                break;
            case COLOR:
                color(row, x, y, w, controlX);
                break;
            case FIELD:
            case BUTTONS:
            case PROBLEM:
                buttons(row, x, y, w);
                break;
            case KEY:
                key(row, x, y, w, controlX, controlWidth);
                break;
            case LINK:
                link(row, x, y, w, h);
                break;
            case FOLD:
                fold(row, x, y, w, h);
                break;
            case CELLS:
                cells(row, x, y, w);
                break;
            case MOD:
                mod(row, x, y, w, h);
                break;
            default:
                throw new AssertionError(row.kind);
        }
    }

    /** At the left of what the player changed. */
    private void mark(RowData row, float x, float y, float w) {
        ui.fill(x - 6, y + 2, 1, CONTROL - 4, Role.ACCENT);
        if (!row.word) return;
        String reset = Text.of("albedo.ui.reset").get();
        float wide = ui.width(reset) + 4, left = x + w - wide - (row.kind == Kind.LINK ? 6 : 0);
        Hit word = ui.hit(row.id + "#word", left, y, wide, CONTROL, (px, py) -> row.reset());
        word.spoken = sayReset(row);
        ui.text(reset, left + 4, y, wide, CONTROL, ui.over(word) ? Role.TEXT : Role.ACCENT);
    }

    private static String sayReset(RowData row) { return Ui.say("reset", row.name.get()); }

    /** The name, and the word Reset behind it: below a long name, so that the name stays whole. */
    private void name(RowData row, float x, float y, float w, float h, float room, float wordRight) {
        String name = row.name.get();
        String reset = Text.of("albedo.ui.reset").get();
        resetBelow = resetRoom > 0 && ui.width(name) > room - resetRoom && y + 20 <= ui.areaBottom();
        ui.text(row.name, x, y, resetBelow ? room : room - resetRoom, h, Role.TEXT);
        detail(row.detail, name, x, y, room, h, isFocused(row.id));
        if (resetBelow) resetWord(row, x + ui.width(reset) + 1, y + 12, 8);
        else resetWord(row, wordRight, y, h);
    }

    private void name(RowData row, float x, float y, float w, float h) { name(row, x, y, w, h, w, x + w); }

    private void resetWord(RowData row, float right, float y, float h) {
        if (resetRoom == 0) return;
        String reset = Text.of("albedo.ui.reset").get();
        float w = ui.width(reset) + 2;
        Hit hit = ui.hit(row.id + "#word", right - w, y, w, h, (px, py) -> row.reset());
        hit.spoken = sayReset(row);
        ui.text(reset, right - w, y, w, h, ui.over(hit) ? Role.TEXT : Role.QUIET, 0.5f);
    }

    private Hit rowHit(RowData row, String part, float x, float y, float w, float h, State.Point click) {
        Hit hit = ui.hit(row.id + part, x, y, w, h, click);
        hit.row = row.id;
        hit.spoken = spoken(row);
        return hit;
    }

    private void toggle(RowData row, float x, float y, float w, float h, float controlX) {
        boolean on = Boolean.TRUE.equals(row.<Boolean>value().get());
        Hit hit = rowHit(row, "", x, y - 2, w, h + 4, (px, py) -> row.<Boolean>value().set(!on));
        name(row, x, y, sizes.name - 5, h);
        ui.pill(controlX, y + 2, on, ui.over(hit));
    }

    private void choice(RowData row, float x, float y, float w, float controlX, float controlWidth) {
        boolean beside = isBeside(row, w);
        name(row, x, y, beside ? sizes.name - 5 : w, beside ? CONTROL : 9);
        float left = beside ? controlX : x, top = beside ? y : y + 13, wide = beside ? controlWidth : w;
        float[][] places = optionsOf(row, wide);
        for (int line = 0; line < lines(places); line++) ui.round(left, top + line * (CONTROL + 2), wide, CONTROL, Role.RAISED);
        for (int i = 0; i < places.length; i++) {
            int index = i;
            float px = left + places[i][0], py = top + places[i][2] * (CONTROL + 2), pw = places[i][1];
            Hit hit = rowHit(row, "/" + i, px, py, pw, CONTROL, (mx, my) -> row.choose(index));
            boolean on = i == row.chosen, hot = ui.over(hit);
            Text word = row.options.get(i);
            hit.spoken = Ui.say("choice", row.name.get(), word.get());
            if (on) ui.round(px + 0.5f, py + 0.5f, pw - 1, CONTROL - 1, Role.FILL);
            else if (hot) ui.round(px + 0.5f, py + 0.5f, pw - 1, CONTROL - 1, ui.theme.over(Role.RAISED, Role.HOVER));
            ui.text(word, px + 2, py, pw - 4, CONTROL, on ? Role.ON_FILL : hot ? Role.TEXT : Role.QUIET, 0.5f);
        }
    }

    /** In the column of the controls, or at the right of a name from outside that can be removed. */
    private void dropdown(RowData row, float x, float y, float w, float column, float columnWidth) {
        float wide = Math.min(DropDown.WIDTH, columnWidth), left = column;
        if (row.remove != null) {
            wide = Math.round(Math.min(DropDown.WIDTH, w * 0.45f));
            left = x + w - CONTROL - 3 - wide;
            ui.button(row.id + "#remove", Text.of("albedo.ui.remove").get(), Ui.Sign.REMOVE, x + w - CONTROL, y, row.remove);
        }
        name(row, x, y, left - x - 5, CONTROL);
        new DropDown(ui, row, left, y, wide).draw(rowHit(row, "", left, y, wide, CONTROL, (px, py) -> DropDown.open(state, row)));
    }

    private void slider(RowData row, float x, float y, float w, float controlX, float controlWidth) {
        name(row, x, y, sizes.name - 5, CONTROL);
        track(row, controlX, y, controlWidth - NUMBER_WIDTH - 4);
        number(row, x + w - NUMBER_WIDTH, y);
    }

    static void step(RowData row, double to) {
        double next = Math.round(to / row.step) * row.step;
        // Without the noise that adding up fractions makes.
        next = Math.round(next * 1e6) / 1e6;
        row.<Double>value().set(Math.max(row.min, Math.min(row.max, next)));
    }

    private static boolean isMuted(RowData row) { return row.mute != null && Boolean.TRUE.equals(row.mute.get()); }

    private static double valueOf(RowData row) {
        Double value = row.<Double>value().get();
        return value == null ? row.min : Math.max(row.min, Math.min(row.max, value));
    }

    private void track(RowData row, float x, float y, float w) {
        double size = row.max - row.min;
        State.Point go = (px, py) -> step(row, row.min + Math.max(0, Math.min(1, (px - x - 2) / (w - 4))) * size);
        Hit hit = rowHit(row, "#track", x, y, w, CONTROL, go);
        hit.drag = go;
        boolean hot = ui.over(hit), none = row.value().get() == null, muted = isMuted(row);
        // Nothing was changed in this row of many.
        boolean calm = row.mute != null && !none && !muted && !row.isChanged();
        float middle = y + CONTROL / 2f, knob = muted ? x : at(row, valueOf(row), x, w);
        ui.soft(x, middle - 1, w, 2, ui.color(Role.HOVER));
        if (none) return;
        float zero = row.min < 0 && row.max > 0 ? at(row, 0, x, w) + 2 : x;
        ui.fill(Math.min(zero, knob + 2), middle - 1, Math.abs(knob + 2 - zero), 2, calm ? Role.QUIET : Role.ACCENT);
        if (muted) ui.fill(at(row, valueOf(row), x, w) + 1.5f, middle - 3, 1, 6, Role.QUIET);
        ui.soft(knob, middle - 5, 4, 10, ui.color(hot ? Role.ACCENT : muted ? Role.ALERT : calm ? Role.QUIET : Role.TEXT));
    }

    private static float at(RowData row, double value, float x, float w) {
        return Math.round((x + (w - 4) * (value - row.min) / (row.max - row.min)) * 2) / 2f;
    }

    /** A click types the number. */
    private void number(RowData row, float x, float y) {
        String id = row.id + NUMBER;
        Double now = row.<Double>value().get();
        if (id.equals(state.start) || state.edit != null && state.edit.id.equals(id)) {
            Edit.Field field = new Edit.Field(now == null ? "" : Text.number(now).get(), "", false, typed -> {
                try {
                    step(row, Double.parseDouble(typed.trim().replace(',', '.').replace("%", "")));
                    return true;
                } catch (NumberFormatException noNumber) {
                    return false;
                }
            });
            ui.field(id, row.name.get(), field, x, y, NUMBER_WIDTH, CONTROL, cursor).row = row.id;
            return;
        }
        Hit hit = rowHit(row, NUMBER, x, y, NUMBER_WIDTH, CONTROL, (px, py) -> state.start = id);
        boolean hot = ui.over(hit);
        if (hot) ui.round(x, y, NUMBER_WIDTH + 2, CONTROL, Role.RAISED);
        String words = now == null || row.mixed ? Text.of("albedo.ui.mixed").get() : row.shown.apply(now).get();
        ui.text(words, x, y, NUMBER_WIDTH, CONTROL, hot ? Role.TEXT : Role.QUIET, 1);
    }

    private void sound(RowData row, float x, float y, float w, float h) {
        boolean stacked = isStacked(row, w), muted = isMuted(row);
        float left = x + row.depth * 10, textX = x + indent(row), nameEnd = stacked ? x + w : x + soundName(w), rowHeight = stacked ? 11 : CONTROL;
        float controlX = stacked ? textX : nameEnd, controlY = stacked ? y + 11 : y, action = actionWidth(row);
        boolean near = ui.over(x, y - 3, w, h + 6, null) || isFocused(row.id), hot = false;
        Runnable click = row.act != null ? row.act : row.turn;
        if (click != null) {
            Hit hit = rowHit(row, "", left, y, nameEnd - left - 4, rowHeight, (px, py) -> click.run());
            hot = ui.over(hit);
            if (hot) ui.round(left - 2, y, nameEnd - left - 2, rowHeight, Role.HOVER);
        }
        if (row.branch != null) ui.sign(row.branch ? Ui.Sign.DOWN : Ui.Sign.OPEN, left, y, 7, rowHeight, ui.color(Role.QUIET));
        name(row, textX, y, 0, rowHeight, nameEnd - textX - 6 - action, nameEnd - action - 6);
        if (row.action != null && (near || row.actionAlways)) {
            Role role = row.actionAlways ? Role.ACCENT : hot ? Role.TEXT : Role.QUIET;
            ui.text(row.action.get(), nameEnd - action - 4, y, action, rowHeight, role, 1);
        }
        float muteX = x + w - MUTE + 2, numberX = x + w - MUTE - NUMBER_WIDTH - 2;
        track(row, controlX, controlY, numberX - 6 - controlX);
        number(row, numberX, controlY);
        Hit mute = rowHit(row, "#mute", muteX, controlY, MUTE - 2, CONTROL, (px, py) -> row.mute.set(!muted));
        String word = Text.of(muted ? "albedo.ui.muted" : "albedo.ui.mute").get();
        mute.spoken = Ui.say("button", word);
        boolean over = ui.over(mute);
        if (over) ui.round(muteX, controlY, MUTE - 2, CONTROL, Role.HOVER);
        ui.text(word, muteX, controlY, MUTE - 3, CONTROL, muted ? Role.ALERT : over ? Role.TEXT : Role.QUIET, 1);
    }

    private static int rgbOf(RowData row) {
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

    private void color(RowData row, float x, float y, float w, float controlX) {
        boolean open = row.id.equals(state.color);
        int rgb = rgbOf(row);
        name(row, x, y, sizes.name - 5, CONTROL);
        String code = rgb < 0 ? "" : String.format("#%06X", rgb);
        Edit.Field field = new Edit.Field(code, row.words(), false, typed -> {
            Integer read = Hsv.read(typed);
            if (read != null) setRgb(row, read);
            return read != null;
        });
        ui.field(row.id + HEX, row.name.get(), field, controlX + 24, y, 58, CONTROL, cursor).row = row.id;
        Hit hit = rowHit(row, "#open", controlX, y, 24, CONTROL, (px, py) -> turnColor(row));
        int line = open ? ui.color(Role.ACCENT) : ui.color(ui.over(hit) ? Role.TEXT : Role.LINE);
        ui.box(controlX, y, 22, CONTROL, line, rgb < 0 ? ui.color(Role.RAISED) : OPAQUE | rgb);
        if (!row.plain) palette(row, rgb, controlX + 90, y, x + w);
        if (open) square(row, sizes.tiny ? x : controlX, y + CONTROL + 5, x, w);
    }

    void turnColor(RowData row) {
        boolean open = row.id.equals(state.color);
        state.color = open ? null : row.id;
        state.hsv = null;
        state.reveal = row.id;
    }

    private void palette(RowData row, int rgb, float x, float y, float right) {
        int each = 12, n = Math.min(PALETTE.length, (int) ((right - x + 3) / each));
        if (n <= 3) return;
        for (int i = 0; i < n; i++) {
            int color = PALETTE[i];
            float left = x + i * each;
            Hit hit = rowHit(row, "#p" + i, left - 1, y, each, CONTROL, (px, py) -> setRgb(row, color));
            hit.spoken = Ui.say("color", row.name.get(), String.format("#%06X", color));
            if (ui.over(hit) || color == rgb) ui.frame(left - 1.5f, y + 1, 12, 12, ui.color(Role.TEXT), ui.t);
            ui.frame(left - ui.t, y + 2.5f - ui.t, 9 + 2 * ui.t, 9 + 2 * ui.t, ui.color(Role.LINE), ui.t);
            ui.fill(left, y + 2.5f, 9, 9, OPAQUE | color);
        }
    }

    private void square(RowData row, float x, float y, float rowX, float rowWidth) {
        float w = rowX + rowWidth - x;
        state.hsv = Hsv.of(Math.max(0, rgbOf(row)), state.hsv);
        Hsv hsv = state.hsv;
        State.Point go = (px, py) -> {
            float saturation = Math.max(0, Math.min(1, (px - x) / (w - 1))), value = 1 - Math.max(0, Math.min(1, (py - y) / (SQUARE - 1)));
            put(row, new Hsv(state.hsv.hue, saturation, value));
        };
        Hit hit = rowHit(row, "#square", x, y, w, SQUARE, go);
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
        if (!row.opacity) return;
        RowData alpha = alphaOf(row);
        float top = y + SQUARE + 5 + HUE + sizes.gap;
        resetRoom = 0;
        slider(alpha, rowX, top, rowWidth, rowX + sizes.name, rowWidth - sizes.name);
        if (isFocused(alpha.id)) ui.ring(rowX - 2, top, rowWidth + 4, CONTROL);
    }

    private void put(RowData row, Hsv next) {
        state.hsv = next;
        setRgb(row, next.rgb());
    }

    private void hue(RowData row, float x, float y, float w) {
        State.Point go = (px, py) -> {
            put(row, new Hsv(Math.max(0, Math.min(1, (px - x - 2) / (w - 4))) * 359 / 360, state.hsv.saturation, state.hsv.value));
        };
        Hit hit = rowHit(row, "#hue", x, y, w, HUE, go);
        hit.drag = go;
        float middle = y + HUE / 2f, knob = Math.round((x + (w - 4) * Math.min(1, state.hsv.hue * 360 / 359)) * 2) / 2f;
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
        Row row = Row.slider(Text.of("albedo.ui.opacity"), percent, 0, 100, 1).id(color.id + ALPHA).shown(Text::percent);
        return (RowData) row;
    }

    private void buttons(RowData row, float x, float y, float w) {
        float left = x, room = w;
        if (row.kind == Kind.PROBLEM) {
            float used = ui.text(row.name.get(), x, y, w, CONTROL, Role.ALERT) + 12;
            left += used;
            room -= used;
        }
        List<Item> items = items(row, room);
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            float itemX = left + item.x, itemY = y + item.y;
            String id = row.id + "/" + i;
            Hit hit;
            if (item.button == null) hit = ui.field(id, row.name.get(), fieldOf(row), itemX, itemY, item.w, CONTROL, cursor);
            else hit = ui.button(id, item.button.name().get(), item.button.isRed(), itemX, itemY, item.w, item.button.action());
            if (row.kind == Kind.PROBLEM) hit.spoken = Ui.say("link", row.name.get(), item.button.name().get());
            hit.row = row.id;
            hit.sub = i;
            if (isFocused(row.id) && state.sub == i) ui.ring(itemX, itemY, item.w, CONTROL);
        }
    }

    static Edit.Field fieldOf(RowData row) {
        Value<String> value = row.value();
        String now = value.get();
        Edit.Field field = new Edit.Field(now == null ? "" : now, row.name.get(), row.live, text -> {
            if (!row.valid.test(text)) return false;
            value.set(text);
            return true;
        });
        field.enter = row.enter;
        return field;
    }

    private void key(RowData row, float x, float y, float w, float controlX, float controlWidth) {
        boolean waits = state.waiting != null && state.waiting.id.equals(row.id);
        String key = row.<String>value().get(), word = waits ? Text.of("albedo.ui.press").get() : keyWords(row);
        List<String> clash = key == null ? Collections.emptyList() : uses.of(row, key);
        float wide = Math.max(44, ui.width(word) + 13);
        Hit hit = rowHit(row, "", controlX, y, wide, CONTROL, (px, py) -> state.waiting = waits ? null : row);
        name(row, x, y, controlX - x - 5, CONTROL);
        if (waits) ui.box(controlX, y, wide, CONTROL, ui.color(Role.ACCENT), ui.color(Role.RAISED));
        else ui.round(controlX, y, wide, CONTROL, ui.over(hit) ? Role.HOVER : Role.RAISED);
        Role role = !clash.isEmpty() ? Role.ALERT : key != null && !waits ? Role.TEXT : Role.QUIET;
        ui.text(word, controlX + 3, y, wide - 6, CONTROL, role, 0.5f);
        if (clash.isEmpty()) return;
        String also = Text.of("albedo.ui.also", String.join(", ", clash)).get();
        boolean isLong = ui.width(also) > controlWidth;
        ui.text(also, isLong ? x : controlX, y + CONTROL + 2, isLong ? w : controlWidth, 9, Role.ALERT);
    }

    private String keyWords(RowData row) {
        String key = row.<String>value().get();
        return key == null ? Text.of("albedo.ui.none").get() : uses.name(key);
    }

    private void link(RowData row, float x, float y, float w, float h) {
        boolean hidden = row.swatch != null && row.swatch.isHidden();
        float word = row.word && row.canReset() ? ui.width(Text.of("albedo.ui.reset").get()) + 12 : 0;
        Hit hit = rowHit(row, "", x, y, w - word, h + 2, row.open == null ? null : (px, py) -> row.open.run());
        boolean hot = row.open != null && ui.over(hit);
        ui.round(x, y, w, h, hot ? Role.HOVER : Role.RAISED);
        float textX = x + 6, right = x + w - 6 - word;
        if (row.open != null) {
            ui.sign(row.isOpen ? Ui.Sign.DOWN : Ui.Sign.OPEN, right - 6, y, 6, h, ui.color(hot ? Role.TEXT : Role.QUIET));
            right -= 13;
        }
        if (row.swatch != null) {
            ui.swatch(x + 4, y + 3, row.swatch);
            textX = x + 17;
        }
        String value = row.text == null ? "" : row.text.get();
        float wide = value.isEmpty() ? 0 : ui.width(value), room = right - textX - (wide > 0 && wide < 90 ? wide + 8 : 0) - resetRoom;
        float used = ui.text(row.name, textX, y, room, h, hidden ? Role.QUIET : Role.TEXT);
        detail(row.detail, row.name.get(), textX, y, room, h, isFocused(row.id));
        float valueRoom = right - textX - used - 8;
        resetWord(row, right - (wide > 0 ? Math.min(wide, valueRoom - resetRoom) + 8 : 0), y, h);
        if (wide > 0) ui.text(row.text, textX + used + 8, y, valueRoom, h, Role.QUIET, 1);
    }

    private void fold(RowData row, float x, float y, float w, float h) {
        Hit hit = rowHit(row, "", x, y, w, h, (px, py) -> folds.apply(row).run());
        if (ui.over(hit)) ui.round(x - 3, y, w + 6, h, Role.HOVER);
        ui.sign(row.isOpen ? Ui.Sign.DOWN : Ui.Sign.OPEN, x, y, 7, h, ui.color(Role.QUIET));
        float used = ui.text(row.name.get(), x + 12, y, w, h, Role.TEXT), room = w - used - 24;
        if (row.isOpen) return;
        List<String> words = new ArrayList<>();
        if (row.text != null) words.add(row.text.get());
        else for (RowData inner : row.rows) if (inner.isChanged()) words.add(inner.name.get() + " " + inner.words());
        // Only whole ones.
        while (words.size() > 1 && ui.width(String.join(", ", words)) > room) words.remove(words.size() - 1);
        if (!words.isEmpty()) ui.text(String.join(", ", words), x + used + 24, y, room, h, Role.QUIET, 1);
    }

    private void cells(RowData row, float x, float y, float w) {
        int columns = columns(row, w);
        float gap = 4, wide = (float) Math.floor((w - gap * (columns - 1)) / columns), each = CONTROL + 2;
        for (int i = 0; i < row.count; i++) {
            float left = x + i % columns * (wide + gap), top = y + i / columns * each;
            if (top + CONTROL > ui.areaBottom()) break;
            if (top >= ui.areaTop()) cell(row, i, left, top, wide, each);
        }
    }

    private void cell(RowData row, int i, float x, float y, float w, float h) {
        CellData cell = (CellData) row.cells.apply(i);
        Hit hit = rowHit(row, "/" + i, x, y, w, h, (px, py) -> cell.action.run());
        hit.sub = i;
        String name = cell.name.get(), note = cell.note == null ? "" : ui.cut(cell.note.get(), w * 0.45f);
        hit.spoken = Ui.say(cell.chosen ? "chosen" : "button", name);
        boolean hot = ui.over(hit), focused = isFocused(row.id) && state.sub == i;
        if (cell.chosen || hot || !row.plain) ui.round(x, y, w, CONTROL, cell.chosen ? Role.FILL : hot ? Role.HOVER : Role.RAISED);
        float textX = x + 6;
        if (cell.swatch != null) {
            ui.swatch(x + 4, y + 3, cell.swatch);
            textX = x + 17;
        }
        float room = x + w - textX - 3, noteRoom = note.isEmpty() ? 0 : ui.width(note) + 6;
        ui.keyed = focused;
        Role role = cell.chosen ? Role.ON_FILL : cell.quiet ? Role.QUIET : Role.TEXT;
        Image picture = cell.drawn == null ? null : cell.drawn.draw(ui.scale(), (int) ((room - noteRoom) * ui.scale()));
        if (picture == null) ui.text(cell.name, textX, y, room - noteRoom, CONTROL, role);
        else ui.picture("cell" + state.indexOf(row.id) + "/" + i, picture, name, textX, y, room - noteRoom, CONTROL, ui.color(role));
        ui.keyed = false;
        detail(cell.detail, name, x, y, w, CONTROL, focused);
        if (!note.isEmpty()) ui.text(note, textX, y, room - 2, CONTROL, cell.chosen ? Role.ON_FILL : Role.QUIET, 1);
        if (focused) ui.ring(x, y, w, CONTROL);
    }

    /** A mod on the home page: the name opens it, the switch turns it on and off. */
    private void mod(RowData row, float x, float y, float w, float h) {
        Boolean on = row.value() == null ? null : row.<Boolean>value().get();
        float switchWidth = on == null ? 0 : 46, right = x + w;
        Hit hit = rowHit(row, "", x, y, w - switchWidth, h, (px, py) -> row.open.run());
        if (ui.over(hit)) ui.round(x, y, w - switchWidth, h, Role.HOVER);
        ui.text(row.name, x + 8, y, w - switchWidth - 12, h, Boolean.FALSE.equals(on) ? Role.QUIET : Role.TEXT);
        if (on == null) return;
        Hit turn = rowHit(row, "#on", right - switchWidth, y, switchWidth, h, (px, py) -> row.<Boolean>value().set(!on));
        ui.pill(right - 24, y + 4, on, ui.over(turn));
    }

    /** "Outline, slider, 20%". */
    String spoken(RowData row) {
        String name = row.name.get();
        switch (row.kind) {
            case TOGGLE:
            case MOD:
                return row.value() == null ? Ui.say("button", name) : Ui.say("switch", name, row.words());
            case CHOICE:
                return Ui.say("choice", name, row.words());
            case DROPDOWN:
                boolean inList = row.id.equals(state.list) && state.listAt < row.options.size();
                return Ui.say("choice", name, inList ? row.options.get(state.listAt).get() : row.words());
            case SLIDER:
                return Ui.say("slider", name, row.words());
            case COLOR:
                return Ui.say("color", name, row.words());
            case KEY:
                boolean waits = state.waiting != null && state.waiting.id.equals(row.id);
                return waits ? Text.of("albedo.ui.press").get() : Ui.say("key", name, keyWords(row));
            case FOLD:
                return Ui.say(row.isOpen ? "open" : "closed", name);
            case CELLS:
            case FIELD:
            case BUTTONS:
            case PROBLEM:
                Hit part = state.hit(row.id + "/" + state.sub);
                return part == null ? name : part.spoken;
            default:
                return row.text == null ? Ui.say("button", name) : Ui.say("link", name, row.text.get());
        }
    }
}

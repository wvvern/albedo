// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;
import dev.albedo.settingsui.internal.draw.Shapes.Corner;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.menu.State.Over;
import dev.albedo.settingsui.internal.theme.Theme;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;

/** What lies over the page: menus, a field with a button, the color picker, and the note at the bottom. */
final class Popovers {
    private static final float EDGE = 1, PADDING = 4, ENTRY = 34, ENTRY_GAP = 2, ENTRY_PADDING = 10, LINE = 2, LEAST = 168, CHECK = 14;
    private static final float FORM = 270, FORM_PADDING = 12, FORM_GAP = 10, LINES = 90, ERROR_GAP = 4, ERROR_ICON_GAP = 6;
    private static final float BELOW = 6, FREE = 8, FREE_BESIDE = 10, POINTER = 2;
    private static final float TIP = 26.8f, TIP_PADDING = 8, TIP_TOP = 5, TIP_BESIDE = 10, LEAST_TIP = 40;
    private static final float WHEEL = 36;

    private final MenuView view;
    private final Ui ui;
    private final State state;
    private final Fields fields;
    /** Draws what is open. */
    private Runnable open;

    Popovers(MenuView view, Ui ui, Fields fields) {
        this.view = view;
        this.ui = ui;
        this.state = ui.state;
        this.fields = fields;
    }

    /** A part says what opens with it. */
    void offer(String owner, Runnable draw) { if (!ui.disabled && state.over != null && state.over.owner.equals(owner)) open = draw; }

    void draw() {
        ui.cover();
        if (state.over != null && open == null) state.closeOver();
        if (state.over != null) {
            ui.tip = null;
            // A press beside it only closes it.
            ui.hit("outside", 0, 0, ui.sizes.width, ui.sizes.height, view::closeOver).hasFocus = false;
            open.run();
            state.over.isNew = false;
        }
    }

    /** Where it opens, and a part that takes the mouse from what is below. It stays there, whatever the page under it does. */
    private float[] place(float w, float h, boolean beside) {
        Over over = state.over;
        float[] size = {w, h};
        if (over.isNew || over.sizes != ui.sizes || !Arrays.equals(size, over.size)) over.at = find(w, h, beside);
        float[] at = over.at;
        over.sizes = ui.sizes;
        over.size = size;
        over.box = new float[] {at[0], at[1], at[0] + w, at[1] + h};
        ui.popup(at[0], at[1], w, h);
        ui.hit("over", at[0], at[1], w, h, (Runnable) null).hasFocus = false;
        return at;
    }

    private float[] find(float w, float h, boolean beside) {
        Sizes s = ui.sizes;
        Over over = state.over;
        Hit at = state.hit(over.anchor);
        float left, top;
        if (over.pointer != null || at == null) {
            float[] pointer = over.pointer == null ? new float[] {s.x, s.y} : over.pointer;
            left = Math.min(pointer[0] + POINTER, s.x + s.w - w - FREE);
            top = Math.min(pointer[1] + POINTER, s.y + s.h - h - FREE);
        } else if (beside) {
            left = at.x - w - FREE;
            top = Math.min(at.y - FREE, s.y + s.h - h - FREE_BESIDE);
        } else {
            left = Math.min(at.x + at.w - w, s.x + s.w - w - FREE_BESIDE);
            float below = at.y + at.h + BELOW, above = at.y - h - BELOW;
            // The first page can be so low that a menu hangs out of it.
            float first = view.isHome() ? 0 : s.y, last = view.isHome() ? s.height : s.y + s.h;
            top = below + h < last - FREE ? below : above > first + FREE ? above : last - h - FREE_BESIDE;
        }
        left = Math.max(s.x + FREE, left);
        top = Math.max(view.isHome() ? FREE : s.y + FREE, top);
        return new float[] {left, top};
    }

    void popup(Popup popup) {
        if (!popup.isMenu()) {
            form(popup);
            return;
        }
        Over over = state.over;
        List<Button> entries = popup.entries();
        Button inner = over.entry < 0 || over.entry >= entries.size() ? null : entries.get(over.entry);
        if (inner != null && inner.popup() != null) {
            popup(inner.popup().get());
            return;
        }
        menu(entries, index -> {
            Button entry = entries.get(index);
            if (entry.popup() == null) {
                view.closeOver();
                entry.action().run();
            } else {
                over.entry = index;
                over.error = null;
                over.errorFor = null;
                over.isNew = true;
            }
        });
    }

    void options(List<Text> names, int chosen, IntConsumer choose) {
        List<Button> entries = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) entries.add(Button.of(names.get(i), () -> { }).chosen(i == chosen));
        menu(entries, index -> {
            view.closeOver();
            choose.accept(index);
        });
    }

    void reset(Runnable reset) {
        popup(Popup.menu(Button.of(Text.of("albedo.ui.reset"), reset).icon(Icon.RESET)));
    }

    private void menu(List<Button> entries, IntConsumer choose) {
        float wide = LEAST, high = 2 * (EDGE + PADDING) - ENTRY_GAP;
        int first = 0;
        for (int i = 0; i < entries.size(); i++) {
            Button entry = entries.get(i);
            float icon = entry.icon() == null ? 0 : Sizes.ICON + ENTRY_PADDING, check = entry.isChosen() ? CHECK + ENTRY_PADDING : 0;
            wide = Math.max(wide, 2 * (EDGE + PADDING + ENTRY_PADDING) + icon + check + ui.width(entry.name(), Weight.TEXT) + 1);
            high += ENTRY + ENTRY_GAP + (hasLine(entries, i) ? 2 * LINE + 1 + ENTRY_GAP : 0);
            if (entry.isChosen()) first = i;
        }
        float most = (view.isHome() ? ui.sizes.height : ui.sizes.h) - 2 * FREE, shown = Math.min(high, most);
        float w = Math.min(wide, ui.sizes.w - 2 * FREE);
        float[] at = place(w, shown, false);
        Over over = state.over;
        if (over.isNew) {
            state.focus = state.reveal = "menu/" + first;
            over.scroll = 0;
        }
        over.scroll = Math.max(0, Math.min(high - shown, over.scroll));
        float x = at[0] + EDGE + PADDING, y = at[1] + EDGE + PADDING - over.scroll;
        float[] before = ui.area(at[0] + EDGE, at[1] + EDGE, w - 2 * EDGE, shown - 2 * EDGE);
        for (int i = 0; i < entries.size(); i++) {
            if (hasLine(entries, i)) {
                ui.c.line(at[0] + EDGE, y + LINE, w - 2 * EDGE, ui.theme.line);
                y += 2 * LINE + 1 + ENTRY_GAP;
            }
            entry(entries.get(i), i, x, y, w - 2 * (EDGE + PADDING), choose);
            y += ENTRY + ENTRY_GAP;
        }
        if (high > shown) {
            ui.thumb(at[0] + w - EDGE - 2 * ui.c.pixel(), at[1] + EDGE + PADDING, shown - 2 * (EDGE + PADDING), high, over.scroll, high - shown,
                ui.theme.faint(Theme.TRACK));
        }
        ui.leave(before);
    }

    private static boolean hasLine(List<Button> entries, int index) { return index > 0 && entries.get(index).hasGap(); }

    private void entry(Button entry, int index, float x, float y, float w, IntConsumer choose) {
        boolean isOff = entry.isOff();
        Hit hit = ui.hit("menu/" + index, x, y, w, ENTRY, isOff ? null : () -> choose.accept(index));
        hit.group = "menu";
        hit.hasFocus = !isOff;
        hit.spoken = Ui.say(entry.isChosen() ? "chosen" : "button", entry.name().get());
        boolean over = ui.over(hit), down = over && ui.state.down;
        if (!isOff && down) ui.c.shapes.box(x, y, w, ENTRY, Corner.KEY, ui.theme.sunk);
        else if (!isOff && over) ui.c.shapes.box(x, y, w, ENTRY, Corner.KEY, ui.theme.control);
        ui.c.fade(isOff ? Ui.OFF : 1);
        float at = x + ENTRY_PADDING, end = x + w - ENTRY_PADDING;
        if (entry.icon() != null) {
            ui.icon(entry.icon(), at, y, ENTRY, Sizes.ICON, entry.isRed() ? ui.theme.bad : ui.theme.faint);
            at += Sizes.ICON + ENTRY_PADDING;
        }
        if (entry.isChosen()) {
            end -= CHECK;
            ui.icon(Icon.CHECK, end, y, ENTRY, CHECK, ui.theme.faint);
            end -= ENTRY_PADDING;
        }
        ui.text(entry.name(), Weight.TEXT, at, y, end - at + 1, ENTRY, entry.isRed() ? ui.theme.bad : ui.theme.ink);
        ui.c.unfade();
    }

    void wheel(float by) { if (state.over != null) state.over.scroll += by * WHEEL; }

    private void form(Popup popup) {
        if (state.over.error != null && state.edit != null && !state.edit.text.equals(state.over.errorFor)) {
            state.over.error = null;
            state.over.errorFor = null;
        }
        float field = popup.hasLines() ? LINES : Sizes.FIELD, w = FORM, inside = w - 2 * (FORM_PADDING + EDGE);
        boolean hasError = state.over.error != null;
        float errorH = hasError ? Writer.LINE + ERROR_GAP : 0;
        float[] at = place(w, 2 * (FORM_PADDING + EDGE) + field + errorH + FORM_GAP + Sizes.CONTROL, false);
        float x = at[0] + EDGE + FORM_PADDING, y = at[1] + EDGE + FORM_PADDING;
        String id = "form/text";
        Edit.Field text = new Edit.Field(popup.first(), false, popup.hasLines() ? Edit.LONG : Edit.SHORT, typed -> {
            if (popup.check() != null) {
                Text problem = popup.check().apply(typed);
                if (problem != null) {
                    if (state.over != null) {
                        state.over.error = problem.get();
                        state.over.errorFor = typed;
                        view.host.game.say(state.over.error);
                    }
                    return false;
                }
            } else if (!popup.take().test(typed)) {
                return false;
            }
            view.closeOver();
            return true;
        });
        if (state.over.isNew) {
            state.edit = new Edit(id, text);
            state.focus = id;
        }
        if (popup.hasLines()) fields.lines(id, popup.hint().get(), text, x, y, inside, field);
        else fields.line(id, popup.hint().get(), null, popup.hint().get(), text, x, y, inside);
        if (hasError) {
            float errY = y + field + ERROR_GAP;
            ui.icon(Icon.ALERT, x, errY, Writer.LINE, Sizes.ICON, ui.theme.bad);
            ui.text(state.over.error, true, Weight.SMALL, x + Sizes.ICON + ERROR_ICON_GAP, errY, inside - Sizes.ICON - ERROR_ICON_GAP,
                Writer.LINE, ui.theme.bad, 0);
        }
        float button = ui.buttonWidth(popup.name(), null, false);
        ui.button("form/take", null, popup.name(), false, true, x + inside - button, y + field + errorH + FORM_GAP, button, () -> {
            if (state.edit != null) text.put.test(state.edit.text);
        });
    }

    void color(Value<Integer> value, boolean isSeeThrough) {
        ColorPicker picker = new ColorPicker(ui, fields, value, isSeeThrough);
        float[] at = place(ColorPicker.WIDTH, picker.height(), true);
        picker.draw(at[0], at[1]);
    }

    /** A name that was cut, or a technical one, beside the mouse. */
    void tip() {
        Hit part = ui.tipOf;
        Sizes s = ui.sizes;
        float maxW = Math.max(LEAST_TIP, s.w - 2 * FREE);
        float w = Math.min(maxW, ui.width(ui.tip, Weight.SMALL) + 2 * TIP_PADDING);
        boolean beside = ui.isTipBeside;
        float x = Math.max(s.x + FREE, Math.min(s.x + s.w - w - FREE, beside ? part.x + part.w + TIP_BESIDE : part.x));
        float y = beside ? part.y + (part.h - TIP) / 2 : part.y + part.h + BELOW;
        if (y + TIP > s.y + s.h - FREE && !beside) y = part.y - BELOW - TIP;
        ui.c.shapes.shadow(x, y, w, TIP, Corner.KEY, 4, 2, 8, -2, Theme.NEAR_POPUP);
        ui.ground(x, y, w, TIP, Corner.KEY, ui.grounds.popup);
        ui.c.shapes.border(x, y, w, TIP, Corner.KEY, ui.theme.edge, ui.theme.top);
        float[] before = ui.area(x + TIP_PADDING, y, w - 2 * TIP_PADDING, TIP);
        ui.c.writer.write(ui.tip, Weight.SMALL, x + TIP_PADDING, y + TIP_TOP, ui.theme.quiet);
        ui.leave(before);
    }

    /** With Move up and Move down at the top, for a thing in a list that has an order. */
    static Popup ordered(Popup popup, int index, int count, IntConsumer move) {
        List<Button> all = new ArrayList<>();
        if (index > 0) all.add(Button.of(Text.of("albedo.ui.up"), () -> move.accept(index - 1)).icon(Icon.UP));
        if (index < count - 1) all.add(Button.of(Text.of("albedo.ui.down"), () -> move.accept(index + 1)).icon(Icon.DOWN));
        all.addAll(popup.entries());
        return Popup.menu(Collections.unmodifiableList(all));
    }

}

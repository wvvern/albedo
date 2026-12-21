// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Value;
import dev.albedo.settingsui.internal.draw.Shapes.Corner;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.menu.RowPlan.Place;
import dev.albedo.settingsui.internal.page.ControlData;
import dev.albedo.settingsui.internal.page.RowData;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Draws a row: its name, its controls, and the menu to reset it. */
final class Rows {
    private static final float NAME_SIZE = 15, SAMPLE_SIZE = 20;

    private final MenuView view;
    private final Ui ui;
    private final Controls controls;
    private final Popovers over;
    /** The room at the right that the parts of the rows leave free, for a scroll bar. */
    float aside;

    Rows(MenuView view, Ui ui, Controls controls, Popovers over) {
        this.view = view;
        this.ui = ui;
        this.controls = controls;
        this.over = over;
    }

    /** Where a thing stands in its list, and how to move it. */
    static final class Order {
        final int index, count;
        /** One of the things is chosen, so the others are quieter. */
        final boolean picks;
        final IntConsumer move;

        Order(int index, int count, boolean picks, IntConsumer move) {
            this.index = index;
            this.count = count;
            this.picks = picks;
            this.move = move;
        }
    }

    float behind(RowData row) { return aside + (row.inside == null ? 0 : RowPlan.behind(row)); }

    float height(RowData row, Place place, float w, boolean hasLine) {
        return new RowPlan(row, place, w - behind(row), ui, controls).height(hasLine);
    }

    /** h: with the divider above it. order: null for a row that has none. */
    void draw(RowData row, Place place, Order order, float x, float y, float w, float h, boolean hasLine) {
        RowPlan plan = new RowPlan(row, place, w - behind(row), ui, controls);
        float lineH = hasLine ? ui.c.pixel() : 0;
        float top = y + lineH, high = Math.max(0, h - lineH);
        if (hasLine) ui.rowLine(x, y, w);
        Hit whole = ui.hit(row.id + "/row", x, y, w, h, (Runnable) null);
        whole.hasFocus = false;
        boolean disabled = row.isDisabled();
        int toggle = disabled || place == Place.MODS || place == Place.BAR ? -1 : toggle(row);
        if (toggle >= 0) tap(row, toggle, whole, plan, place, top, high);
        else if (place == Place.LIST && !disabled && ui.over(whole)) ui.rowGround(whole.x, top, whole.w, high, half(ui.theme.line));
        name(row, place, order != null && order.picks, plan, x, plan.nameTop(top, high), plan.nameHeight(high));
        List<Hit> made = drawControls(row, plan, place, order, x, top, high, disabled);
        if (disabled) {
            for (Hit hit : made) hit.disable();
            String reason = row.disabledReason.get();
            if (!reason.isEmpty()) ui.tip(reason, x, top, w, high);
            return;
        }
        // The switch was made just now.
        if (toggle >= 0) for (Hit hit : made) if (hit.id.equals(row.id + "/" + toggle)) whole.spoken = hit.spoken;
        more(row, whole, made);
    }

    private List<Hit> drawControls(RowData row, RowPlan plan, Place place, Order order, float x, float top, float high, boolean disabled) {
        int first = ui.state.hits.size();
        boolean wasDisabled = ui.disabled;
        if (disabled) {
            ui.disabled = true;
            ui.c.fade(Ui.OFF);
        }
        try {
            for (int i = 0; i < plan.x.length; i++) {
                Control control = row.controls.get(i);
                if (plan.w[i] <= 0) continue;
                controls.draw(order == null ? control : ordered(control, order), row.id + "/" + i, row.name, row.quiet, place == Place.BAR,
                    x + plan.x[i], controlTop(row, plan, place, i, top, high), plan.w[i]);
            }
        } finally {
            if (disabled) {
                ui.c.unfade();
                ui.disabled = wasDisabled;
            }
        }
        return ui.state.hits.subList(first, ui.state.hits.size());
    }

    /** The only switch of a row, or -1. */
    private static int toggle(RowData row) {
        int found = -1;
        for (int i = 0; i < row.controls.size(); i++) {
            if (!Controls.isToggle(row.controls.get(i))) continue;
            if (found >= 0) return -1;
            found = i;
        }
        return found;
    }

    /** A click beside the other controls turns the switch. */
    private void tap(RowData row, int toggle, Hit whole, RowPlan plan, Place place, float top, float high) {
        String id = row.id + "/" + toggle;
        whole.tap = () -> {
            ui.state.focus = id;
            controls.turn((ControlData) row.controls.get(toggle), id);
        };
        boolean isFree = row.inside == null || !ui.over(whole.x, top, plan.nameX - RowPlan.BEFORE_NAME, high);
        for (int i = 0; i < plan.x.length; i++) {
            if (i != toggle && plan.w[i] > 0) isFree &= !ui.over(whole.x + plan.x[i], controlTop(row, plan, place, i, top, high), plan.w[i],
                Controls.height(row.controls.get(i)));
        }
        Hit pressed = ui.state.down ? ui.state.pressed : null;
        boolean isLit = ui.over(whole) || pressed != null && pressed.id.equals(id);
        if (isLit && isFree) ui.rowGround(whole.x, top, whole.w, high, half(ui.theme.line));
    }

    private static int half(int argb) { return (argb >>> 25) << 24 | argb & 0xFFFFFF; }

    private static float controlTop(RowData row, RowPlan plan, Place place, int index, float top, float high) {
        boolean isChip = place == Place.GRID && index == 0 && plan.x[0] < plan.nameX;
        return plan.controlTop(top, high, isChip ? plan.w[0] : Controls.height(row.controls.get(index)));
    }

    private static boolean isMore(Control control) {
        if (!(control instanceof Button)) return false;
        Button button = (Button) control;
        return button.isSmall() && button.icon() == Icon.MORE && button.popup() != null;
    }

    /** The menu of a thing in an ordered list begins with Move up and Move down. */
    private static Control ordered(Control control, Order order) {
        if (!isMore(control)) return control;
        Button button = (Button) control;
        return Button.opens(button.name(), () -> Popovers.ordered(button.popup().get(), order.index, order.count, order.move)).small(Icon.MORE);
    }

    /** The right button: the menu of the dots, else that to reset what differs from the usual. The key Delete does the same for a control. */
    private void more(RowData row, Hit whole, List<Hit> parts) {
        for (int i = 0; i < row.controls.size(); i++) {
            if (!isMore(row.controls.get(i))) continue;
            String dots = row.id + "/" + i;
            whole.more = () -> view.openOver(dots, dots);
            return;
        }
        List<Value<?>> changed = new ArrayList<>();
        for (Control control : row.controls) {
            Value<?> value = control instanceof ControlData ? ((ControlData) control).value() : null;
            if (value != null && value.isChanged()) changed.add(value);
        }
        if (changed.isEmpty()) return;
        String owner = row.id + "/reset";
        over.offer(owner, () -> over.reset(() -> changed.forEach(Value::reset)));
        whole.more = () -> view.openOver(owner, null);
        for (Hit part : parts) part.more = () -> view.openOver(owner, part.id);
    }

    private void name(RowData row, Place place, boolean picks, RowPlan plan, float left, float y, float h) {
        float x = left + plan.nameX, w = plan.nameW;
        if (place == Place.MODS) modIcon(row, left + RowPlan.BEFORE_MOD, y, h);
        if (place == Place.LIST && row.chosen) ui.icon(Icon.CHECK, left + 12, y, h, Sizes.ICON, ui.theme.ink);
        if (row.name == null) return;
        if (row.inside != null) arrow(row, x - RowPlan.BEFORE_NAME - Sizes.SMALL_BUTTON, y, h);
        boolean isOver = opens(row, x, y, w, h), isChosen = picks && row.chosen;
        int ink = nameInk(row, place, picks, isChosen, isOver);
        float iconUsed = leadingIcon(row, plan, x, y, h, ink);
        x += iconUsed;
        w = Math.max(0, w - iconUsed);
        float extra = plan.nameExtra();
        boolean twoLine = extra > 0;
        float line = twoLine ? Writer.LINE : h, top = twoLine ? y + (h - Writer.LINE - extra) / 2 : y;
        Weight weight = nameWeight(isChosen || place == Place.MODS, row.italic);
        float words = picture(row.drawn, NAME_SIZE, x, top, w, line, ink) ? w : ui.text(row.name, weight, x, top, w, line, ink);
        if (row.subtitle != null) ui.text(row.subtitle, Weight.SMALL, x, top + Writer.LINE, w, RowPlan.SUBTITLE, ui.theme.quiet);
        if (row.sample != null) {
            picture(row.sample, SAMPLE_SIZE, x, top + Writer.LINE + (row.subtitle != null ? RowPlan.SUBTITLE : 0), w, RowPlan.SAMPLE, ui.theme.ink);
        }
        if (!row.isDisabled()) {
            if (row.detail != null) ui.tipBeside(row.detail, x, top, w, line, words);
            else if (row.tip != null) ui.tip(row.tip.get(), x, top, w, line);
        }
    }

    private static Weight nameWeight(boolean strong, boolean italic) {
        if (italic) return strong ? Weight.STRONG_ITALIC : Weight.ITALIC;
        return strong ? Weight.STRONG : Weight.TEXT;
    }

    private int nameInk(RowData row, Place place, boolean picks, boolean isChosen, boolean isOver) {
        if (row.wrong) return ui.theme.bad;
        boolean faded = row.isDisabled() || place == Place.FOOT || row.quiet && !hasSlider(row) || row.sample != null
            || picks && !isChosen && !isOver;
        return faded ? ui.theme.quiet : ui.theme.ink;
    }

    private float leadingIcon(RowData row, RowPlan plan, float x, float y, float h, int ink) {
        if (plan.iconRoom() <= 0) return 0;
        ui.icon(row.isDisabled() ? Icon.LOCK : row.icon, x, y, h, Sizes.ICON, row.isDisabled() ? ui.theme.faint : ink);
        return plan.iconRoom();
    }

    private void modIcon(RowData row, float x, float y, float h) {
        float size = RowPlan.MOD_ICON, inside = 28, scale = ui.c.scale();
        Image picture = row.picture == null ? null : row.picture.apply(Math.round(size * scale));
        if (picture != null) {
            float left = x + (size - picture.width / scale) / 2, top = y + (h - picture.height / scale) / 2;
            ui.c.shapes.inside(left, top, picture.width / scale, picture.height / scale, Corner.KEY, () -> ui.c.image(picture, left, top, -1));
            return;
        }
        ui.raised(x, y + (h - size) / 2, size, size, Corner.KEY, ui.theme.control);
        ui.icon(row.icon, x + (size - inside) / 2, y, h, inside, ui.theme.quiet);
    }

    private void arrow(RowData row, float x, float y, float h) {
        boolean isOpen = !row.isDisabled() && view.isOpen(row);
        Icon icon = isOpen ? Icon.DOWN : Icon.RIGHT;
        Hit hit = ui.iconButton(row.id + "/inside", icon, null, x, y + (h - Sizes.SMALL_BUTTON) / 2, ui.theme.quiet,
            row.isDisabled() ? null : () -> view.turnInside(row));
        hit.spoken = Ui.say(isOpen ? "open" : "closed", row.name.get());
    }

    /** The name opens the row, but with a switch only the arrow does. Returns whether the mouse is on a name that does. */
    private boolean opens(RowData row, float x, float y, float w, float h) {
        if (row.isDisabled()) return false;
        Runnable open = row.inside == null ? row.open : toggle(row) < 0 ? () -> view.turnInside(row) : null;
        if (open == null) return false;
        Hit hit = ui.hit(row.id, x, y, w, h, open);
        // The arrow before it does the same.
        hit.hasFocus = row.inside == null;
        // Free of the lines between the rows and of the words.
        hit.ringX = 6;
        hit.ringY = -4;
        hit.spoken = Ui.say(row.chosen ? "chosen" : "button", row.name.get());
        return ui.over(hit);
    }

    private static boolean hasSlider(RowData row) { return row.controls.stream().anyMatch(Controls::isWide); }

    /** What the mod drew, in the middle of a line. Returns false while there is nothing. Nobody asks the mod for what is out of view. */
    private boolean picture(Row.Drawn drawn, float size, float x, float y, float w, float h, int argb) {
        if (drawn != null && !ui.isSeen(y, h)) return true;
        Image image = drawn == null ? null : drawn.draw(Math.round(size * ui.c.scale()), Math.round(w * ui.c.scale()));
        if (image == null) return false;
        float[] before = ui.area(x, y - h, w, 3 * h);
        ui.c.image(image, x, y + (h - image.height / ui.c.scale()) / 2, argb);
        ui.leave(before);
        return true;
    }
}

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

final class Rows {
    private static final float NAME_SIZE = 15, SAMPLE_SIZE = 20, SAMPLE = 26;

    private final MenuView view;
    private final Ui ui;
    private final Controls controls;
    private final Popovers over;
    float aside;

    Rows(MenuView view, Ui ui, Controls controls, Popovers over) {
        this.view = view;
        this.ui = ui;
        this.controls = controls;
        this.over = over;
    }

    static final class Order {
        final int index, count;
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

    float height(RowData row, Place place, float width, boolean hasLine) {
        return new RowPlan(row, place, width - behind(row), ui, controls).height(hasLine);
    }

    void draw(RowData row, Place place, Order order, float x, float y, float width, float height, boolean hasLine) {
        RowPlan plan = new RowPlan(row, place, width - behind(row), ui, controls);
        float top = hasLine ? y + 1 : y, high = hasLine ? height - 1 : height;
        if (hasLine) ui.rowLine(x, y, width);
        Hit whole = ui.hit(row.id + "/row", x, y, width, height, (Runnable) null);
        whole.hasFocus = false;
        int toggle = place == Place.MODS || place == Place.BAR ? -1 : toggle(row);
        if (toggle >= 0) tap(row, toggle, whole, plan, place, top, high);
        name(row, place, order != null && order.picks, plan, x, plan.nameTop(top, high), plan.nameHeight(high));
        int first = ui.state.hits.size();
        for (int i = 0; i < plan.x.length; i++) {
            Control control = row.controls.get(i);
            if (plan.w[i] <= 0) continue;
            controls.draw(order == null ? control : ordered(control, order), row.id + "/" + i, row.name, row.quiet, place == Place.BAR, x + plan.x[i],
                controlTop(row, plan, place, i, top, high), plan.w[i]);
        }
        List<Hit> made = ui.state.hits.subList(first, ui.state.hits.size());
        if (toggle >= 0) for (Hit hit : made) if (hit.id.equals(row.id + "/" + toggle)) whole.spoken = hit.spoken;
        more(row, whole, made);
    }

    private static int toggle(RowData row) {
        int found = -1;
        for (int i = 0; i < row.controls.size(); i++) {
            if (!Controls.isToggle(row.controls.get(i))) continue;
            if (found >= 0) return -1;
            found = i;
        }
        return found;
    }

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

    private static Control ordered(Control control, Order order) {
        if (!isMore(control)) return control;
        Button button = (Button) control;
        return Button.opens(button.name(), () -> Popovers.ordered(button.popup().get(), order.index, order.count, order.move)).small(Icon.MORE);
    }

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

    private void name(RowData row, Place place, boolean picks, RowPlan plan, float left, float y, float height) {
        float x = left + plan.nameX, width = plan.nameW;
        if (place == Place.MODS) modIcon(row, left + RowPlan.BEFORE_MOD, y, height);
        if (place == Place.LIST && row.chosen) ui.icon(Icon.CHECK, left + 12, y, height, Sizes.ICON, ui.theme.ink);
        if (row.name == null) return;
        if (row.inside != null) arrow(row, x - RowPlan.BEFORE_NAME - Sizes.SMALL_BUTTON, y, height);
        boolean isOver = opens(row, x, y, width, height), isChosen = picks && row.chosen;
        boolean isFaded = place == Place.FOOT || row.quiet && !hasSlider(row) || row.sample != null || picks && !isChosen && !isOver;
        int ink = row.wrong ? ui.theme.bad : isFaded ? ui.theme.quiet : ui.theme.ink;
        if (plan.iconRoom() > 0) ui.icon(row.icon, x, y, height, Sizes.ICON, ink);
        x += plan.iconRoom();
        width -= plan.iconRoom();
        float line = row.sample == null ? height : Writer.LINE, top = row.sample == null ? y : y + (height - Writer.LINE - SAMPLE) / 2;
        Weight weight = isChosen || place == Place.MODS ? Weight.STRONG : Weight.TEXT;
        float words = picture(row.drawn, NAME_SIZE, x, top, width, line, ink) ? width : ui.text(row.name, weight, x, top, width, line, ink);
        if (row.sample != null) picture(row.sample, SAMPLE_SIZE, x, top + Writer.LINE, width, SAMPLE, ui.theme.ink);
        if (row.detail != null) ui.tipBeside(row.detail, x, top, width, line, words);
    }

    private void modIcon(RowData row, float x, float y, float height) {
        float size = RowPlan.MOD_ICON, inside = 28, scale = ui.painter.scale();
        Image picture = row.picture == null ? null : row.picture.apply(Math.round(size * scale));
        if (picture != null) {
            float left = x + (size - picture.width / scale) / 2, top = y + (height - picture.height / scale) / 2;
            ui.painter.shapes.inside(left, top, picture.width / scale, picture.height / scale, Corner.KEY,
                () -> ui.painter.image(picture, left, top, -1));
            return;
        }
        ui.raised(x, y + (height - size) / 2, size, size, Corner.KEY, ui.theme.control);
        ui.icon(row.icon, x + (size - inside) / 2, y, height, inside, ui.theme.quiet);
    }

    private void arrow(RowData row, float x, float y, float height) {
        boolean isOpen = view.isOpen(row);
        Icon icon = isOpen ? Icon.DOWN : Icon.RIGHT;
        Hit hit = ui.iconButton(row.id + "/inside", icon, null, x, y + (height - Sizes.SMALL_BUTTON) / 2, ui.theme.quiet,
            () -> view.turnInside(row));
        hit.spoken = Ui.say(isOpen ? "open" : "closed", row.name.get());
    }

    private boolean opens(RowData row, float x, float y, float width, float height) {
        Runnable open = row.inside == null ? row.open : toggle(row) < 0 ? () -> view.turnInside(row) : null;
        if (open == null) return false;
        Hit hit = ui.hit(row.id, x, y, width, height, open);
        hit.hasFocus = row.inside == null;
        hit.ringX = 6;
        hit.ringY = -4;
        hit.spoken = Ui.say(row.chosen ? "chosen" : "button", row.name.get());
        return ui.over(hit);
    }

    private static boolean hasSlider(RowData row) { return row.controls.stream().anyMatch(Controls::isWide); }

    private boolean picture(Row.Drawn drawn, float size, float x, float y, float width, float height, int argb) {
        if (drawn != null && !ui.isSeen(y, height)) return true;
        Image image = drawn == null ? null : drawn.draw(Math.round(size * ui.painter.scale()), Math.round(width * ui.painter.scale()));
        if (image == null) return false;
        float[] before = ui.area(x, y - height, width, 3 * height);
        ui.painter.image(image, x, y + (height - image.height / ui.painter.scale()) / 2, argb);
        ui.leave(before);
        return true;
    }
}

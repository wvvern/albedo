// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Canvas.Role;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.menu.State.Hit;
import dev.albedo.settingsui.internal.page.RowData;

/** A button with the chosen name, which opens a list over the page. A long list scrolls. */
final class DropDown {
    static final int WIDTH = 120;
    private static final int CONTROL = Sizes.CONTROL, ROWS = 8;

    private final Ui ui;
    private final State state;
    private final RowData row;
    private final float x, y, w;

    DropDown(Ui ui, RowData row, float x, float y, float w) {
        this.ui = ui;
        this.state = ui.state;
        this.row = row;
        this.x = x;
        this.y = y;
        this.w = w;
    }

    static void open(State state, RowData row) {
        state.list = row.id;
        state.listAt = Math.max(0, row.chosen);
        state.listTop = 0;
        state.listFollows = true;
    }

    void draw(Hit hit) {
        if (row.options.isEmpty() && row.id.equals(state.list)) state.closeList();
        boolean open = row.id.equals(state.list), hot = open || ui.over(hit);
        if (open) ui.box(x, y, w, CONTROL, ui.color(Role.ACCENT), ui.color(Role.RAISED));
        else ui.round(x, y, w, CONTROL, hot ? Role.HOVER : Role.RAISED);
        Text chosen = row.chosen < 0 ? Text.of("albedo.ui.mixed") : row.options.get(row.chosen);
        ui.text(chosen, x + 6, y, w - 22, CONTROL, Role.TEXT);
        ui.sign(Ui.Sign.DOWN, x + w - 14, y, 10, CONTROL, ui.color(hot ? Role.TEXT : Role.QUIET));
        if (open) ui.list(this::list);
    }

    /** Under its row, or above it where there is more room. */
    private void list() {
        int all = row.options.size();
        float below = ui.sizes.bottom - 4 - (y + CONTROL + 2), above = y - 2 - ui.sizes.top - 4;
        boolean up = below < Math.min(all, 4) * CONTROL + 4 && above > below;
        int n = Math.max(1, Math.min(Math.min(all, ROWS), (int) ((up ? above : below) - 4) / CONTROL));
        float h = n * CONTROL + 4, top = up ? y - 2 - h : y + CONTROL + 2, bar = all > n ? 6 : 0, each = w - 4 - bar;
        state.listAt = Math.min(state.listAt, all - 1);
        if (state.listFollows) state.listTop = Math.max(state.listAt - n + 1, Math.min(state.listAt, state.listTop));
        state.listFollows = false;
        state.listTop = Math.max(0, Math.min(all - n, state.listTop));
        state.listBox = ui.hit("list", x, top, w, h, null);
        ui.box(x, top, w, h, ui.theme.opaque(Role.LINE), ui.theme.opaque(Role.RAISED));
        for (int i = state.listTop; i < state.listTop + n; i++) {
            int index = i;
            float rowY = top + 2 + (i - state.listTop) * CONTROL;
            Text word = row.options.get(i);
            Hit hit = ui.hit("list/" + i, x + 2, rowY, each, CONTROL, (px, py) -> {
                state.closeList();
                row.choose(index);
            });
            boolean on = i == row.chosen, hot = ui.over(hit) || state.byKey && i == state.listAt;
            hit.spoken = Ui.say(on ? "chosen" : "button", word.get());
            if (on) ui.round(x + 2, rowY, each, CONTROL, hot ? Role.FILL_HOVER : Role.FILL);
            else if (hot) ui.round(x + 2, rowY, each, CONTROL, ui.theme.over(Role.RAISED, Role.HOVER));
            ui.text(word, x + 6, rowY, each - 8, CONTROL, on ? Role.ON_FILL : Role.TEXT);
        }
        if (bar == 0) return;
        float span = h - 4, knob = Math.max(8, Math.round(span * n / all));
        Hit hit = ui.hit("list#bar", x + w - 7, top + 2, 6, span, (px, py) -> {
            state.listTop = Math.round((py - top - 2 - knob / 2) / (span - knob) * (all - n));
        });
        hit.drag = hit.click;
        ui.soft(x + w - 5, top + 2 + Math.round((span - knob) * state.listTop / (all - n)), 2, knob, ui.color(ui.over(hit) ? Role.TEXT : Role.QUIET));
    }
}

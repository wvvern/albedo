// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.internal.draw.Shapes.Corner;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;

/** Places for text: what they show, the cursor, and the mouse in them. */
final class Fields {
    private static final float PADDING = 11, INSIDE = 2, LINES_PADDING = 8, CURSOR = 1;

    private final Ui ui;
    private final State state;
    /** Whether the cursor shows now, as it blinks. */
    private final boolean cursor;

    Fields(Ui ui, boolean cursor) {
        this.ui = ui;
        this.state = ui.state;
        this.cursor = cursor;
    }

    private Edit open(Hit hit, Edit.Field field) {
        Edit edit = state.edit != null && state.edit.id.equals(hit.id) ? state.edit : null;
        if (edit != null) edit.field = field;
        ui.over(hit);
        boolean used = edit != null || state.byKey && hit.id.equals(state.focus);
        ui.c.shapes.box(hit.x, hit.y, hit.w, hit.h, Corner.KEY, ui.theme.sunk);
        if (used) ui.c.shapes.border(hit.x, hit.y, hit.w, hit.h, Corner.KEY, ui.theme.ring, ui.theme.ring);
        return edit;
    }

    /** One line. name: for the narrator. icon: may be null. */
    void line(String id, String name, Icon icon, String hint, Edit.Field field, float x, float y, float w) {
        float lead = icon == null ? 0 : Sizes.ICON + Sizes.NEAR, left = x + PADDING + lead + INSIDE, room = w - 2 * (PADDING + INSIDE) - lead;
        Hit hit = ui.hit(id, x, y, w, Sizes.FIELD, (px, py) -> begin(id, field, px - left));
        hit.spoken = field.value.isEmpty() ? Ui.say("empty_field", name) : Ui.say("field", name, field.value);
        hit.isField = true;
        Edit edit = open(hit, field);
        if (icon != null) ui.icon(icon, x + PADDING, y, hit.h, Sizes.ICON, ui.theme.faint);
        String all = shown(field, edit == null ? field.value : edit.text);
        if (all.isEmpty()) ui.text(hint, false, Weight.TEXT, left, y, room, hit.h, ui.theme.faint, 0);
        else if (edit == null) ui.text(all, true, Weight.TEXT, left, y, room, hit.h, ui.theme.ink, 0);
        if (edit == null) return;
        // The text moves so that the cursor is always in the field.
        edit.scroll = Math.max(Math.min(edit.scroll, width(all.substring(0, edit.at))), width(all.substring(0, edit.at)) - room);
        float[] before = ui.area(left - CURSOR, y, room + 2 * CURSOR, hit.h);
        float start = left - edit.scroll, top = y + (hit.h - Writer.LINE) / 2;
        if (edit.all) ui.c.fill(start, top, width(all), Writer.LINE, ui.theme.ring);
        if (!all.isEmpty()) ui.c.writer.write(all, Weight.TEXT, start, top, ui.theme.ink);
        if (cursor) ui.c.cursor(start + width(all.substring(0, edit.at)), top + 1, Writer.LINE - 2, ui.theme.ink);
        ui.leave(before);
    }

    /** A long text that was pasted: its first lines. */
    void lines(String id, String hint, Edit.Field field, float x, float y, float w, float h) {
        Hit hit = ui.hit(id, x, y, w, h, () -> begin(id, field, Float.MAX_VALUE));
        hit.spoken = Ui.say("empty_field", hint);
        hit.isField = true;
        Edit edit = open(hit, field);
        String all = edit == null ? field.value : edit.text;
        float left = x + PADDING, top = y + LINES_PADDING, room = w - 2 * PADDING;
        if (all.isEmpty()) ui.text(hint, false, Weight.TEXT, left, top, room, Writer.LINE, ui.theme.faint, 0);
        if (edit != null && all.isEmpty() && cursor) ui.c.cursor(left, top + 1, Writer.LINE - 2, ui.theme.ink);
        for (int from = 0; from < all.length() && top + Writer.LINE < y + h; top += Writer.LINE) {
            int to = from + fitting(all, from, room);
            ui.c.writer.write(all.substring(from, to), Weight.TEXT, left, top, ui.theme.ink);
            from = to;
        }
    }

    private int fitting(String all, int from, float room) {
        float wide = 0;
        int count = 0;
        while (from + count < all.length() && (wide += width(all.substring(from + count, from + count + 1))) <= room) count++;
        return Math.max(1, count);
    }

    private static String shown(Edit.Field field, String text) { return field.isCode ? Writer.code(text) : text; }

    private float width(String text) { return ui.width(text, Weight.TEXT); }

    /** x: where the mouse is in the text. */
    private void begin(String id, Edit.Field field, float x) {
        boolean isOpen = state.edit != null && state.edit.id.equals(id);
        if (!isOpen) state.edit = new Edit(id, field);
        Edit edit = state.edit;
        float inText = x + edit.scroll;
        int at = 0;
        String all = shown(field, edit.text);
        while (at < all.length() && width(all.substring(0, at + 1)) - width(all.substring(at, at + 1)) / 2 < inText) at++;
        edit.moveTo(at);
    }
}

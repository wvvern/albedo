// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.internal.draw.Shapes.Corner;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;

import java.util.ArrayList;
import java.util.List;

/** Places for text: what they show, the cursor, and the mouse in them. */
final class Fields {
    private static final float PADDING = 11, INSIDE = 2, LINES_PADDING = 8, CURSOR = 1;
    private static final int SELECTION_ALPHA = 0x59;

    private final Ui ui;
    private final State state;
    /** Whether the cursor shows now, as it blinks. */
    private final boolean cursor;

    Fields(Ui ui, boolean cursor) {
        this.ui = ui;
        this.state = ui.state;
        this.cursor = cursor;
    }

    private boolean active(Edit edit) {
        return edit != null && (!state.byKey || state.focus == null || edit.id.equals(state.focus));
    }

    private Edit open(Hit hit, Edit.Field field) {
        Edit edit = state.edit != null && state.edit.id.equals(hit.id) ? state.edit : null;
        if (ui.disabled) {
            if (edit != null) state.edit = null;
            ui.c.shapes.box(hit.x, hit.y, hit.w, hit.h, Corner.KEY, ui.theme.sunk);
            return null;
        }
        if (edit != null) edit.field = field;
        boolean hovered = ui.over(hit);
        boolean used = active(edit) || state.byKey && hit.id.equals(state.focus);
        ui.c.shapes.box(hit.x, hit.y, hit.w, hit.h, Corner.KEY, ui.theme.sunk);
        if (used) ui.c.shapes.border(hit.x, hit.y, hit.w, hit.h, Corner.KEY, ui.theme.ring, ui.theme.ring);
        else if (hovered) ui.c.shapes.border(hit.x, hit.y, hit.w, hit.h, Corner.KEY, ui.theme.edge, ui.theme.top);
        return edit;
    }

    private int selectionColor() { return SELECTION_ALPHA << 24 | ui.theme.accent & 0xFFFFFF; }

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
        float caret = width(all.substring(0, edit.at));
        edit.scroll = Math.max(Math.min(edit.scroll, caret), caret - room);
        float[] before = ui.area(left - CURSOR, y, room + 2 * CURSOR, hit.h);
        float start = left - edit.scroll, top = y + (hit.h - Writer.LINE) / 2;
        if (edit.hasSelection()) {
            float selX0 = start + width(all.substring(0, edit.selStart()));
            float selX1 = start + width(all.substring(0, edit.selEnd()));
            ui.c.fill(selX0, top, Math.max(ui.c.pixel(), selX1 - selX0), Writer.LINE, selectionColor());
        }
        if (!all.isEmpty()) ui.c.writer.write(all, Weight.TEXT, start, top, ui.theme.ink);
        if (cursor && active(edit)) ui.c.cursor(start + caret, top + 1, Writer.LINE - 2, ui.theme.ink);
        ui.leave(before);
    }

    /** A long text that was pasted: wrapped lines with live caret, selection, and auto-scroll. */
    void lines(String id, String hint, Edit.Field field, float x, float y, float w, float h) {
        Hit hit = ui.hit(id, x, y, w, h, () -> begin(id, field, Float.MAX_VALUE));
        hit.spoken = Ui.say("empty_field", hint);
        hit.isField = true;
        Edit edit = open(hit, field);
        String all = edit == null ? field.value : edit.text;
        float left = x + PADDING, innerTop = y + LINES_PADDING, room = w - 2 * PADDING, innerH = h - 2 * LINES_PADDING;
        boolean showCursor = active(edit) && cursor;
        float[] before = ui.area(left - CURSOR, innerTop, room + 2 * CURSOR, innerH);
        try {
            if (all.isEmpty()) {
                ui.text(hint, false, Weight.TEXT, left, innerTop, room, Writer.LINE, ui.theme.faint, 0);
                if (showCursor) ui.c.cursor(left, innerTop + 1, Writer.LINE - 2, ui.theme.ink);
                return;
            }
            List<int[]> spans = new ArrayList<>();
            int caretLine = 0;
            float caretX = 0;
            for (int from = 0; from < all.length();) {
                int to = from + fitting(all, from, room);
                if (edit != null && edit.at >= from && (edit.at < to || to == all.length())) {
                    caretLine = spans.size();
                    caretX = width(all.substring(from, edit.at));
                }
                spans.add(new int[] {from, to});
                from = to;
            }
            if (edit != null) {
                float caretY = caretLine * Writer.LINE;
                edit.scroll = Math.max(0, Math.max(Math.min(edit.scroll, caretY), caretY + Writer.LINE - innerH));
            }
            boolean hasSel = edit != null && edit.hasSelection();
            int selStart = hasSel ? edit.selStart() : -1, selEnd = hasSel ? edit.selEnd() : -1;
            float top = innerTop - (edit == null ? 0 : edit.scroll);
            for (int idx = 0; idx < spans.size(); idx++, top += Writer.LINE) {
                if (top + Writer.LINE <= innerTop) continue;
                if (top >= innerTop + innerH) break;
                int from = spans.get(idx)[0], to = spans.get(idx)[1];
                if (hasSel && selEnd > from && selStart < to) {
                    float sx0 = left + width(all.substring(from, Math.max(from, selStart)));
                    float sx1 = left + width(all.substring(from, Math.min(to, selEnd)));
                    ui.c.fill(sx0, top, Math.max(ui.c.pixel(), sx1 - sx0), Writer.LINE, selectionColor());
                }
                ui.c.writer.write(all.substring(from, to), Weight.TEXT, left, top, ui.theme.ink);
                if (showCursor && idx == caretLine) ui.c.cursor(left + caretX, top + 1, Writer.LINE - 2, ui.theme.ink);
            }
        } finally {
            ui.leave(before);
        }
    }

    private int fitting(String all, int from, float room) {
        int rem = all.length() - from, lo = 1, hi = 1;
        while (hi < rem && width(all.substring(from, from + hi)) <= room) {
            lo = hi;
            hi = Math.min(rem, hi * 2);
        }
        if (hi == rem && width(all.substring(from, from + rem)) <= room) return rem;
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (width(all.substring(from, from + mid)) <= room) lo = mid;
            else hi = mid - 1;
        }
        if (from + lo < all.length() && Character.isHighSurrogate(all.charAt(from + lo - 1))) lo = lo > 1 ? lo - 1 : Math.min(2, rem);
        return lo;
    }

    private static String shown(Edit.Field field, String text) { return field.isCode ? Writer.code(text) : text; }

    private float width(String text) { return ui.width(text, Weight.TEXT); }

    /** x: where the mouse is in the text. */
    private void begin(String id, Edit.Field field, float x) {
        boolean isOpen = state.edit != null && state.edit.id.equals(id);
        if (!isOpen) state.edit = new Edit(id, field);
        Edit edit = state.edit;
        String all = shown(field, edit.text);
        if (x == Float.MAX_VALUE) {
            edit.moveTo(all.length());
            return;
        }
        float inText = x + edit.scroll;
        int at = 0;
        while (at < all.length() && width(all.substring(0, at + 1)) - width(all.substring(at, at + 1)) / 2 < inText) at++;
        edit.moveTo(at);
    }
}

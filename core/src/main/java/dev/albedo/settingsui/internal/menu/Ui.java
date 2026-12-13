// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Canvas.Role;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Swatch;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.menu.State.Hit;
import dev.albedo.settingsui.internal.menu.State.Point;
import dev.albedo.settingsui.internal.port.Painter;
import dev.albedo.settingsui.internal.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/** The small parts that everything on the screen is made of. It draws, and it remembers what takes the mouse. */
final class Ui {
    static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;
    /** How far each row of pixels of a round corner stands back, in the finest lines. */
    private static final int[] SMALL = {1}, MIDDLE = {2, 1}, LARGE = {4, 2, 1, 1};
    private static final int LINE = 7;

    final Painter c;
    final Theme theme;
    final Sizes sizes;
    final State state;
    final float t;
    private final float mouseX, mouseY;
    /** Rectangles that look different under the mouse, and whether it was there. */
    private final List<float[]> watched = new ArrayList<>();
    private final List<Boolean> inside = new ArrayList<>();
    /** Nothing outside of these heights takes the mouse, while the rows of a page are drawn. */
    private float areaTop = Float.NEGATIVE_INFINITY, areaBottom = Float.POSITIVE_INFINITY;
    /** A text that was cut shows whole also without the mouse, when its row has the keyboard. */
    boolean keyed;
    /** The words that are drawn now are a name from outside. */
    private boolean isData;
    private boolean isDone;
    private Runnable ring = () -> { }, list, tip = () -> { };
    /** From here on, what takes the mouse belongs to the open list. */
    private int listFrom = Integer.MAX_VALUE;
    private final Hit listBox;

    Ui(Painter painter, Theme theme, Sizes sizes, State state, float mouseX, float mouseY) {
        this.c = painter;
        this.theme = theme;
        this.sizes = sizes;
        this.state = state;
        listBox = state.listBox;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        t = painter.thin();
    }

    int color(Role role) { return theme.color(role); }

    void fill(float x, float y, float w, float h, int argb) {
        if (w > 0 && h > 0) c.fill(x, y, x + w, y + h, argb);
    }

    void fill(float x, float y, float w, float h, Role role) { fill(x, y, w, h, color(role)); }

    /** No part is drawn twice, so the color may be see-through. */
    private void round(float x, float y, float w, float h, int argb, int[] steps) {
        for (int i = 0; i < steps.length; i++) {
            float n = steps[i] * t;
            fill(x + n, y + i * t, w - 2 * n, t, argb);
            fill(x + n, y + h - (i + 1) * t, w - 2 * n, t, argb);
        }
        fill(x, y + steps.length * t, w, h - 2 * steps.length * t, argb);
    }

    void round(float x, float y, float w, float h, int argb) { round(x, y, w, h, argb, MIDDLE); }

    void round(float x, float y, float w, float h, Role role) { round(x, y, w, h, color(role)); }

    void soft(float x, float y, float w, float h, int argb) { round(x, y, w, h, argb, SMALL); }

    /** For the menu itself and a switch. */
    void large(float x, float y, float w, float h, int argb) { round(x, y, w, h, argb, LARGE); }

    void box(float x, float y, float w, float h, int line, int inside) {
        fill(x + 2 * t, y, w - 4 * t, t, line);
        fill(x + 2 * t, y + h - t, w - 4 * t, t, line);
        fill(x, y + 2 * t, t, h - 4 * t, line);
        fill(x + w - t, y + 2 * t, t, h - 4 * t, line);
        for (float edge : new float[] {x + t, x + w - 2 * t}) {
            fill(edge, y + t, t, t, line);
            fill(edge, y + h - 2 * t, t, t, line);
        }
        fill(x + 2 * t, y + t, w - 4 * t, t, inside);
        fill(x + 2 * t, y + h - 2 * t, w - 4 * t, t, inside);
        fill(x + t, y + 2 * t, w - 2 * t, h - 4 * t, inside);
    }

    void frame(float x, float y, float w, float h, int argb, float thick) {
        fill(x + thick, y, w - 2 * thick, thick, argb);
        fill(x + thick, y + h - thick, w - 2 * thick, thick, argb);
        fill(x, y + thick, thick, h - 2 * thick, argb);
        fill(x + w - thick, y + thick, thick, h - 2 * thick, argb);
    }

    void line(float x, float y, float w) { fill(x, y, w, t, Role.LINE); }

    int scale() { return c.scale(); }

    float width(String text) { return c.textWidth(text) - 1; }

    String cut(String text, float room) {
        if (width(text) <= room) return text;
        for (int n = text.length(); n > 0; n = text.offsetByCodePoints(n, -1)) {
            String part = text.substring(0, n).trim() + "...";
            if (width(part) <= room) return part;
        }
        return "";
    }

    /** One line in the middle of a height. align: 0 left, 0.5 middle, 1 right. Returns its width. */
    float text(String text, float x, float y, float w, float h, int argb, float align) {
        String part = cut(text, w);
        float wide = width(part);
        if (!text.isEmpty()) {
            float left = x + Math.max(0, w - wide) * align, top = y + (h - LINE) / 2;
            c.text(part, left, top, argb);
            if (!isDone && top < areaBottom && top + LINE > areaTop) state.labels.add(new State.Label(part, text, isData, left, top, wide));
        }
        if (!part.equals(text) && (keyed || over(x, y, w, h, null))) tip(text, x, y, h);
        return wide;
    }

    float text(String text, float x, float y, float w, float h, Role role) { return text(text, x, y, w, h, color(role), 0); }

    float text(String text, float x, float y, float w, float h, Role role, float align) { return text(text, x, y, w, h, color(role), align); }

    float text(Text words, float x, float y, float w, float h, Role role) { return text(words, x, y, w, h, role, 0); }

    float text(Text words, float x, float y, float w, float h, Role role, float align) {
        isData = words.isData();
        float wide = text(words.get(), x, y, w, h, role, align);
        isData = false;
        return wide;
    }

    /** A name that the mod drew, in place of its words. */
    void picture(String id, Image image, String name, float x, float y, float w, float h, int argb) {
        float wide = (float) image.width / c.scale(), high = (float) image.height / c.scale();
        c.clip(x, Math.max(y, areaTop), x + w, Math.min(y + h, areaBottom));
        c.image(id, image, x, y + (h - high) / 2, wide, high, argb);
        c.unclip();
        state.labels.add(new State.Label(name, name, true, x, y + (h - LINE) / 2, Math.min(w, wide)));
        if (wide > w && (keyed || over(x, y, w, h, null))) tip(name, x, y, h);
    }

    enum Sign { UP, DOWN, OPEN, REMOVE }

    private void dot(float x, float y, int argb) { fill(x - 0.5f, y - 0.5f, 1, 1, argb); }

    void sign(Sign sign, float x, float y, float w, float h, int argb) {
        float middleX = x + w / 2, middleY = y + h / 2;
        int steps = Math.round(2.5f / t);
        for (int i = -steps; i <= steps; i++) {
            float a = i * t, b = Math.abs(a) - 1.25f;
            if (sign == Sign.UP) dot(middleX + a, middleY + b, argb);
            else if (sign == Sign.DOWN) dot(middleX + a, middleY - b, argb);
            else if (sign == Sign.OPEN) dot(middleX - b, middleY + a, argb);
            else {
                dot(middleX + a, middleY + a, argb);
                if (i != 0) dot(middleX + a, middleY - a, argb);
            }
        }
    }

    void backArrow(float x, float y, float w, float h, int argb) {
        float middleX = x + w / 2, middleY = y + h / 2, tip = middleX - 4;
        int steps = Math.round(3.5f / t);
        for (int i = 0; i <= steps; i++) {
            dot(tip + i * t, middleY - i * t, argb);
            if (i > 0) dot(tip + i * t, middleY + i * t, argb);
        }
        fill(tip, middleY - 0.5f, 9, 1, argb);
    }

    void swatch(float x, float y, Swatch swatch) {
        float size = 8, edge = 2 * t;
        fill(x, y, size, size, theme.opaque(Role.LINE));
        fill(x + edge, y + edge, size - 2 * edge, size - 2 * edge, swatch.argb() != 0 ? swatch.argb() : theme.opaque(Role.RAISED));
        if (swatch.isHidden()) for (float i = edge; i < size - edge - 0.5f; i += t) fill(x + i, y + i, 1, 1, Role.ALERT);
    }

    void tip(String text, float x, float y, float h) {
        if (state.down) return;
        tip = () -> {
            float w = width(text) + 8, below = y + h + 2, top = below + 13 > sizes.height ? y - 15 : below;
            float left = Math.max(2, Math.min(sizes.width - w - 2, x - 3));
            box(left, top, w, 13, theme.opaque(Role.LINE), theme.opaque(Role.RAISED));
            text(text, left + 4, top, w, 13, Role.TEXT);
        };
    }

    void ring(float x, float y, float w, float h) {
        float from = areaTop, to = areaBottom;
        state.ring = new float[] {x - 1.5f, y - 1.5f, x + w + 1.5f, y + h + 1.5f};
        ring = () -> {
            c.clip(0, Math.max(0, from), sizes.width, Math.min(sizes.height, to));
            frame(x - 1.5f, y - 1.5f, w + 3, h + 3, color(Role.TEXT), t);
            c.unclip();
        };
    }

    /** The open list of a row. */
    void list(Runnable draw) { list = draw; }

    /** What lies over everything else. Returns false when the list moved, so that all must be drawn again around its new place. */
    boolean finish() {
        isDone = true;
        ring.run();
        listFrom = watched.size();
        if (list == null) state.closeList();
        else list.run();
        tip.run();
        Hit now = state.listBox;
        return now == listBox || now != null && listBox != null && now.y == listBox.y && now.h == listBox.h;
    }

    void area(float top, float bottom) {
        areaTop = top;
        areaBottom = bottom;
    }

    float areaTop() { return areaTop; }

    float areaBottom() { return areaBottom; }

    /** id: what it belongs to. While a button is held, only what it was pressed on looks different. */
    boolean over(float x, float y, float w, float h, String id) {
        float top = Math.max(y, areaTop), bottom = Math.min(y + h, areaBottom);
        if (bottom <= top || state.down && state.pressed != null && !state.pressed.equals(id)) return false;
        float[] box = {x, top, x + w, bottom};
        boolean now = takes(watched.size(), box, mouseX, mouseY);
        watched.add(box);
        inside.add(now);
        return now;
    }

    private boolean takes(int index, float[] box, float x, float y) {
        boolean free = index >= listFrom || listBox == null || !listBox.has(x, y);
        return free && x >= box[0] && y >= box[1] && x < box[2] && y < box[3];
    }

    /** Whether the menu would look the same with the mouse here. */
    boolean isSameAt(float x, float y) {
        for (int i = 0; i < watched.size(); i++) if (takes(i, watched.get(i), x, y) != inside.get(i)) return false;
        return true;
    }

    /** Null when it is outside of the area. */
    Hit hit(String id, float x, float y, float w, float h, Point click) {
        float top = Math.max(y, areaTop), bottom = Math.min(y + h, areaBottom);
        if (bottom <= top) return new Hit(id, x, y, w, 0);
        Hit hit = new Hit(id, x, top, w, bottom - top);
        hit.click = click;
        state.hits.add(hit);
        return hit;
    }

    boolean over(Hit hit) { return over(hit.x, hit.y, hit.w, hit.h, hit.id); }

    static String say(String kind, Object... words) { return Text.of("albedo.ui.say." + kind, words).get(); }

    float buttonWidth(String name) { return width(name) + 13; }

    private Hit button(String id, float x, float y, float w, Runnable action) {
        Hit hit = hit(id, x, y, w, Sizes.CONTROL, action == null ? null : (px, py) -> action.run());
        if (action == null) box(x, y, w, Sizes.CONTROL, color(Role.RAISED), 0);
        else round(x, y, w, Sizes.CONTROL, over(hit) ? Role.HOVER : Role.RAISED);
        return hit;
    }

    Hit button(String id, String name, boolean red, float x, float y, float w, Runnable action) {
        Hit hit = button(id, x, y, w, action);
        hit.spoken = say("button", name);
        text(name, x + 2, y, w - 4, Sizes.CONTROL, action == null ? Role.QUIET : red ? Role.ALERT : Role.TEXT, 0.5f);
        return hit;
    }

    Hit button(String id, String name, Sign sign, float x, float y, Runnable action) {
        Hit hit = button(id, x, y, Sizes.CONTROL, action);
        hit.spoken = say("button", name);
        sign(sign, x, y, Sizes.CONTROL, Sizes.CONTROL, color(action == null ? Role.QUIET : Role.TEXT));
        return hit;
    }

    Hit mainButton(String id, String name, float x, float y, float w, Runnable action) {
        Hit hit = hit(id, x, y, w, Sizes.CONTROL, (px, py) -> action.run());
        hit.spoken = say("button", name);
        round(x, y, w, Sizes.CONTROL, over(hit) ? Role.FILL_HOVER : Role.FILL);
        text(name, x + 2, y, w - 4, Sizes.CONTROL, Role.ON_FILL, 0.5f);
        return hit;
    }

    void pill(float x, float y, boolean on, boolean hot) {
        large(x, y, 18, 10, on ? color(hot ? Role.FILL_HOVER : Role.FILL) : hot ? color(Role.QUIET) : color(Role.LINE));
        large(on ? x + 9 : x + 1, y + 1, 8, 8, on ? WHITE : theme.opaque(Role.TEXT));
    }

    /** name: for the narrator. cursor: whether it shows now, as it blinks. */
    Hit field(String id, String name, Edit.Field field, float x, float y, float w, float h, boolean cursor) {
        if (id.equals(state.start)) {
            state.edit = new Edit(id, field);
            if (state.startWith != null) state.edit.change(state.startWith, state.startWith.length());
            state.start = state.startWith = null;
        }
        Edit edit = state.edit != null && state.edit.id.equals(id) ? state.edit : null;
        float textX = x + 4, room = w - 8;
        Hit hit = hit(id, x, y, w, h, (px, py) -> {
            if (edit != null) edit.moveTo(placeAt(edit.text, px - textX));
            else state.start = id;
        });
        boolean hot = over(hit);
        String value = edit == null ? field.value : edit.text;
        hit.spoken = value.isEmpty() ? say("empty_field", name) : say("field", name, value);
        if (edit == null) {
            box(x, y, w, h, color(hot ? Role.QUIET : Role.LINE), color(Role.RAISED));
            if (field.value.isEmpty()) text(field.hint, textX, y, room, h, Role.QUIET);
            else text(Text.data(field.value), textX, y, room, h, Role.TEXT);
            return hit;
        }
        edit.field = field;
        box(x, y, w, h, color(edit.wrong ? Role.ALERT : Role.ACCENT), theme.opaque(Role.GROUND));
        String all = edit.text;
        int from = 0, to = all.length();
        while (from < edit.at && width(all.substring(from, edit.at)) > room - 1) from = all.offsetByCodePoints(from, 1);
        while (to > from && width(all.substring(from, to)) > room) to = all.offsetByCodePoints(to, -1);
        String seen = all.substring(from, to);
        if (edit.all) fill(textX - 1, y + 2, width(seen) + 2, h - 4, theme.opaque(Role.LINE));
        if (all.isEmpty()) text(field.hint, textX + 2, y, room, h, Role.QUIET);
        else text(seen, textX, y, room + 2, h, Role.TEXT);
        if (cursor) fill(textX + (edit.at > from ? width(all.substring(from, edit.at)) + 1 : 0), y + 2, 2 * t, h - 4, Role.TEXT);
        return hit;
    }

    private int placeAt(String text, float x) {
        int n = text.length();
        while (n > 0 && width(text.substring(0, n)) - 2 > x) n = text.offsetByCodePoints(n, -1);
        return n;
    }
}

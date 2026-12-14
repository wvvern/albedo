// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.page.PlaceData;

import java.util.ArrayList;
import java.util.List;

/** The window: its ground, the bar at the top with the way back, and the list at the side. */
final class Frame {
    private static final float BEFORE_BUTTON = 10, BEFORE_TRAIL = 9, BUTTON_GAP = 4, PART_X = 7, PART_GAP = 2, ARROW = 14, SIDE_PADDING = 8;
    private static final int DARK = 0x4D000000, SOFT = 0x33000000;

    private final MenuView view;
    private final Ui ui;
    private final Popovers over;
    private final Sizes s;

    Frame(MenuView view, Ui ui, Popovers over) {
        this.view = view;
        this.ui = ui;
        this.over = over;
        this.s = ui.sizes;
    }

    /** shown: from 0 to 1, how dark it is behind the window while it opens. */
    void draw(float shown) {
        ui.c.fill(0, 0, s.width, s.height, Math.round((DARK >>> 24) * shown) << 24);
        ui.c.shapes.shadow(s.x, s.y, s.w, s.h, Sizes.ROUND_WINDOW, 12, 32, -8, ui.theme.shade);
        ui.c.shapes.shadow(s.x, s.y, s.w, s.h, Sizes.ROUND_WINDOW, 2, 6, 0, SOFT);
        ui.c.shapes.round(s.x, s.y, s.w, s.h, Sizes.ROUND_WINDOW, ui.theme.ground);
        bar();
        if (s.side > 0) side();
        ui.c.shapes.border(s.x, s.y, s.w, s.h, Sizes.ROUND_WINDOW, ui.c.thin(), ui.theme.edge, ui.theme.top);
    }

    private void bar() {
        float y = s.y + 1, inside = s.bar - 1, top = y + (inside - Sizes.SMALL_BUTTON) / 2, end = s.x + s.w - 1 - BEFORE_BUTTON - Sizes.SMALL_BUTTON;
        ui.c.line(s.innerX(), y + inside, s.innerW(), ui.theme.line);
        float x = s.innerX() + BEFORE_TRAIL;
        if (!view.isHome()) {
            float left = s.innerX() + BEFORE_BUTTON;
            ui.iconButton("back", Icon.LEFT, Text.of("albedo.ui.back").get(), left, top, ui.theme.quiet, view::back);
            x = left + Sizes.SMALL_BUTTON + BUTTON_GAP;
        }
        float undo = end - BUTTON_GAP - Sizes.SMALL_BUTTON, theme = undo - BUTTON_GAP - Sizes.SMALL_BUTTON;
        float room = (view.isHome() ? theme : undo) - BUTTON_GAP - x;
        if (view.isHome()) part("trail", Text.of("albedo.ui.mods"), true, null, x, y, room, inside);
        else if (s.tiny) places(x, y, inside, room);
        else trail(x, y, room, inside);
        if (view.isHome()) {
            over.offer("theme", () -> over.popup(view.host.home.themes()));
            ui.iconButton("theme", Icon.PALETTE, Text.of("albedo.ui.theme").get(), theme, top, ui.theme.quiet, () -> view.toggleOver("theme"));
        }
        ui.iconButton("undo", Icon.UNDO, Text.of("albedo.ui.undo").get(), undo, top, ui.theme.quiet, view.store.canUndo() ? () -> view.undo(false)
            : null);
        ui.iconButton("close", Icon.X, Text.of("albedo.ui.close").get(), end, top, ui.theme.quiet, view::close);
    }

    private void trail(float left, float y, float room, float h) {
        PlaceData place = view.openPlace();
        Text title = view.page.title;
        float x = part("mods", Text.of("albedo.ui.mods"), false, view::home, left, y, room, h);
        x = part("trail", view.host.name(), false, null, arrow(x, y, h), y, left + room - x, h);
        if (place == null) return;
        x = arrow(x, y, h);
        x = part("trail/place", place.name, title == null, title == null ? null : () -> view.go(place.path), x, y, left + room - x, h);
        if (title != null) part("trail/title", title, true, null, arrow(x, y, h), y, left + room - x - ARROW - 2 * PART_GAP, h);
    }

    private float arrow(float x, float y, float h) {
        ui.icon(Icon.RIGHT, x, y, h, ARROW, ui.theme.faint);
        return x + ARROW + PART_GAP;
    }

    /** Returns where the next one begins. */
    private float part(String id, Text name, boolean isLast, Runnable click, float x, float y, float room, float h) {
        Weight weight = isLast ? Weight.TITLE : Weight.TEXT;
        float words = Math.min(ui.width(name, weight) + 1, Math.max(0, room - 2 * PART_X)), w = words + 2 * PART_X - 1, high = Writer.LINE + 10;
        boolean isOver = false;
        if (click != null) {
            Hit hit = ui.hit(id, x, y + (h - high) / 2, w, high, click);
            hit.spoken = Ui.say("button", name.get());
            isOver = ui.over(hit);
            if (isOver) ui.c.shapes.round(x, hit.y, w, high, Sizes.ROUND, ui.theme.control);
        }
        ui.text(name, weight, x + PART_X, y, words, h, isLast || isOver ? ui.theme.ink : ui.theme.quiet);
        return x + w + PART_GAP;
    }

    /** In place of the trail and the list at the side, where there is no room for them. */
    private void places(float x, float y, float h, float room) {
        PlaceData open = view.openPlace();
        Text name = open == null ? view.host.name() : open.name;
        float w = Math.min(room, ui.buttonWidth(name, null, true));
        List<Button> entries = new ArrayList<>();
        for (PlaceData place : view.places) {
            Button entry = Button.of(place.name, () -> view.go(place.path)).icon(place.icon).chosen(place == open);
            entries.add(place.gap ? entry.gap() : entry);
        }
        over.offer("places", () -> over.popup(Popup.menu(entries)));
        ui.button("places", null, name, true, false, x, y + (h - Sizes.CONTROL) / 2, w, () -> view.toggleOver("places"));
    }

    private void side() {
        float x = s.innerX(), y = s.pageY(), h = s.pageH(), right = x + s.side;
        float[] before = ui.area(x, y, s.side, h);
        // Its lower left corner is that of the window.
        ui.c.shapes.round(x, y - Sizes.ROUND_WINDOW, s.side + Sizes.ROUND_WINDOW, h + Sizes.ROUND_WINDOW, Sizes.ROUND_WINDOW - 1, ui.theme.side);
        ui.c.upright(right - 1, y, h, ui.theme.line);
        float content = 2 * SIDE_PADDING - s.placeGap;
        for (PlaceData place : view.places) content += (hasLine(place) ? 2 * BUTTON_GAP + 1 + s.placeGap : 0) + s.place + s.placeGap;
        float at = y + SIDE_PADDING - view.sideScroll(h, Math.max(0, content - h));
        PlaceData open = view.openPlace();
        for (PlaceData place : view.places) {
            if (hasLine(place)) {
                ui.c.line(x, at + BUTTON_GAP, s.side - 1, ui.theme.line);
                at += 2 * BUTTON_GAP + 1 + s.placeGap;
            }
            entry(place, place == open, open == null && hasNothingAbove(place), x + SIDE_PADDING, at, s.side - 2 * SIDE_PADDING - 1);
            at += s.place + s.placeGap;
        }
        ui.leave(before);
    }

    private boolean hasNothingAbove(PlaceData place) { return view.places.get(0) == place; }

    private boolean hasLine(PlaceData place) { return place.gap && !hasNothingAbove(place); }

    private void entry(PlaceData place, boolean isOpen, boolean takesFocus, float x, float y, float w) {
        Hit hit = ui.hit("place/" + String.join("/", place.path), x, y, w, s.place, () -> view.go(place.path));
        hit.group = "side";
        hit.hasFocus = isOpen || takesFocus;
        hit.spoken = Ui.say(isOpen ? "chosen_place" : "place", place.name.get());
        boolean lit = ui.over(hit) || isOpen;
        if (isOpen) ui.card(x, y, w, s.place, Sizes.ROUND, ui.theme.control);
        int ink = lit ? ui.theme.ink : ui.theme.quiet;
        float at = x + BEFORE_BUTTON;
        ui.icon(place.icon, at, y, s.place, Sizes.ICON, ink);
        at += Sizes.ICON + BEFORE_BUTTON;
        ui.text(place.name, isOpen ? Weight.STRONG : Weight.TEXT, at, y, x + w - BEFORE_BUTTON - at + 1, s.place, ink);
    }
}

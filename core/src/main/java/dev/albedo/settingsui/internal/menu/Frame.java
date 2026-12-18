// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.draw.Shapes.Corner;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.page.PlaceData;
import dev.albedo.settingsui.internal.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/** The window: its ground, the bar at the top with the way back, and the list at the side. */
final class Frame {
    private static final float BEFORE_BUTTON = 10, BEFORE_TRAIL = 9, BUTTON_GAP = 4, PART_X = 7, PART_GAP = 2, ARROW = 14, SIDE_PADDING = 8;
    private static final float LEAST_NOTE = 60;
    private static final int ACTIVE_TINT = 0x1E;
    /** How round the shadow of the window is. */
    private static final float SHADOW = 12;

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

    /** shown: how much of the darkness and the shadow is there already, from 0 to 1. */
    void draw(float shown) {
        ui.c.fade(shown);
        ui.darken();
        ui.c.shapes.shadow(s.x, s.y, s.w, s.h, Corner.WINDOW, SHADOW, 16, 38, -10, ui.theme.shade);
        ui.c.shapes.shadow(s.x, s.y, s.w, s.h, Corner.WINDOW, SHADOW, 3, 8, 0, Theme.NEAR_WINDOW);
        ui.c.unfade();
        ui.ground(s.x, s.y, s.w, s.h, Corner.WINDOW, ui.grounds.window);
        bar();
        if (s.side > 0) side();
    }

    /** Drawn after PageView so the outer border stays crisp above both the sidebar and the Home footer. */
    void border() {
        ui.c.shapes.border(s.x, s.y, s.w, s.h, Corner.WINDOW, ui.theme.edge, ui.theme.top);
    }

    private void bar() {
        float y = s.y + 1, inside = s.bar - 1, top = y + (inside - Sizes.SMALL_BUTTON) / 2, end = s.x + s.w - 1 - BEFORE_BUTTON - Sizes.SMALL_BUTTON;
        float[] before = ui.area(s.x, s.y, s.w, s.pageY() - s.y);
        ui.c.shapes.box(s.x, s.y, s.w, s.h, Corner.WINDOW, ui.grounds.side);
        ui.leave(before);
        ui.c.line(s.x + ui.c.pixel(), s.pageY() - ui.c.pixel(), s.w - 2 * ui.c.pixel(), ui.theme.line);
        float x = s.innerX() + BEFORE_TRAIL;
        if (!view.isHome()) {
            float left = s.innerX() + BEFORE_BUTTON;
            ui.iconButton("back", Icon.LEFT, Text.of("albedo.ui.back").get(), left, top, ui.theme.quiet, view::back);
            x = left + Sizes.SMALL_BUTTON + BUTTON_GAP;
        }
        float undo = end - BUTTON_GAP - Sizes.SMALL_BUTTON, theme = undo - BUTTON_GAP - Sizes.SMALL_BUTTON;
        float last = view.isHome() ? theme : undo, room = last - BUTTON_GAP - x;
        float trail = view.isHome() ? part("trail", Text.of("albedo.ui.mods"), true, null, x, y, room, inside)
            : s.tiny ? places(x, y, inside, room) : trail(x, y, room, inside);
        note(trail, last - Sizes.NEAR, y, inside);
        if (view.isHome()) {
            over.offer("theme", () -> over.popup(view.host.home.themes()));
            ui.iconButton("theme", Icon.PALETTE, Text.of("albedo.ui.theme").get(), theme, top, ui.theme.quiet, () -> view.toggleOver("theme"));
        }
        int ink = ui.state.note != null && ui.state.note.hasUndo ? ui.theme.ink : ui.theme.quiet;
        ui.iconButton("undo", Icon.UNDO, Text.of("albedo.ui.undo").get(), undo, top, ink, view.store.canUndo() ? () -> view.undo(false) : null);
        ui.iconButton("close", Icon.X, Text.of("albedo.ui.close").get(), end, top, ui.theme.quiet, view::close);
    }

    /** What happened a moment ago, beside the arrow that takes it back. It gets the room that the trail leaves. */
    private void note(float from, float right, float y, float h) {
        State.Note note = ui.state.note;
        float room = right - from;
        if (note == null || room < LEAST_NOTE) return;
        if (note.isError) {
            float maxText = Math.max(0, room - Sizes.ICON - BUTTON_GAP);
            float textW = Math.min(ui.width(note.text, Weight.TEXT) + 1, maxText);
            float iconX = right - textW - Sizes.ICON - BUTTON_GAP;
            ui.icon(Icon.ALERT, iconX, y, h, Sizes.ICON, ui.theme.bad);
            ui.text(note.text, true, Weight.TEXT, iconX + Sizes.ICON + BUTTON_GAP, y, textW, h, ui.theme.bad, 0);
        } else {
            ui.text(note.text, true, Weight.TEXT, from, y, room, h, ui.theme.quiet, 1);
        }
    }

    /** Returns where it ends, as places does. */
    private float trail(float left, float y, float room, float h) {
        PlaceData place = view.openPlace();
        Text title = view.page.title;
        float end = left + room;
        float x = part("mods", Text.of("albedo.ui.mods"), false, view::home, left, y, room, h);
        if (!fits(x, end)) return x;
        x = arrow(x, y, h);
        x = part("trail", view.host.name(), false, null, x, y, end - x, h);
        if (place == null || !fits(x, end)) return x;
        x = arrow(x, y, h);
        x = part("trail/place", place.name, title == null, title == null ? null : () -> view.go(place.path), x, y, end - x, h);
        if (title == null || !fits(x, end)) return x;
        x = arrow(x, y, h);
        return part("trail/title", title, true, null, x, y, end - x - PART_GAP, h);
    }

    /** Whether an arrow and a part after it still have room before end. */
    private static boolean fits(float x, float end) { return end - x >= ARROW + PART_GAP + 2 * PART_X; }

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
            if (isOver) ui.c.shapes.box(x, hit.y, w, high, Corner.KEY, ui.theme.control);
        }
        ui.text(name, weight, x + PART_X, y, words, h, isLast || isOver ? ui.theme.ink : ui.theme.quiet);
        return x + w + PART_GAP;
    }

    /** In place of the trail and the list at the side, where there is no room for them. */
    private float places(float x, float y, float h, float room) {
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
        return x + w;
    }

    private void side() {
        float x = s.innerX(), y = s.pageY(), h = s.pageH(), right = x + s.side;
        float[] before = ui.area(s.x, y, right - s.x, s.y + s.h - y);
        // Its lower left corner is that of the window.
        ui.c.shapes.box(s.x, s.y, s.w, s.h, Corner.WINDOW, ui.grounds.side);
        ui.c.upright(right - ui.c.pixel(), y, h, ui.theme.line);
        float content = 2 * SIDE_PADDING - s.placeGap;
        for (PlaceData place : view.places) content += (hasLine(place) ? 2 * BUTTON_GAP + 1 + s.placeGap : 0) + s.place + s.placeGap;
        float most = Math.max(0, content - h);
        float scroll = view.sideView(s.x, y, right - s.x, h, most);
        float at = y + SIDE_PADDING - scroll;
        PlaceData open = view.openPlace();
        for (PlaceData place : view.places) {
            if (hasLine(place)) {
                ui.c.line(s.x + ui.c.pixel(), at + BUTTON_GAP, s.side + 1 - 2 * ui.c.pixel(), ui.theme.line);
                at += 2 * BUTTON_GAP + 1 + s.placeGap;
            }
            entry(place, place == open, open == null && hasNothingAbove(place), x + SIDE_PADDING, at, s.side - 2 * SIDE_PADDING - 1);
            at += s.place + s.placeGap;
        }
        if (most > 0) ui.thumb(right - 3 * ui.c.pixel(), y, h, content, scroll, most, ui.theme.faint(Theme.TRACK));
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
        if (isOpen) {
            if (ui.theme.isLight()) {
                ui.raised(x, y, w, s.place, Corner.KEY, ui.theme.solid.card);
            } else {
                ui.c.shapes.box(x, y, w, s.place, Corner.KEY, ui.theme.control);
                ui.c.shapes.box(x, y, w, s.place, Corner.KEY, ACTIVE_TINT << 24 | ui.theme.accent & 0xFFFFFF);
                ui.c.shapes.border(x, y, w, s.place, Corner.KEY, ui.theme.edge, ui.theme.top);
            }
        }
        int ink = lit ? ui.theme.ink : ui.theme.quiet;
        float at = x + BEFORE_BUTTON;
        ui.icon(place.icon, at, y, s.place, Sizes.ICON, isOpen ? ui.theme.accent : ink);
        at += Sizes.ICON + BEFORE_BUTTON;
        ui.text(place.name, isOpen ? Weight.STRONG : Weight.TEXT, at, y, x + w - BEFORE_BUTTON - at + 1, s.place, ink);
    }
}

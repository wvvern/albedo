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

final class Frame {
    private static final float BEFORE_BUTTON = 10, BEFORE_TRAIL = 9, BUTTON_GAP = 4, PART_X = 7, PART_GAP = 2, ARROW = 14, SIDE_PADDING = 8;
    private static final float LEAST_NOTE = 60;
    private static final float SHADOW = 12;

    private final MenuView view;
    private final Ui ui;
    private final Popovers over;
    private final Sizes sizes;

    Frame(MenuView view, Ui ui, Popovers over) {
        this.view = view;
        this.ui = ui;
        this.over = over;
        this.sizes = ui.sizes;
    }

    void draw(float shown) {
        ui.painter.fade(shown);
        ui.darkenBackdrop();
        ui.painter.shapes.shadow(sizes.x, sizes.y, sizes.w, sizes.h, Corner.WINDOW, SHADOW, 12, 32, -8, ui.theme.shade);
        ui.painter.shapes.shadow(sizes.x, sizes.y, sizes.w, sizes.h, Corner.WINDOW, SHADOW, 2, 6, 0, Theme.NEAR_WINDOW);
        ui.painter.unfade();
        ui.ground(sizes.x, sizes.y, sizes.w, sizes.h, Corner.WINDOW, ui.grounds.window);
        bar();
        if (sizes.side > 0) side();
        ui.painter.shapes.border(sizes.x, sizes.y, sizes.w, sizes.h, Corner.WINDOW, ui.theme.edge, ui.theme.top);
    }

    private void bar() {
        float y = sizes.y + 1, inside = sizes.bar - 1, top = y + (inside - Sizes.SMALL_BUTTON) / 2;
        float end = sizes.x + sizes.w - 1 - BEFORE_BUTTON - Sizes.SMALL_BUTTON;
        ui.painter.line(sizes.x + ui.painter.pixel(), sizes.pageY() - ui.painter.pixel(), sizes.w - 2 * ui.painter.pixel(), ui.theme.line);
        float x = sizes.innerX() + BEFORE_TRAIL;
        if (!view.isHome()) {
            float left = sizes.innerX() + BEFORE_BUTTON;
            ui.iconButton("back", Icon.LEFT, Text.of("albedo.ui.back").get(), left, top, ui.theme.quiet, view::back);
            x = left + Sizes.SMALL_BUTTON + BUTTON_GAP;
        }
        float undo = end - BUTTON_GAP - Sizes.SMALL_BUTTON, theme = undo - BUTTON_GAP - Sizes.SMALL_BUTTON;
        float last = view.isHome() ? theme : undo, room = last - BUTTON_GAP - x;
        float trail = view.isHome() ? part("trail", Text.of("albedo.ui.mods"), true, null, x, y, room, inside)
            : sizes.tiny ? places(x, y, inside, room) : trail(x, y, room, inside);
        note(trail, last - Sizes.NEAR, y, inside);
        if (view.isHome()) {
            over.offer("theme", () -> over.popup(view.host.home.themes()));
            ui.iconButton("theme", Icon.PALETTE, Text.of("albedo.ui.theme").get(), theme, top, ui.theme.quiet, () -> view.toggleOver("theme"));
        }
        int ink = ui.state.note != null && ui.state.note.hasUndo ? ui.theme.ink : ui.theme.quiet;
        ui.iconButton("undo", Icon.UNDO, Text.of("albedo.ui.undo").get(), undo, top, ink, view.store.canUndo() ? () -> view.undo(false) : null);
        ui.iconButton("close", Icon.X, Text.of("albedo.ui.close").get(), end, top, ui.theme.quiet, view::close);
    }

    private void note(float from, float right, float y, float height) {
        float room = right - from;
        if (ui.state.note != null && room >= LEAST_NOTE) ui.text(ui.state.note.text, true, Weight.TEXT, from, y, room, height, ui.theme.quiet, 1);
    }

    private float trail(float left, float y, float room, float height) {
        PlaceData place = view.openPlace();
        Text title = view.page.title;
        float end = left + room;
        float x = part("mods", Text.of("albedo.ui.mods"), false, view::home, left, y, room, height);
        if (!fits(x, end)) return x;
        x = arrow(x, y, height);
        x = part("trail", view.host.name(), false, null, x, y, end - x, height);
        if (place == null || !fits(x, end)) return x;
        x = arrow(x, y, height);
        x = part("trail/place", place.name, title == null, title == null ? null : () -> view.go(place.path), x, y, end - x, height);
        if (title == null || !fits(x, end)) return x;
        x = arrow(x, y, height);
        return part("trail/title", title, true, null, x, y, end - x - PART_GAP, height);
    }

    private static boolean fits(float x, float end) { return end - x >= ARROW + PART_GAP + 2 * PART_X; }

    private float arrow(float x, float y, float height) {
        ui.icon(Icon.RIGHT, x, y, height, ARROW, ui.theme.faint);
        return x + ARROW + PART_GAP;
    }

    private float part(String id, Text name, boolean isLast, Runnable click, float x, float y, float room, float height) {
        Weight weight = isLast ? Weight.TITLE : Weight.TEXT;
        float words = Math.min(ui.width(name, weight) + 1, Math.max(0, room - 2 * PART_X)), width = words + 2 * PART_X - 1, high = Writer.LINE + 10;
        boolean isOver = false;
        if (click != null) {
            Hit hit = ui.hit(id, x, y + (height - high) / 2, width, high, click);
            hit.spoken = Ui.say("button", name.get());
            isOver = ui.over(hit);
            if (isOver) ui.painter.shapes.box(x, hit.y, width, high, Corner.KEY, ui.theme.control);
        }
        ui.text(name, weight, x + PART_X, y, words, height, isLast || isOver ? ui.theme.ink : ui.theme.quiet);
        return x + width + PART_GAP;
    }

    private float places(float x, float y, float height, float room) {
        PlaceData open = view.openPlace();
        Text name = open == null ? view.host.name() : open.name;
        float width = Math.min(room, ui.buttonWidth(name, null, true));
        List<Button> entries = new ArrayList<>();
        for (PlaceData place : view.places) {
            Button entry = Button.of(place.name, () -> view.go(place.path)).icon(place.icon).chosen(place == open);
            entries.add(place.gap ? entry.gap() : entry);
        }
        over.offer("places", () -> over.popup(Popup.menu(entries)));
        ui.button("places", null, name, true, false, x, y + (height - Sizes.CONTROL) / 2, width, () -> view.toggleOver("places"));
        return x + width;
    }

    private void side() {
        float x = sizes.innerX(), y = sizes.pageY(), height = sizes.pageH(), right = x + sizes.side;
        float[] before = ui.area(sizes.x, y, right - sizes.x, sizes.y + sizes.h - y);
        ui.painter.shapes.box(sizes.x, sizes.y, sizes.w, sizes.h, Corner.WINDOW, ui.grounds.side);
        ui.painter.upright(right - ui.painter.pixel(), y, height, ui.theme.line);
        float content = 2 * SIDE_PADDING - sizes.placeGap;
        for (PlaceData place : view.places) {
            content += (hasLine(place) ? 2 * BUTTON_GAP + 1 + sizes.placeGap : 0) + sizes.place + sizes.placeGap;
        }
        float at = y + SIDE_PADDING - view.sideScroll(Math.max(0, content - height));
        PlaceData open = view.openPlace();
        for (PlaceData place : view.places) {
            if (hasLine(place)) {
                ui.painter.line(sizes.x + ui.painter.pixel(), at + BUTTON_GAP, sizes.side + 1 - 2 * ui.painter.pixel(), ui.theme.line);
                at += 2 * BUTTON_GAP + 1 + sizes.placeGap;
            }
            entry(place, place == open, open == null && hasNothingAbove(place), x + SIDE_PADDING, at, sizes.side - 2 * SIDE_PADDING - 1);
            at += sizes.place + sizes.placeGap;
        }
        ui.leave(before);
    }

    private boolean hasNothingAbove(PlaceData place) { return view.places.get(0) == place; }

    private boolean hasLine(PlaceData place) { return place.gap && !hasNothingAbove(place); }

    private void entry(PlaceData place, boolean isOpen, boolean takesFocus, float x, float y, float width) {
        Hit hit = ui.hit("place/" + String.join("/", place.path), x, y, width, sizes.place, () -> view.go(place.path));
        hit.group = "side";
        hit.hasFocus = isOpen || takesFocus;
        hit.spoken = Ui.say(isOpen ? "chosen_place" : "place", place.name.get());
        boolean lit = ui.over(hit) || isOpen;
        if (isOpen) ui.raised(x, y, width, sizes.place, Corner.KEY, ui.theme.control);
        int ink = lit ? ui.theme.ink : ui.theme.quiet;
        float at = x + BEFORE_BUTTON;
        ui.icon(place.icon, at, y, sizes.place, Sizes.ICON, ink);
        at += Sizes.ICON + BEFORE_BUTTON;
        ui.text(place.name, isOpen ? Weight.STRONG : Weight.TEXT, at, y, x + width - BEFORE_BUTTON - at + 1, sizes.place, ink);
    }
}

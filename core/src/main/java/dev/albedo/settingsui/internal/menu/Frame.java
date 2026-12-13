// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Canvas.Role;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.menu.State.Hit;
import dev.albedo.settingsui.internal.menu.State.Region;
import dev.albedo.settingsui.internal.page.PageData;
import dev.albedo.settingsui.internal.page.PlaceData;
import dev.albedo.settingsui.internal.page.RowData;
import dev.albedo.settingsui.internal.page.RowData.Kind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Draws one picture of the menu. */
final class Frame {
    private static final int CONTROL = Sizes.CONTROL, DONE = 44;
    private static final List<Kind> NO_FOCUS = Arrays.asList(Kind.HEADING, Kind.NOTE, Kind.FACT);

    private final MenuView view;
    private final Ui ui;
    private final Sizes sizes;
    private final State state;
    private final PageData page;
    private final Rows rows;
    /** The end of the page, where the line of the bottom is. */
    private final float bottom;
    private final Set<String> drawn = new HashSet<>();

    Frame(MenuView view, Ui ui) {
        this.view = view;
        this.ui = ui;
        sizes = view.sizes;
        state = view.state;
        page = view.page;
        rows = view.rows;
        bottom = sizes.bottom - sizes.foot;
    }

    void draw() {
        ui.large(sizes.left, sizes.top, sizes.menuWidth(), sizes.menuHeight(), ui.color(Role.GROUND));
        page();
        state.topIds.clear();
        head();
        if (view.hasArrow()) arrow();
        if (!view.places.isEmpty()) places();
        state.footIds.clear();
        foot();
        ringAroundButton();
    }

    private void page() {
        boolean hasHead = page.tabs.size() > 1 || page.title != null || page.titleField != null || page.ordered || page.removable;
        boolean isWide = !page.beside.isEmpty() && !sizes.tiny;
        List<RowData> shown = new ArrayList<>(page.rows);
        if (!isWide && !page.beside.isEmpty()) {
            if (!shown.isEmpty()) shown.get(0).section = true;
            shown.addAll(0, page.beside);
        }
        float columnWidth = isWide ? Math.round(sizes.body * (sizes.big ? 0.32f : 0.36f)) : sizes.body;
        List<Spot> spots = rows.layout(view.flat(shown), columnWidth);
        Spot last = spots.isEmpty() ? null : spots.get(spots.size() - 1);
        float x = sizes.x, right = x + sizes.body, high = last == null ? 0 : last.y + last.h, y;
        if (!view.isHome()) y = sizes.top + (hasHead ? sizes.head + (sizes.low ? 6 : 9) : 9);
        else if (view.hasArrow()) y = sizes.top + sizes.head + 4;
        else y = sizes.top + Math.max(8, Math.round((sizes.menuHeight() - sizes.foot - high) / 2));
        List<Spot> beside = new ArrayList<>();
        if (page.drawing != null) y = picture(isWide, isWide ? x + columnWidth + 14 : x, y, right, beside);
        order(spots, columnWidth);
        order(beside, right - x);
        float room = bottom - 2 - y, scroll = view.scroll(spots, columnWidth, room);
        ui.area(y - 3, bottom - 1);
        ui.c.clip(sizes.left, y - 3, sizes.right, bottom - 1);
        for (Spot spot : spots) {
            float top = y + spot.y - scroll;
            if (top + spot.h > y - 3 && top <= bottom) draw(spot, x, top);
        }
        ui.c.unclip();
        if (view.mostScroll() > 0) scrollBar(isWide ? x + columnWidth + 4 : sizes.right - 6, y, room, high, scroll);
        ui.area(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY);
    }

    /** The rows that the keyboard reaches. The opacity of an open color is one of its own. */
    private void order(List<Spot> spots, float w) {
        for (Spot spot : spots) {
            if (!spot.isOfList() && isDeaf(spot.row())) continue;
            state.order.add(spot);
            if (spot.isOfList() || !spot.row().opacity || !spot.row().id.equals(state.color)) continue;
            state.order.add(new Spot(Rows.alphaOf(spot.row()), 0, spot.y + spot.h - CONTROL, w, CONTROL));
        }
    }

    private static boolean isDeaf(RowData row) {
        return NO_FOCUS.contains(row.kind) || row.kind == Kind.PROBLEM && row.buttons.isEmpty();
    }

    /** Returns where the rows begin. beside: gets the rows under the picture. */
    private float picture(boolean isWide, float x, float y, float right, List<Spot> beside) {
        float w = right - x, h = page.drawing.height(w, sizes.menuHeight());
        // A page with an open color needs the room.
        if (state.color != null && sizes.menuHeight() < 400 && !isWide) h = Math.min(48, h);
        float height = h;
        if (page.pointer != null) {
            State.Point go = (px, py) -> page.pointer.at(within((px - x) / w), within((py - y) / height));
            ui.hit("picture", x, y, w, h, go).drag = go;
        }
        try {
            ui.c.draw(page.drawing, x, y, w, height);
        } catch (Exception | LinkageError failed) {
            view.host.failed("A picture of the settings menu failed", failed);
        }
        if (!isWide) return y + h + (sizes.low || sizes.tiny ? 7 : 10);
        for (Spot spot : rows.layout(view.flat(page.beside), w)) {
            float top = y + h + sizes.gap + 2 + spot.y;
            beside.add(spot);
            draw(spot, x, top);
        }
        return y;
    }

    private void draw(Spot spot, float x, float top) {
        RowData row = spot.row();
        // The keyboard would never leave the first of them.
        if (!isDeaf(row) && !drawn.add(row.id)) view.host.failed("Two rows with the id \"" + row.id + "\" on the page " + view.path(), null);
        rows.draw(row, x + spot.x, top, spot.w, spot.h);
    }

    private static float within(float share) { return Math.max(0, Math.min(1, share)); }

    private void scrollBar(float x, float y, float room, float high, float scroll) {
        float span = room - 1, knob = Math.max(CONTROL, Math.round(span * room / (high + 2)));
        State.Point go = (px, py) -> view.scrollTo(within((py - y - knob / 2) / (span - knob)) * view.mostScroll());
        Hit hit = ui.hit("scroll", x - 2, y, 7, span, go);
        hit.drag = go;
        float top = y + (span - knob) * scroll / view.mostScroll();
        ui.soft(x, y, 2, span, ui.color(Role.RAISED));
        ui.soft(x, top, 2, knob, ui.color(ui.over(hit) ? Role.TEXT : Role.QUIET));
    }

    private void head() {
        float y = sizes.top + (sizes.head - CONTROL) / 2 + 1, x = sizes.x, end = x + sizes.body;
        List<String> tools = new ArrayList<>();
        if (page.removable) end = tool("tool/remove", "albedo.ui.remove", Ui.Sign.REMOVE, end, y, page.remove, tools);
        if (page.ordered) {
            end = tool("tool/down", "albedo.ui.down", Ui.Sign.DOWN, end, y, page.down, tools);
            end = tool("tool/up", "albedo.ui.up", Ui.Sign.UP, end, y, page.up, tools);
        }
        if (page.tabs.size() > 1 && page.back == null) tabs(x, y, end);
        else if (page.titleField != null) {
            float left = x + (sizes.tiny ? 34 : sizes.name);
            String name = Text.of("albedo.ui.name").get();
            ui.text(name, x, y, sizes.name, CONTROL, Role.TEXT);
            Edit.Field field = new Edit.Field(page.titleField.get(), name, false, text -> {
                if (!page.titleValid.test(text)) return false;
                page.titleField.set(text);
                return true;
            });
            ui.field("name", name, field, left, y, end - left - 4, CONTROL, view.now() / 500 % 2 == 0);
            state.topIds.add("name");
        } else if (page.title != null) ui.text(page.title, x, y, end - x, CONTROL, Role.TEXT);
        state.topIds.addAll(tools);
    }

    private float tool(String id, String key, Ui.Sign sign, float end, float y, Runnable action, List<String> ids) {
        Hit hit = ui.button(id, Text.of(key).get(), sign, end - CONTROL, y, action);
        if (ui.over(hit)) ui.tip(Text.of(key).get(), hit.x, y, CONTROL);
        if (action != null) ids.add(0, id);
        return end - CONTROL - 2;
    }

    private void tabs(float x, float y, float end) {
        int n = page.tabs.size();
        String[] names = new String[n];
        float sum = 0;
        for (int i = 0; i < n; i++) {
            PageData.Tab tab = page.tabs.get(i);
            names[i] = tab.name.get() + (tab.count > 0 ? " " + tab.count : "");
            sum += ui.width(names[i]);
        }
        if (sum + 8 * (n - 1) > end - x) {
            sum = 0;
            for (int i = 0; i < n; i++) sum += ui.width(names[i] = page.tabs.get(i).name.get());
        }
        float gap = Math.max(4, Math.min(14, (float) Math.floor((end - x - sum) / (n - 1)))), left = x;
        ui.line(x, sizes.top + sizes.head, sizes.body);
        state.tabAt = openTab();
        for (int i = 0; i < n; i++) {
            List<String> path = page.tabs.get(i).path;
            float w = ui.width(names[i]);
            boolean on = i == state.tabAt;
            Hit hit = ui.hit("tab/" + i, left - gap / 2, sizes.top, w + gap, sizes.head + 1, (px, py) -> view.go(path));
            hit.spoken = Ui.say(on ? "chosen_tab" : "tab", names[i]);
            ui.text(names[i], left, y, w + 1, CONTROL, on || ui.over(hit) ? Role.TEXT : Role.QUIET);
            if (on) ui.fill(left, sizes.top + sizes.head - 1, w, 1.5f, Role.ACCENT);
            state.topIds.add(hit.id);
            left += w + gap;
        }
    }

    private int openTab() {
        int best = 0;
        for (int i = 0; i < page.tabs.size(); i++) {
            List<String> path = page.tabs.get(i).path;
            boolean longer = path.size() > page.tabs.get(best).path.size() || best == 0;
            if (MenuView.beginsWith(view.memory.path, path) && longer) best = i;
        }
        return best;
    }

    private void arrow() {
        float w = view.isHome() ? 26 : 28;
        Hit hit = ui.hit("back", sizes.left, sizes.top, w, sizes.head, (px, py) -> view.up());
        hit.spoken = Ui.say("button", Text.of("albedo.ui.back").get());
        boolean hot = ui.over(hit);
        ui.large(sizes.left, sizes.top, w, sizes.head, ui.color(hot ? Role.HOVER : Role.RAISED));
        ui.backArrow(sizes.left, sizes.top, w, sizes.head, ui.color(hot ? Role.TEXT : Role.QUIET));
    }

    private void places() {
        List<PlaceData> places = view.places;
        int gaps = 0;
        boolean swatches = false;
        for (PlaceData place : places) {
            if (place.gap) gaps++;
            swatches |= place.swatch != null;
        }
        float y = sizes.top + sizes.head + 3, gap = sizes.big ? 11 : sizes.low ? 5 : 8;
        float h = Math.min(sizes.big ? 18 : 16, (float) Math.floor((bottom - y - 2 - gaps * gap) / places.size()));
        int open = view.openPlace(), focused = state.byKey && state.region == Region.SIDE ? view.sideIndex() : -1;
        for (int i = 0; i < places.size(); i++) {
            PlaceData place = places.get(i);
            if (place.gap) y += gap;
            place(place, i, y, h, i == open, i == focused, swatches);
            y += h;
        }
    }

    private void place(PlaceData place, int i, float y, float h, boolean open, boolean focused, boolean swatches) {
        float x = sizes.left + 6, w = sizes.side - 6, textX = x + 7;
        Runnable action = place.action != null ? place.action : () -> view.go(place.path);
        Hit hit = ui.hit("place/" + i, sizes.left, y, sizes.side, h, (px, py) -> action.run());
        String name = place.name.get(), count = "";
        if (place.isChanges() && view.changeCount > 0) count = view.changeCount > 99 ? "99+" : String.valueOf(view.changeCount);
        hit.spoken = Ui.say(place.action != null ? "button" : open ? "chosen_place" : "place", count.isEmpty() ? name : name + " " + count);
        boolean hot = ui.over(hit);
        if (open || hot) ui.round(x, y + 0.5f, w, h - 1, open ? Role.RAISED : Role.HOVER);
        if (open) ui.fill(x, y + 2.5f, 1.5f, h - 5, Role.ACCENT);
        if (place.swatch != null) ui.swatch(x + w - 13, y + (h - 8) / 2, place.swatch);
        boolean quiet = place.quiet || swatches && place.swatch != null && place.swatch.argb() == 0 && !place.swatch.isHidden();
        Role role = place.wrong ? Role.ALERT : quiet && !open && !hot ? Role.QUIET : Role.TEXT;
        float room = w - 10 - (count.isEmpty() ? place.swatch != null ? 12 : 0 : ui.width(count) + 6);
        ui.keyed = focused;
        ui.text(place.name, textX, y, room, h, role);
        ui.keyed = false;
        ui.text(count, x, y, w - 5, h, Role.QUIET, 1);
        if (focused) ui.ring(x + 1.5f, y + 2, w - 3, h - 4);
    }

    private void foot() {
        ui.line(sizes.left + 6, bottom, sizes.menuWidth() - 12);
        float y = bottom + 4, left = sizes.left + 6, right = sizes.right - 6 - DONE;
        String done = Text.of("albedo.ui.done").get(), undo = Text.of("albedo.ui.undo").get(), notice = state.notice;
        Role role = state.noticeIsBad ? Role.ALERT : Role.ACCENT;
        ui.mainButton("done", done, right, y, DONE, view::close);
        right -= DONE + 3;
        boolean canUndo = view.store.canUndo();
        ui.button("undo", undo, false, right, y, DONE, canUndo ? () -> view.undo(false) : null);
        if (notice == null && !view.store.isSaved()) {
            notice = Text.of("albedo.ui.not_saved").get();
            role = Role.ALERT;
        }
        for (int i = 0; i < page.buttons.size() && !(state.notice != null && sizes.tiny); i++) {
            Button button = page.buttons.get(i);
            String name = button.name().get();
            float w = Math.max(DONE, ui.buttonWidth(name));
            ui.button("foot/" + i, name, button.isRed(), left, y, w, button.action());
            if (button.action() != null) state.footIds.add("foot/" + i);
            left += w + 3;
        }
        if (notice != null) ui.text(notice, left + 5, y, right - left - 10, CONTROL, role);
        if (canUndo) state.footIds.add("undo");
        state.footIds.add("done");
    }

    private void ringAroundButton() {
        Hit hit = state.byKey && (state.region == Region.TOP || state.region == Region.FOOT) ? state.hit(state.focus) : null;
        if (hit == null) return;
        boolean tab = hit.id.startsWith("tab/");
        ui.ring(hit.x, hit.y + (tab ? 2 : 0), hit.w, hit.h - (tab ? 4 : 0));
    }
}

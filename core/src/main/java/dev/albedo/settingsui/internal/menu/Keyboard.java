// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.internal.menu.State.Hit;
import dev.albedo.settingsui.internal.menu.State.Region;
import dev.albedo.settingsui.internal.page.CellData;
import dev.albedo.settingsui.internal.page.PlaceData;
import dev.albedo.settingsui.internal.page.RowData;
import dev.albedo.settingsui.internal.page.RowData.Kind;

import java.util.ArrayList;
import java.util.List;

/** What each key does. Tab goes from part to part: places, tabs or tools, page, bottom. The arrows go and change inside of one. */
final class Keyboard {
    private static final int STEPS_OF_A_PAGE = 10, ROWS_OF_A_PAGE = 8, VOLUME_STEP = 5;

    private final MenuView view;
    private final State state;

    Keyboard(MenuView view) {
        this.view = view;
        state = view.state;
    }

    boolean key(String key, boolean ctrl, boolean shift) {
        boolean enter = key.equals(Keys.ENTER) || key.equals(Keys.KEYPAD_ENTER);
        String letter = ctrl ? Keys.letter(key, view.host.game.nameOf(key)) : "";
        if (letter.equals("z") || letter.equals("y")) {
            view.undo(shift || letter.equals("y"));
            return true;
        }
        if (state.waiting != null) {
            caught(key);
            return true;
        }
        if (state.edit != null) {
            edit(key, letter, enter, shift);
            return true;
        }
        if (state.list != null) {
            list(key, enter);
            return true;
        }
        boolean was = state.byKey;
        state.byKey = true;
        if (!was && state.region == null && !key.equals(Keys.TAB)) state.region = Region.PAGE;
        if (key.equals(Keys.ESCAPE)) {
            if (state.color == null) view.up();
            else state.color = null;
        } else if (key.equals(Keys.TAB)) nextRegion(shift ? -1 : 1);
        else if (state.region == Region.TOP || state.region == Region.FOOT) return button(key, enter);
        else if (state.region == Region.SIDE) return place(key, enter);
        else return row(key, enter);
        return true;
    }

    void type(String text) {
        if (state.edit != null) {
            Edit edit = state.edit;
            if (edit.field.live) view.step("type " + edit.id, () -> edit.insert(text));
            else edit.insert(text);
            return;
        }
        RowData row = state.byKey ? state.focused() : null;
        if (row == null || !text.matches(row.kind == Kind.COLOR ? "[#0-9a-fA-F]" : row.kind == Kind.SLIDER ? "[-0-9]" : "x{9}")) return;
        state.start = row.id + (row.kind == Kind.COLOR ? Rows.HEX : Rows.NUMBER);
        state.startWith = text;
    }

    /** The key for a setting: Escape leaves it as it is, Backspace and Delete take it away. */
    private void caught(String key) {
        RowData row = state.waiting;
        state.waiting = null;
        if (key.equals(Keys.ESCAPE)) return;
        boolean none = key.equals(Keys.BACKSPACE) || key.equals(Keys.DELETE);
        view.step(null, () -> row.<String>value().set(none ? null : key));
    }

    /** In the open list of a row. */
    private void list(String key, boolean enter) {
        RowData row = state.order.get(state.indexOf(state.list)).row();
        int last = row.options.size() - 1, by = Keys.down(key) + Keys.page(key) * ROWS_OF_A_PAGE;
        state.byKey = true;
        state.region = Region.PAGE;
        state.focus = row.id;
        if (by != 0 || key.equals(Keys.HOME) || key.equals(Keys.END)) {
            state.listAt = key.equals(Keys.HOME) ? 0 : key.equals(Keys.END) ? last : Math.max(0, Math.min(last, state.listAt + by));
            state.listFollows = true;
            return;
        }
        state.closeList();
        if (enter || key.equals(Keys.SPACE)) view.step(null, () -> row.choose(state.listAt));
    }

    private void edit(String key, String letter, boolean enter, boolean shift) {
        Edit edit = state.edit;
        if (key.equals(Keys.ESCAPE)) {
            if (edit.field.live && !edit.text.isEmpty()) view.step(null, () -> edit.change("", 0));
            else state.edit = null;
        } else if (enter) {
            enter(edit);
        } else if (key.equals(Keys.TAB) || key.equals(Keys.UP) || key.equals(Keys.DOWN)) {
            view.takeEdit();
            state.byKey = true;
            if (key.equals(Keys.TAB)) nextRegion(shift ? -1 : 1);
            else move(Keys.down(key));
        } else if (letter.equals("a")) {
            edit.all = !edit.text.isEmpty();
            edit.at = edit.text.length();
        } else if (letter.equals("c") || letter.equals("x")) {
            view.host.game.copy(edit.text);
            if (letter.equals("x")) view.step(null, () -> edit.change("", 0));
        } else if (letter.equals("v")) {
            view.step(null, () -> edit.insert(view.host.game.clipboard()));
        } else if (edit.field.live) {
            view.step("type " + edit.id, () -> edit.key(key));
        } else {
            edit.key(key);
        }
    }

    private void enter(Edit edit) {
        if (edit.field.live) {
            if (edit.field.enter != null) view.step(null, edit.field.enter);
            else state.edit = null;
            return;
        }
        view.step(null, () -> {
            boolean fits = edit.text.equals(edit.field.value) || edit.field.put.test(edit.text);
            edit.wrong = !fits;
            if (fits) state.edit = null;
            if (fits && edit.field.enter != null) edit.field.enter.run();
        });
    }

    private void nextRegion(int by) {
        List<Region> regions = new ArrayList<>();
        if (!view.places.isEmpty()) regions.add(Region.SIDE);
        if (!state.topIds.isEmpty()) regions.add(Region.TOP);
        if (!state.order.isEmpty()) regions.add(Region.PAGE);
        regions.add(Region.FOOT);
        int at = regions.indexOf(state.region), n = regions.size();
        enter(regions.get(at < 0 ? by > 0 ? 0 : n - 1 : (at + by + n) % n), 1);
    }

    /** by: from which end the page is entered. */
    private void enter(Region region, int by) {
        state.region = region;
        state.focus = null;
        state.sideAt = -1;
        if (region == Region.PAGE) {
            if (state.order.isEmpty()) state.region = Region.FOOT;
            else focus(by > 0 ? 0 : state.order.size() - 1);
        }
        if (state.region == Region.FOOT) state.focus = "done";
        if (region == Region.TOP) {
            String tab = "tab/" + state.tabAt;
            state.focus = state.topIds.contains(tab) ? tab : state.topIds.get(0);
        }
    }

    private void focus(int index) {
        RowData row = state.order.get(index).row();
        state.focus = state.reveal = row.id;
        state.sub = Math.max(0, row.chosenCell());
    }

    /** The row that had the keyboard is gone: the next one gets it. */
    void refocus() {
        int at = Math.min(state.lastIndex(), state.order.size() - 1);
        if (at < 0) state.focus = null;
        else focus(at);
        view.redraw();
    }

    private void move(int by) {
        int at = state.indexOf(state.focus);
        RowData row = at < 0 ? null : state.order.get(at).row();
        if (row != null && row.kind == Kind.CELLS) {
            int next = state.sub + by * view.rows.columns(row, state.order.get(at).w);
            if (next >= 0 && next < row.count) {
                state.sub = next;
                state.reveal = row.id;
                return;
            }
        }
        int next = at < 0 ? by > 0 ? 0 : state.order.size() - 1 : at + by;
        if (next >= 0 && next < state.order.size()) focus(next);
        else if (by > 0) enter(Region.FOOT, 1);
        else if (!state.topIds.isEmpty()) enter(Region.TOP, 1);
    }

    private boolean button(String key, boolean enter) {
        List<String> ids = state.region == Region.TOP ? state.topIds : state.footIds;
        int at = ids.indexOf(state.focus), across = Keys.across(key), down = Keys.down(key);
        if (at < 0) {
            enter(ids.isEmpty() ? Region.PAGE : state.region, 1);
            return true;
        }
        if (across != 0) state.focus = ids.get(Math.max(0, Math.min(ids.size() - 1, at + across)));
        else if (down != 0) {
            if (down > 0 == (state.region == Region.TOP)) enter(Region.PAGE, down);
        } else if (enter || key.equals(Keys.SPACE)) {
            Hit hit = state.hit(state.focus);
            Region region = state.region;
            String focus = state.focus;
            if (hit == null || hit.click == null) return true;
            view.step(null, () -> hit.click.at(hit.x + hit.w / 2, hit.y + hit.h / 2));
            if (state.focus == null) {
                state.region = region;
                state.focus = focus;
            }
        } else return false;
        return true;
    }

    private boolean place(String key, boolean enter) {
        int at = view.sideIndex(), down = Keys.down(key), across = Keys.across(key);
        PlaceData place = at < 0 ? null : view.places.get(at);
        if (down != 0) {
            int next = at + down;
            if (next < 0 || next >= view.places.size()) return true;
            PlaceData other = view.places.get(next);
            // A place opens at once, a button waits for Enter.
            if (other.action == null) view.go(other.path);
            else state.sideAt = next;
        } else if (enter || key.equals(Keys.SPACE)) {
            if (place != null && place.action != null) {
                state.sideAt = -1;
                view.step(null, place.action);
                if (state.edit == null && state.start == null) enter(Region.PAGE, 1);
            } else enter(Region.PAGE, 1);
        } else if (across > 0 && (place == null || place.action == null)) enter(Region.PAGE, 1);
        else return across != 0;
        return true;
    }

    private boolean row(String key, boolean enter) {
        int down = Keys.down(key), across = Keys.across(key), page = Keys.page(key);
        RowData row = state.focused();
        if (down != 0) move(down);
        else if (page != 0 && row != null && row.kind == Kind.SLIDER) slide(row, page * -STEPS_OF_A_PAGE);
        else if (page != 0) view.scrollBy(page * ROWS_OF_A_PAGE);
        else if (key.equals(Keys.HOME) || key.equals(Keys.END)) {
            if (!state.order.isEmpty()) focus(key.equals(Keys.HOME) ? 0 : state.order.size() - 1);
        } else if (row == null) return false;
        else if (across != 0) across(row, across);
        else if (enter || key.equals(Keys.SPACE)) activate(row, enter);
        else if (key.equals(Keys.DELETE)) {
            if (row.canReset()) view.step(null, row::reset);
            else if (row.remove != null) view.step(null, row.remove);
        } else return false;
        return true;
    }

    private void slide(RowData row, int steps) {
        Double now = row.<Double>value().get();
        view.step("slide " + row.id, () -> Rows.step(row, (now == null ? row.min : now) + steps * row.step));
    }

    private void across(RowData row, int by) {
        String kind = "across " + row.id;
        switch (row.kind) {
            case CELLS:
                if (state.sub + by >= 0 && state.sub + by < row.count) {
                    state.sub += by;
                    state.reveal = row.id;
                } else if (by < 0) toSide();
                break;
            case FIELD:
            case BUTTONS:
            case PROBLEM:
                state.sub = Math.max(0, Math.min(Rows.count(row) - 1, state.sub + by));
                break;
            case TOGGLE:
            case MOD:
                if (row.value() != null) view.step(kind, () -> row.<Boolean>value().set(by > 0));
                break;
            case CHOICE:
                view.step(kind, () -> row.choose(Math.max(0, Math.min(row.options.size() - 1, row.chosen + by))));
                break;
            case SLIDER:
                slide(row, row.mute == null ? by : by * VOLUME_STEP);
                break;
            case COLOR:
                int next = Math.max(0, Math.min(Rows.PALETTE.length - 1, Rows.paletteIndex(row) + by));
                view.step(kind, () -> Rows.setRgb(row, Rows.PALETTE[next]));
                break;
            default:
                if (by < 0) toSide();
        }
    }

    private void toSide() {
        if (!view.places.isEmpty()) enter(Region.SIDE, 1);
    }

    private void activate(RowData row, boolean enter) {
        switch (row.kind) {
            case CELLS:
                if (state.sub < row.count) view.step(null, ((CellData) row.cells.apply(state.sub)).action);
                break;
            case FIELD:
            case BUTTONS:
            case PROBLEM:
                int at = row.kind == Kind.FIELD ? state.sub - 1 : state.sub;
                if (at < 0) state.start = row.id + "/0";
                else if (at < row.buttons.size()) press(row.buttons.get(at));
                break;
            case TOGGLE:
                view.step(null, () -> row.<Boolean>value().set(!Boolean.TRUE.equals(row.<Boolean>value().get())));
                break;
            case MOD:
                if (enter || row.value() == null) view.step(null, row.open);
                else view.step(null, () -> row.<Boolean>value().set(!row.<Boolean>value().get()));
                break;
            case SLIDER:
                if (!enter && row.mute != null) view.step(null, () -> row.mute.set(!Boolean.TRUE.equals(row.mute.get())));
                else if (row.act != null || row.turn != null) view.step(null, row.act != null ? row.act : row.turn);
                else state.start = row.id + Rows.NUMBER;
                break;
            case COLOR:
                view.rows.turnColor(row);
                break;
            case DROPDOWN:
                DropDown.open(state, row);
                break;
            case KEY:
                state.waiting = row;
                break;
            case FOLD:
                view.turnFold(row).run();
                break;
            default:
                if (row.open != null) view.step(null, row.open);
        }
    }

    private void press(Button button) {
        if (button.action() != null) view.step(null, button.action());
    }
}

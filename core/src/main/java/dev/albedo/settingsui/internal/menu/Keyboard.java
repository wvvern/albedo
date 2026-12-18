// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import java.util.ArrayList;
import java.util.List;

/** What the keys do. The keyboard goes from part to part as they were drawn. */
final class Keyboard {
    private static final String COPY = "c", CUT = "x", PASTE = "v", UNDO = "z", REDO = "y", ALL = "a";
    private static final int PAGE = 5;

    private final MenuView view;
    private final State state;

    Keyboard(MenuView view) {
        this.view = view;
        this.state = view.state;
    }

    /** Returns false for a key that the menu does not use. */
    boolean key(String key, boolean isNew, boolean ctrl, boolean shift) {
        if (state.waiting != null) {
            view.take(key.equals(Keys.ESCAPE) ? null : key);
            return true;
        }
        if (!ctrl && view.isToClose(key)) {
            if (isNew) view.closeWith(key);
            return true;
        }
        if (key.equals(Keys.ESCAPE)) {
            if (state.over != null) view.closeOver();
            else view.back();
            return true;
        }
        if (fieldFocused(state.edit) && field(key, ctrl, shift)) return true;
        String letter = Keys.letter(key, view.host.game.nameOf(key));
        if (ctrl) {
            if (letter.equals(UNDO) || letter.equals(REDO)) view.undo(shift || letter.equals(REDO));
            return letter.equals(UNDO) || letter.equals(REDO);
        }
        return move(key, shift);
    }

    private boolean field(String key, boolean ctrl, boolean shift) {
        Edit edit = state.edit;
        if (ctrl) {
            if (clipboard(edit, Keys.letter(key, view.host.game.nameOf(key)))) return true;
            if (!key.equals(Keys.BACKSPACE) && !key.equals(Keys.DELETE) && !key.equals(Keys.LEFT) && !key.equals(Keys.RIGHT)
                && !key.equals(Keys.HOME) && !key.equals(Keys.END)) {
                return false;
            }
        }
        // It comes as a letter too.
        if (key.equals(Keys.SPACE)) return true;
        if (key.equals(Keys.ENTER) || key.equals(Keys.KEYPAD_ENTER)) {
            view.takeEdit();
            return true;
        }
        boolean[] used = {false};
        view.step(edit.id, () -> used[0] = edit.key(key, ctrl, shift));
        return used[0];
    }

    private boolean clipboard(Edit edit, String letter) {
        switch (letter) {
            case COPY:
            case CUT:
                view.host.game.copy(edit.selected());
                if (letter.equals(CUT)) view.step(null, edit::cutSelection);
                return true;
            case PASTE:
                type(view.host.game.clipboard());
                return true;
            case ALL:
                edit.selectAll();
                return true;
            default:
                return false;
        }
    }

    private boolean fieldFocused(Edit edit) {
        return edit != null && (!state.byKey || state.focus == null || edit.id.equals(state.focus));
    }

    void type(String text) {
        Edit edit = state.edit;
        if (fieldFocused(edit)) view.step(edit.id, () -> edit.insert(text));
    }

    private boolean move(String key, boolean shift) {
        Hit now = state.hit(state.focus);
        int across = Keys.across(key), down = Keys.down(key), by = across != 0 ? across : down;
        if (key.equals(Keys.TAB)) {
            tab(now, shift ? -1 : 1);
        } else if (now != null && now.step2d != null && (across != 0 || down != 0)) {
            view.step(now.id, () -> now.step2d.accept(across, down));
        } else if (now != null && now.step != null && by != 0) {
            int steps = across != 0 ? across : -down;
            view.step(now.id, () -> now.step.accept(steps));
        } else if (now != null && now.group != null && matchesAxis(now, across, down)) {
            group(now, groupStep(now, across, down));
        } else if (Keys.page(key) != 0) {
            view.scrollBy(Keys.page(key) * PAGE);
        } else if (down != 0 && (now == null || now.groupColumns == 1)) {
            view.scrollBy(down);
        } else if (key.equals(Keys.DELETE) && now != null && now.more != null) {
            view.run(now.more);
        } else if (key.equals(Keys.ENTER) || key.equals(Keys.KEYPAD_ENTER) || key.equals(Keys.SPACE)) {
            if (now == null || now.click == null) return false;
            view.step(null, now::click);
        } else {
            return false;
        }
        state.byKey = true;
        return true;
    }

    /** The parts that the keyboard reaches now: those of what lies over the page, else all. */
    private List<Hit> reached() {
        List<Hit> parts = new ArrayList<>();
        for (Hit hit : state.hits) {
            if (hit.id.equals("outside")) parts.clear();
            if (hit.hasFocus) parts.add(hit);
        }
        return parts;
    }

    private void tab(Hit now, int by) {
        if (state.over == null || state.edit == null || state.edit.field.live) view.takeEdit();
        List<Hit> parts = reached();
        if (parts.isEmpty()) return;
        int at = parts.indexOf(now);
        Hit next = parts.get(at < 0 ? by > 0 ? 0 : parts.size() - 1 : (at + by + parts.size()) % parts.size());
        if (next.scrolls && (now == null || !now.scrolls)) view.enter(by);
        else focus(next);
    }

    /** The first part of what scrolls, or the last one. Long lists have parts only where they can be seen, so it has scrolled there. */
    void enter(int by) {
        List<Hit> parts = new ArrayList<>();
        for (Hit hit : reached()) if (hit.scrolls) parts.add(hit);
        if (!parts.isEmpty()) focus(parts.get(by > 0 ? 0 : parts.size() - 1));
    }

    private void focus(Hit hit) {
        state.focus = hit.id;
        view.reveal(hit);
        // A field is ready to type in as soon as the keyboard is there.
        if (hit.isField) view.step(null, hit::click);
    }

    private static boolean matchesAxis(Hit hit, int across, int down) {
        if (hit.groupColumns > 1) return across != 0 || down != 0;
        return hit.groupColumns == 1 ? across != 0 : down != 0;
    }

    private static int groupStep(Hit hit, int across, int down) {
        if (hit.groupColumns > 1) return across != 0 ? across : down * hit.groupColumns;
        return hit.groupColumns == 1 ? across : down;
    }

    private void group(Hit now, int by) {
        List<Hit> group = new ArrayList<>();
        for (Hit hit : state.hits) if (now.group.equals(hit.group) && hit.click != null) group.add(hit);
        if (group.isEmpty()) return;
        int at = group.indexOf(now);
        Hit next = group.get(Math.floorMod((at < 0 ? 0 : at) + by, group.size()));
        if (next == now) return;
        if (state.over == null) view.step(null, next::click);
        state.focus = next.id;
        view.reveal(next);
    }
}

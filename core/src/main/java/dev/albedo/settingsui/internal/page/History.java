// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Settings;
import dev.albedo.settingsui.api.Store;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * The steps that Undo takes back. The menu says where a gesture begins and ends; all edits in between are one step. An edit without a
 * gesture, such as that of a key in the game, is a step of its own.
 */
public final class History<S> implements Store<S> {
    static final int STEPS = 100;

    private static final class Step<S> {
        final S state;
        // The page that was open.
        final List<String> path;

        Step(S state, List<String> path) {
            this.state = state;
            this.path = path;
        }
    }

    private final Settings<S> settings;
    private final Deque<Step<S>> past = new ArrayDeque<>(), undone = new ArrayDeque<>();
    private S last;
    private Object gesture;
    private List<String> path = Collections.emptyList();
    private boolean inGesture, hasStep, unsaved;

    public History(Settings<S> settings) {
        this.settings = settings;
    }

    @Override
    public S get() {
        S now = settings.now();
        if (last != null && now != last && !now.equals(last)) {
            past.clear();
            undone.clear();
            hasStep = false;
        }
        last = now;
        return now;
    }

    @Override public void set(S next) { edit(before -> next); }

    @Override
    public void edit(UnaryOperator<S> change) {
        if (!inGesture) {
            gesture = null;
            hasStep = false;
        }
        S before = get(), next = change.apply(before);
        if (next.equals(before)) return;
        settings.show(next);
        last = settings.now();
        unsaved = true;
        if (!last.equals(next)) {
            // The mod did not take it, because of a change from outside. A step back would write over that.
            past.clear();
            undone.clear();
            hasStep = false;
            if (!inGesture) end();
            return;
        }
        if (!hasStep) past.push(new Step<>(before, path));
        if (past.size() > STEPS) past.removeLast();
        undone.clear();
        hasStep = true;
        if (!inGesture) end();
    }

    /** kind: edits go into the step of the gesture before when both have the same kind. Null for one that stands alone. */
    public void begin(Object kind, List<String> openPath) {
        if (kind == null || !kind.equals(gesture) || !openPath.equals(path)) hasStep = false;
        gesture = kind;
        path = openPath;
        inGesture = true;
    }

    public void end() {
        inGesture = false;
        S now = get();
        if (hasStep && past.peek().state.equals(now)) {
            past.pop();
            hasStep = false;
        }
        if (gesture == null) hasStep = false;
        if (!unsaved) return;
        unsaved = !settings.keep();
    }

    public void left() {
        gesture = null;
        try {
            end();
        } finally {
            path = Collections.emptyList();
            settings.left();
        }
    }

    public boolean canUndo() {
        get();
        return !past.isEmpty();
    }

    /** The step that Undo takes back now, to see whether it is still the same one. Null for none. */
    public Object next() { return past.peek(); }

    /** False when the mod could not save the last change. The next change saves it too. */
    public boolean isSaved() { return !unsaved; }

    /** The page where the last undone or repeated step was made. */
    public List<String> path() { return path; }

    /** Returns false when there is nothing to take back. */
    public boolean undo() { return move(past, undone); }

    public boolean redo() { return move(undone, past); }

    private boolean move(Deque<Step<S>> from, Deque<Step<S>> to) {
        boolean held = inGesture;
        gesture = null;
        end();
        inGesture = held;
        S now = get();
        if (from.isEmpty()) return false;
        Step<S> step = from.peek();
        settings.show(step.state);
        from.pop();
        to.push(new Step<>(now, step.path));
        path = step.path;
        last = settings.now();
        unsaved = true;
        unsaved = !settings.keep();
        return true;
    }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.internal.page.RowData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class State {
    static final class Over {
        final String owner;
        final String anchor;
        final float[] pointer;
        int entry = -1;
        float scroll;
        boolean isNew = true;
        float[] box;
        float[] at, size;
        Sizes sizes;
        /** Inline validation error shown inside a form popup, and the text that triggered it, or null. */
        String error, errorFor;

        Over(String owner, String anchor, float[] pointer) {
            this.owner = owner;
            this.anchor = anchor;
            this.pointer = pointer;
        }
    }

    static final class Carried {
        final String list;
        final int from;
        int to;

        Carried(String list, int from) {
            this.list = list;
            this.from = to = from;
        }
    }

    static final class Note {
        final String text;
        final boolean hasUndo;
        /** True for an error or warning toast accented in red. */
        final boolean isError;
        final long until;
        private List<String> path;
        private Object step;

        Note(String text, boolean hasUndo, boolean isError, long until) {
            this.text = text;
            this.hasUndo = hasUndo;
            this.isError = isError;
            this.until = until;
        }

        boolean isOld(long now, List<String> pathNow, Object stepNow) {
            if (path == null) {
                path = pathNow;
                step = stepNow;
            }
            return now >= until || !path.equals(pathNow) || step != stepNow;
        }
    }

    static final class Turned {
        final String id;
        final long since;

        Turned(String id, long since) {
            this.id = id;
            this.since = since;
        }
    }

    final List<Hit> hits = new ArrayList<>();
    final List<Label> labels = new ArrayList<>();

    boolean down;
    Hit pressed;
    float[] tap;
    Carried carried;
    boolean byKey;
    String focus;
    Edit edit;
    String start;
    private Set<String> rows;
    String reveal;
    int enters;
    String waiting;
    Over over;
    Turned turned;
    Hsv hsv;

    Note note;

    Hit hit(String id) {
        if (id != null) for (Hit hit : hits) if (hit.id.equals(id)) return hit;
        return null;
    }

    Hit hitAt(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).has(x, y)) return hits.get(i);
        return null;
    }

    void closeOver() {
        if (over == null) return;
        focus = over.anchor;
        over = null;
        hsv = null;
        edit = null;
    }

    void follow(List<RowData> now) {
        Set<String> ids = new HashSet<>();
        List<String> found = new ArrayList<>();
        for (RowData row : now) {
            ids.add(row.id);
            if (rows == null ? row.chosen : !rows.contains(row.id)) found.add(row.id);
        }
        rows = ids;
        if (found.size() == 1) reveal = found.get(0) + "/row";
    }

    void resetForPage() {
        rows = null;
        over = null;
        hsv = null;
        edit = null;
        carried = null;
        focus = start = reveal = waiting = null;
        enters = 0;
    }
}

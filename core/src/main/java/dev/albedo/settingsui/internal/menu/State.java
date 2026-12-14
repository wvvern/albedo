// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import java.util.ArrayList;
import java.util.List;

/** What an open menu knows between two builds, besides the settings. */
final class State {
    /** What lies over the page. */
    static final class Over {
        /** The part that says what is in it. */
        final String owner;
        /** The part that it stands beside, which gets the keyboard back. */
        final String anchor;
        /** The pointer, for a menu of the right button, in place of the part. */
        final float[] pointer;
        /** The entry of the menu that opened something in place of it, or -1. */
        int entry = -1;
        float scroll;
        boolean isNew = true;
        /** Where it was drawn: left, top, right, bottom. */
        float[] box;

        Over(String owner, String anchor, float[] pointer) {
            this.owner = owner;
            this.anchor = anchor;
            this.pointer = pointer;
        }
    }

    /** A thing on its way to another place in its list. */
    static final class Carried {
        final String list;
        final int from;
        int to;

        Carried(String list, int from) {
            this.list = list;
            this.from = to = from;
        }
    }

    /** The switch that moves now, and since when. */
    static final class Turned {
        final String id;
        final long since;

        Turned(String id, long since) {
            this.id = id;
            this.since = since;
        }
    }

    // Made by each build.
    final List<Hit> hits = new ArrayList<>();
    /** The words that were drawn, for the checks. */
    final List<Label> labels = new ArrayList<>();

    boolean down;
    /** The part that was pressed, until the button is free again. */
    Hit pressed;
    Carried carried;
    /** The keyboard was used last, so its ring shows. */
    boolean byKey;
    /** The part that has the keyboard. */
    String focus;
    Edit edit;
    /** The row or field that starts in the next build, see Menu.edit. */
    String start;
    /** The part that comes into view after the next build. */
    String reveal;
    /** Where the keyboard comes into the page in the next build: 1 at its first part, -1 at its last one, else 0. */
    int enters;
    /** The key button that waits for a key. */
    String waiting;
    Over over;
    Turned turned;
    /** Hue and saturation of the open color, which a gray does not tell. */
    Hsv hsv;

    String note;
    Runnable noteUndo;
    /** The step that it takes back. */
    Object noteStep;
    long noteUntil;

    Hit hit(String id) {
        if (id != null) for (Hit hit : hits) if (hit.id.equals(id)) return hit;
        return null;
    }

    /** The one on top. */
    Hit hitAt(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).has(x, y)) return hits.get(i);
        return null;
    }

    /** Back to the part that opened it. */
    void closeOver() {
        if (over == null) return;
        focus = over.anchor;
        over = null;
        hsv = null;
        edit = null;
    }

    /** Another page opens. */
    void forget() {
        over = null;
        hsv = null;
        edit = null;
        carried = null;
        focus = start = reveal = waiting = null;
        enters = 0;
    }
}

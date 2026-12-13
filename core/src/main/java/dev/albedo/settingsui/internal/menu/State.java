// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.internal.page.RowData;

import java.util.ArrayList;
import java.util.List;

/** What an open menu knows between two builds, besides the settings. */
final class State {
    enum Region { SIDE, TOP, PAGE, FOOT }

    interface Point {
        void at(float x, float y);
    }

    /** A place that takes the mouse, as it was drawn. */
    static final class Hit {
        final String id;
        final float x, y, w, h;
        /** Null for one that only blocks what is below it. */
        Point click, drag;
        /** The id of the row that gets the focus. */
        String row;
        int sub;
        /** What the narrator says. */
        String spoken = "";

        Hit(String id, float x, float y, float w, float h) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        boolean has(float px, float py) { return px >= x && py >= y && px < x + w && py < y + h; }
    }

    /** Words on the screen, for the checks. */
    static final class Label {
        final String text;
        final float x, y, w;
        /** What was to be shown. */
        final String whole;
        /** A name from outside can be longer than any place for it. */
        final boolean mayBeCut;

        Label(String text, String whole, boolean mayBeCut, float x, float y, float w) {
            this.mayBeCut = mayBeCut;
            this.text = text;
            this.whole = whole;
            this.x = x;
            this.y = y;
            this.w = w;
        }
    }

    /** The ring around what the keyboard is on: left, top, right and bottom. For the checks. */
    float[] ring;

    /** For the rows of the long list on the page: whether the name has a line of its own. */
    boolean[] stacked;
    float stackedWidth, stackedColumn;
    /** A press or a key came, which can change the rows of a list. */
    boolean hadInput;

    // Made by each build.
    final List<Label> labels = new ArrayList<>();
    final List<Hit> hits = new ArrayList<>();
    /** The rows that the keyboard can reach. */
    final List<Spot> order = new ArrayList<>();
    final List<String> topIds = new ArrayList<>(), footIds = new ArrayList<>();
    int tabAt;
    private int lastIndex;

    boolean down;
    String pressed;
    Point dragging;

    // The keyboard. focus: the id of a row, or of a button above or below the page.
    boolean byKey;
    Region region;
    String focus;
    int sub;
    /** The row to scroll to, with room around it or as the first one. */
    String reveal, revealTop;

    Edit edit;
    /** The field that opens in the next build, with a letter that was typed already. */
    String start, startWith;
    /** The row whose color square is open. */
    String color;
    Hsv hsv;
    /** The row that waits for a key. */
    RowData waiting;

    /** The row whose list is open, the chosen or focused entry, the first one in view, and whether the former must be in view. */
    String list;
    int listAt, listTop;
    boolean listFollows;
    /** Where the list was drawn. Nothing under it takes the mouse. */
    Hit listBox;

    String notice;
    boolean noticeIsBad;
    long noticeUntil;

    Hit hit(String id) {
        for (Hit hit : hits) if (hit.id.equals(id)) return hit;
        return null;
    }

    int lastIndex() { return lastIndex; }

    RowData focused() {
        int i = region == Region.PAGE ? indexOf(focus) : -1;
        return i < 0 ? null : order.get(i).row();
    }

    /** In the order of the rows, or -1. Rows of a long list are made for it only when the row is not where it was. */
    int indexOf(String id) {
        if (id == null) return -1;
        if (lastIndex < order.size() && order.get(lastIndex).row().id.equals(id)) return lastIndex;
        for (int lists = 0; lists < 2; lists++) {
            for (int i = 0; i < order.size(); i++) {
                if (order.get(i).isOfList() == (lists == 1) && order.get(i).row().id.equals(id)) return lastIndex = i;
            }
        }
        return -1;
    }

    void closeList() {
        list = null;
        listBox = null;
    }

    /** Another page opens. */
    void forget() {
        closeList();
        edit = null;
        color = start = startWith = focus = reveal = revealTop = null;
        waiting = null;
        stacked = null;
        sub = 0;
    }
}

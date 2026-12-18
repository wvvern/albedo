// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import java.util.function.Predicate;

/** The text that the player types into the open field. Positions never fall inside a letter of two chars. */
final class Edit {
    /** What a field is about, made new in each build. */
    static final class Field {
        final String value;
        final boolean live;
        /** The most letters. */
        final int most;
        /** Takes a text, with each letter when it is live. False: it is wrong. */
        final Predicate<String> put;
        /** Its letters are the digits of a color. */
        boolean isCode;

        Field(String value, boolean live, int most, Predicate<String> put) {
            this.value = value;
            this.live = live;
            this.most = most;
            this.put = put;
        }
    }

    static final int SHORT = 128, LONG = 1 << 20;
    private static final char SECTION = 0xA7, DELETE = 0x7F;

    final String id;
    Field field;
    String text;
    int at;
    /** Selection anchor, or -1 when there is no active selection. */
    int mark = -1;
    /** How far the text is moved to the left (or up for multiline), in units. */
    float scroll;

    Edit(String id, Field field) {
        this.id = id;
        this.field = field;
        text = field.value;
        at = text.length();
        if (!field.live && !text.isEmpty()) mark = 0;
    }

    boolean hasSelection() { return mark >= 0 && mark != at; }

    int selStart() { return mark < 0 ? at : Math.min(mark, at); }

    int selEnd() { return mark < 0 ? at : Math.max(mark, at); }

    String selected() { return hasSelection() ? text.substring(selStart(), selEnd()) : text; }

    void selectAll() {
        mark = text.isEmpty() ? -1 : 0;
        at = text.length();
    }

    void insert(String typed) {
        if (typed == null) return;
        StringBuilder clean = new StringBuilder();
        for (char c : typed.toCharArray()) if (c >= ' ' && c != DELETE && c != SECTION) clean.append(c);
        // A whole color code takes the place of the one that is there.
        boolean replacesAll = field.isCode && Hsv.read(clean.toString()) != null;
        int from = replacesAll ? 0 : selStart(), to = replacesAll ? text.length() : selEnd();
        String before = text.substring(0, from), after = text.substring(to);
        if (clean.length() == 0 || before.length() + after.length() + clean.length() > field.most) return;
        change(before + clean + after, before.length() + clean.length());
    }

    /** Returns false for a key that does nothing in a field. */
    boolean key(String key, boolean ctrl, boolean shift) {
        switch (key) {
            case Keys.BACKSPACE:
                return delete(true, ctrl);
            case Keys.DELETE:
                return delete(false, ctrl);
            case Keys.LEFT:
                return move(ctrl ? wordBefore() : !shift && hasSelection() ? selStart() : before(), shift);
            case Keys.RIGHT:
                return move(ctrl ? wordAfter() : !shift && hasSelection() ? selEnd() : after(), shift);
            case Keys.HOME:
                return move(0, shift);
            case Keys.END:
                return move(text.length(), shift);
            default:
                return false;
        }
    }

    private boolean delete(boolean backwards, boolean word) {
        if (hasSelection()) {
            deleteSelection();
            return true;
        }
        if (backwards && at > 0) {
            int from = word ? wordBefore() : before();
            change(text.substring(0, from) + text.substring(at), from);
        } else if (!backwards && at < text.length()) {
            int to = word ? wordAfter() : after();
            change(text.substring(0, at) + text.substring(to), at);
        }
        return true;
    }

    private boolean move(int place, boolean shift) {
        if (shift) {
            if (mark < 0) mark = at;
            at = snap(place);
            if (mark == at) mark = -1;
            return true;
        }
        return moveTo(place);
    }

    boolean moveTo(int place) {
        at = snap(place);
        mark = -1;
        return true;
    }

    private int snap(int place) {
        return place > 0 && place < text.length() && Character.isLowSurrogate(text.charAt(place)) ? place - 1 : place;
    }

    private int before() { return at == 0 ? 0 : text.offsetByCodePoints(at, -1); }

    private int after() { return at == text.length() ? at : text.offsetByCodePoints(at, 1); }

    private int wordBefore() {
        int pos = at;
        while (pos > 0 && !isWord(text.codePointBefore(pos))) pos = text.offsetByCodePoints(pos, -1);
        while (pos > 0 && isWord(text.codePointBefore(pos))) pos = text.offsetByCodePoints(pos, -1);
        return pos;
    }

    private int wordAfter() {
        int pos = at;
        while (pos < text.length() && !isWord(text.codePointAt(pos))) pos = text.offsetByCodePoints(pos, 1);
        while (pos < text.length() && isWord(text.codePointAt(pos))) pos = text.offsetByCodePoints(pos, 1);
        return pos;
    }

    private static boolean isWord(int cp) { return Character.isLetterOrDigit(cp) || cp == '_'; }

    private void deleteSelection() {
        int from = selStart();
        change(text.substring(0, from) + text.substring(selEnd()), from);
    }

    void cutSelection() {
        if (hasSelection()) deleteSelection();
        else change("", 0);
    }

    void change(String next, int place) {
        text = next;
        at = place;
        mark = -1;
        if (field.live) field.put.test(next);
    }
}

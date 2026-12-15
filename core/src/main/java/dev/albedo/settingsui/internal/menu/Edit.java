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
    /** The whole text is chosen: the next letter replaces it. */
    boolean all;
    /** How far the text is moved to the left, in units. */
    float scroll;

    Edit(String id, Field field) {
        this.id = id;
        this.field = field;
        text = field.value;
        at = text.length();
        all = !field.live && !text.isEmpty();
    }

    void insert(String typed) {
        StringBuilder clean = new StringBuilder();
        for (char c : typed.toCharArray()) if (c >= ' ' && c != DELETE && c != SECTION) clean.append(c);
        // A whole color code takes the place of the one that is there.
        boolean replaces = all || field.isCode && Hsv.read(clean.toString()) != null;
        String before = replaces ? "" : text.substring(0, at), after = replaces ? "" : text.substring(at);
        if (clean.length() == 0 || before.length() + after.length() + clean.length() > field.most) return;
        change(before + clean + after, before.length() + clean.length());
    }

    /** Returns false for a key that does nothing in a field. */
    boolean key(String key) {
        switch (key) {
            case Keys.BACKSPACE:
                if (all) change("", 0);
                else if (at > 0) change(text.substring(0, before()) + text.substring(at), before());
                return true;
            case Keys.DELETE:
                if (all) change("", 0);
                else if (at < text.length()) change(text.substring(0, at) + text.substring(after()), at);
                return true;
            case Keys.LEFT:
                return moveTo(all ? 0 : before());
            case Keys.RIGHT:
                return moveTo(all ? text.length() : after());
            case Keys.HOME:
                return moveTo(0);
            case Keys.END:
                return moveTo(text.length());
            default:
                return false;
        }
    }

    boolean moveTo(int place) {
        at = place > 0 && place < text.length() && Character.isLowSurrogate(text.charAt(place)) ? place - 1 : place;
        all = false;
        return true;
    }

    private int before() { return at == 0 ? 0 : text.offsetByCodePoints(at, -1); }

    private int after() { return at == text.length() ? at : text.offsetByCodePoints(at, 1); }

    void change(String next, int place) {
        text = next;
        at = place;
        all = false;
        if (field.live) field.put.test(next);
    }
}

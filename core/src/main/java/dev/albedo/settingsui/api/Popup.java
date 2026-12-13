// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/** What a button opens over the page: a menu, or a field with a button. */
public final class Popup {
    private final List<Button> entries;
    private final Text name, hint;
    private final String first;
    private final Predicate<String> take;
    private final boolean lines;

    private Popup(List<Button> entries, Text name, Text hint, String first, Predicate<String> take, boolean lines) {
        this.entries = entries;
        this.name = name;
        this.hint = hint;
        this.first = first;
        this.take = take;
        this.lines = lines;
    }

    public static Popup menu(List<Button> entries) {
        return new Popup(entries, null, null, "", null, false);
    }

    public static Popup menu(Button... entries) { return menu(Arrays.asList(entries)); }

    /** One line of text. name: what the button says. first: the text that stands there at first. take: false keeps it open. */
    public static Popup ask(Text name, Text hint, String first, Predicate<String> take) {
        return new Popup(Collections.emptyList(), name, hint, first, take, false);
    }

    /** The same for a long text that the player pastes. */
    public static Popup paste(Text name, Text hint, Predicate<String> take) {
        return new Popup(Collections.emptyList(), name, hint, "", take, true);
    }

    public boolean isMenu() { return take == null; }

    public List<Button> entries() { return entries; }

    public Text name() { return name; }

    public Text hint() { return hint; }

    public String first() { return first; }

    public Predicate<String> take() { return take; }

    public boolean hasLines() { return lines; }
}

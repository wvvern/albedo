// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class Popup {
    private final List<Button> entries;
    private final Text name, hint;
    private final String first;
    private final Predicate<String> take;
    private final Function<String, Text> check;
    private final boolean lines;

    private Popup(List<Button> entries, Text name, Text hint, String first, Predicate<String> take, Function<String, Text> check, boolean lines) {
        this.entries = entries.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(entries));
        this.name = name;
        this.hint = hint;
        this.first = first == null ? "" : first;
        this.take = take;
        this.check = check;
        this.lines = lines;
    }

    public static Popup menu(List<Button> entries) {
        return new Popup(entries, null, null, "", null, null, false);
    }

    public static Popup menu(Button... entries) { return menu(Arrays.asList(entries)); }

    public static Popup ask(Text name, Text hint, String first, Predicate<String> take) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(hint, "hint");
        Objects.requireNonNull(take, "take");
        return new Popup(Collections.emptyList(), name, hint, first, take, null, false);
    }

    /** One line of text with inline validation. check: returns null when accepted, or an error message to show inside the popup. */
    public static Popup askChecked(Text name, Text hint, String first, Function<String, Text> check) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(hint, "hint");
        Objects.requireNonNull(check, "check");
        return new Popup(Collections.emptyList(), name, hint, first, null, check, false);
    }

    public static Popup paste(Text name, Text hint, Predicate<String> take) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(hint, "hint");
        Objects.requireNonNull(take, "take");
        return new Popup(Collections.emptyList(), name, hint, "", take, null, true);
    }

    /** Multi-line paste with inline validation. check: returns null when accepted, or an error message to show inside the popup. */
    public static Popup pasteChecked(Text name, Text hint, Function<String, Text> check) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(hint, "hint");
        Objects.requireNonNull(check, "check");
        return new Popup(Collections.emptyList(), name, hint, "", null, check, true);
    }

    public boolean isMenu() { return take == null && check == null; }

    public List<Button> entries() { return entries; }

    public Text name() { return name; }

    public Text hint() { return hint; }

    public String first() { return first; }

    /** Null for menus and checked popups. */
    public Predicate<String> take() { return take; }

    /** Null unless constructed with an error-returning validator. */
    public Function<String, Text> check() { return check; }

    public boolean hasLines() { return lines; }
}

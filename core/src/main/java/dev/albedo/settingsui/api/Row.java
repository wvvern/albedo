// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.RowData;

import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;

/**
 * One line of a page: most often a name and a control. A row whose value differs from its base gets a mark and can be reset, and is listed
 * on the page Changes. Settings that have no effect now are left out of the page.
 */
public interface Row {
    /** A word above a group of rows. */
    static Row heading(Text text) { return RowData.of(RowData.Kind.HEADING, text).section(); }

    /** A line of text, such as "No sound". */
    static Row note(Text text) { return RowData.of(RowData.Kind.NOTE, text); }

    /** Something is wrong, such as "Not found", in red. with(...) puts the buttons that help behind it. */
    static Row problem(Text text) { return RowData.of(RowData.Kind.PROBLEM, text); }

    /** A value that the menu does not change. */
    static Row fact(Text name, Text value) { return RowData.of(RowData.Kind.FACT, name).value(value); }

    static Row toggle(Text name, Value<Boolean> value) { return RowData.toggle(name, value); }

    /** One of a few named values. */
    static <T> Row choice(Text name, Value<T> value, List<T> values, Function<T, Text> names) { return RowData.choice(name, value, values, names); }

    static Row slider(Text name, Value<Integer> value, int min, int max) { return RowData.slider(name, RowData.numbers(value), min, max, 1); }

    static Row slider(Text name, Value<Double> value, double min, double max, double step) { return RowData.slider(name, value, min, max, step); }

    /** A color as 0xAARRGGBB, opaque unless the row has opacity(). */
    static Row color(Text name, Value<Integer> argb) { return RowData.color(name, argb); }

    /**
     * A line of text over the whole width. It counts with Enter or a click elsewhere; a text that is not valid stays in the field, in red. The
     * name is what the empty field and the narrator say.
     */
    static Row field(Text name, Value<String> value, Predicate<String> valid) { return RowData.field(name, value, valid, false); }

    /** A field where each letter counts at once. hint: what the empty field says. */
    static Row filter(Text hint, Value<String> value) { return RowData.field(hint, value, text -> true, true); }

    /**
     * A key such as "key.keyboard.f6", or null for none. use: the same words as for this key in InstalledMod.keys(). The row names every other
     * use of the key.
     */
    static Row key(Text name, Text use, Value<String> key) { return RowData.key(name, use, key); }

    /** Something with a page of its own, or that opens rows below it. open: null when there is nothing to open. */
    static Row link(Text name, Runnable open) { return RowData.link(name, open); }

    static Row buttons(Button... buttons) { return RowData.of(RowData.Kind.BUTTONS, buttons[0].name()).with(buttons); }

    /** Names in columns. The menu asks only for the cells in view. name: not drawn on the page itself, but the narrator and Changes need it. */
    static Row cells(Text name, int count, IntFunction<Cell> cells) { return RowData.cells(name, count, cells); }

    static Row cells(Text name, List<Cell> cells) { return cells(name, cells.size(), cells::get); }

    /**
     * Very many rows, such as all sounds. The menu asks only for the rows in view, so their number and what a filter leaves come from the mod.
     * Each is a slider, a toggle or a link, with all that such a row can have: mute, action, opens, depth, detail. Not for half rows, and not
     * for rows that contain others. The page Changes does not look at them, see Pages.changes.
     */
    static Row list(int count, IntFunction<Row> rows) { return RowData.list(count, rows); }

    /** Rarer settings, behind the word More. Closed, the line says what the player changed in there. */
    static Row more(Row... rows) { return RowData.more(rows); }

    /** The same with a name of its own, and what the closed line says. */
    static Row fold(Text name, Text value, Row... rows) { return RowData.fold(name, value, rows); }

    // ---- for every row

    /** Needed when two rows of a page have the same name, or the name comes from the player. Never from the number of the row. */
    Row id(String id);

    /** A technical name, such as the id of a sound. It shows with the mouse or the keyboard on the row. */
    Row detail(String technicalName);

    /** More room above: here begins a group. */
    Row section();

    /** Less room above: it belongs to the row before. */
    Row close();

    /** Shares its line with another half where there is room. */
    Row half();

    /**
     * Tells the menu itself that the player changed it, for rows without a value. reset brings the old state back. Names in columns then show all
     * of them on the page Changes: for a long list, make them unlisted and add a link with the value to Pages.changes.
     */
    Row changed(boolean changed, Runnable reset);

    /** Is not listed on the page Changes, because the mod lists it there in another form. */
    Row unlisted();

    /** What the key Delete does on this row, if it was not changed. */
    Row remove(Runnable remove);

    // ---- sliders

    /** What stands at the right, in place of the plain number. */
    Row shown(DoubleFunction<Text> words);

    /** The slider stands for several things, and some of them have another number: it says Mixed in place of its own. */
    Row mixed(boolean mixed);

    /** A word Mute behind the slider. The value stays while it is muted. */
    Row mute(Value<Boolean> muted);

    /** A word beside the name that shows under the mouse and with keyboard focus, such as Play, or always. The name does it too. */
    Row action(Text word, boolean always, Runnable action);

    /** An entry of a tree, so many steps to the right. */
    Row depth(int steps);

    /** An entry of a tree with more entries in it. */
    Row opens(boolean open, Runnable turn);

    // ---- colors

    /** The color has an opacity too. */
    Row opacity();

    // ---- links and folds

    /** What stands at the right. */
    Row value(Text value);

    Row swatch(Swatch swatch);

    /** Below a link: it is open now. A fold: it is open from the start where the menu is high. */
    Row open();

    // ---- fields

    /** Buttons behind a field or a problem. */
    Row with(Button... buttons);

    /** What an empty field says. */
    Row hint(Text hint);

    /** What Enter does in a filter. */
    Row enter(Runnable enter);

    // ---- cells

    /** At most so many columns, each at least so wide. A name that is not data() gets more room when it needs it. */
    Row columns(int most, float width);

    /** Without a ground behind each cell. */
    Row plain();
}

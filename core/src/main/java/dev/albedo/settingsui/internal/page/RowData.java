// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Cell;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Swatch;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;

/** A row with every part that any kind of row can have. */
public final class RowData implements Row {
    public enum Kind { HEADING, NOTE, PROBLEM, FACT, TOGGLE, CHOICE, SLIDER, COLOR, FIELD, KEY, LINK, BUTTONS, CELLS, LIST, FOLD, MOD }

    public final Kind kind;
    public final Text name;
    public String id, detail;
    public boolean mixed, section, close, half, unlisted;
    // The word Reset stands in the row, as on the page Changes.
    public boolean word;
    private Value<?> value;
    // Not null only when the mod says it.
    private Boolean changed;
    private Runnable reset;
    public Runnable remove;

    // Choices.
    public List<Text> options = Collections.emptyList();
    public int chosen = -1;
    private List<?> values;
    // Sliders.
    public double min, max, step;
    public DoubleFunction<Text> shown = Text::number;
    public Value<Boolean> mute;
    public Text action;
    public boolean actionAlways;
    public Runnable act;
    public int depth;
    public Boolean branch;
    public Runnable turn;
    // Colors.
    public boolean opacity;
    // Links, folds and facts.
    public Text text;
    public Swatch swatch;
    public Runnable open;
    public boolean isOpen;
    public List<RowData> rows = Collections.emptyList();
    // Fields.
    public Predicate<String> valid;
    public boolean live;
    public Text hint;
    public Runnable enter;
    public List<Button> buttons = Collections.emptyList();
    // Keys.
    public Text use;
    // Cells.
    public int count;
    public IntFunction<Cell> cells;
    public IntFunction<Row> list;
    // A row of a list: as it was when the list was measured.
    public Boolean stacked;
    public int columns = 1;
    public float columnWidth;
    public boolean plain;

    private RowData(Kind kind, Text name) {
        this.kind = kind;
        this.name = name;
        this.id = name.isData() ? name.get() : name.key();
    }

    public static RowData of(Kind kind, Text name) {
        return new RowData(kind, name);
    }

    private static RowData of(Kind kind, Text name, Value<?> value) {
        RowData row = new RowData(kind, name);
        row.value = value;
        return row;
    }

    public static Row toggle(Text name, Value<Boolean> value) {
        return of(Kind.TOGGLE, name, value);
    }

    public static <T> Row choice(Text name, Value<T> value, List<T> values, Function<T, Text> names) {
        RowData row = of(Kind.CHOICE, name, value);
        row.options = new ArrayList<>();
        for (T each : values) row.options.add(names.apply(each));
        row.values = values;
        row.chosen = values.indexOf(value.get());
        return row;
    }

    public static Row slider(Text name, Value<Double> value, double min, double max, double step) {
        RowData row = of(Kind.SLIDER, name, value);
        row.min = min;
        row.max = max;
        row.step = step;
        return row;
    }

    public static Row color(Text name, Value<Integer> argb) {
        return of(Kind.COLOR, name, argb);
    }

    public static Row field(Text name, Value<String> value, Predicate<String> valid, boolean live) {
        RowData row = of(Kind.FIELD, name, value);
        row.valid = valid;
        row.live = live;
        row.hint = name;
        return row;
    }

    public static Row key(Text name, Text use, Value<String> key) {
        RowData row = of(Kind.KEY, name, key);
        row.use = use;
        return row;
    }

    public static Row link(Text name, Runnable open) {
        RowData row = new RowData(Kind.LINK, name);
        row.open = open;
        return row;
    }

    public static Row cells(Text name, int count, IntFunction<Cell> cells) {
        RowData row = new RowData(Kind.CELLS, name);
        row.count = count;
        row.cells = cells;
        return row;
    }

    public static Row list(int count, IntFunction<Row> rows) {
        RowData row = new RowData(Kind.LIST, Text.data("list"));
        row.count = count;
        row.list = rows;
        return row;
    }

    public static Row more(Row... rows) {
        return fold(Text.of("albedo.ui.more"), null, rows);
    }

    public static Row fold(Text name, Text value, Row... rows) {
        RowData row = new RowData(Kind.FOLD, name);
        row.text = value;
        row.rows = new ArrayList<>();
        for (Row inner : rows) row.rows.add((RowData) inner);
        row.section = true;
        return row;
    }

    /** A mod on the home page. */
    public static RowData mod(String id, Text name, Value<Boolean> on, Runnable open) {
        RowData row = of(Kind.MOD, name, on);
        row.id = id;
        row.open = open;
        row.close = true;
        return row;
    }

    public static Value<Double> numbers(Value<Integer> value) {
        return new Value<Double>() {
            @Override public Double get() { return asDouble(value.get()); }

            @Override public void set(Double next) { value.set((int) Math.round(next)); }

            @Override public Double base() { return asDouble(value.base()); }

            @Override public boolean isChanged() { return value.isChanged(); }

            @Override public void reset() { value.reset(); }
        };
    }

    private static Double asDouble(Integer number) {
        return number == null ? null : (double) number;
    }

    // ---- for the menu

    @SuppressWarnings("unchecked")
    public <T> Value<T> value() {
        return (Value<T>) value;
    }

    public boolean isChanged() {
        return changed != null ? changed : value != null && value.isChanged() || mute != null && mute.isChanged();
    }

    public boolean canReset() {
        return isChanged() && (changed == null || reset != null);
    }

    public void reset() {
        if (changed != null) {
            reset.run();
            return;
        }
        value.reset();
        if (mute != null) mute.reset();
    }

    public void choose(int index) {
        this.<Object>value().set(values.get(index));
    }

    /** "Outline 20%", for the line of a closed fold and for the narrator. Empty for a row without a value. */
    public String words() {
        if (value == null) return text == null ? "" : text.get();
        Object now = value.get();
        if (mute != null && Boolean.TRUE.equals(mute.get())) return Text.of("albedo.ui.muted").get();
        if (mixed || now == null && kind != Kind.KEY && kind != Kind.FIELD) return Text.of("albedo.ui.mixed").get();
        switch (kind) {
            case TOGGLE:
            case MOD:
                return Text.of(Boolean.TRUE.equals(now) ? "albedo.ui.on" : "albedo.ui.off").get();
            case CHOICE:
                return chosen < 0 ? Text.of("albedo.ui.mixed").get() : options.get(chosen).get();
            case SLIDER:
                return shown.apply((Double) now).get();
            case COLOR:
                return String.format("#%06X", (Integer) now & 0xFFFFFF);
            default:
                return now == null ? "" : now.toString();
        }
    }

    // ---- for the mod

    @Override
    public Row id(String name) {
        id = name;
        return this;
    }

    @Override
    public Row detail(String technicalName) {
        detail = technicalName;
        return this;
    }

    @Override
    public Row section() {
        section = true;
        return this;
    }

    @Override
    public Row close() {
        close = true;
        return this;
    }

    @Override
    public Row half() {
        half = true;
        return this;
    }

    @Override
    public Row changed(boolean now, Runnable back) {
        changed = now;
        reset = back;
        return this;
    }

    @Override
    public Row unlisted() {
        unlisted = true;
        return this;
    }

    @Override
    public Row remove(Runnable action) {
        remove = action;
        return this;
    }

    @Override
    public Row shown(DoubleFunction<Text> words) {
        shown = words;
        return this;
    }

    /** The chosen one of names in columns, or -1. */
    public int chosenCell() {
        for (int i = 0; kind == Kind.CELLS && i < count; i++) if (((CellData) cells.apply(i)).chosen) return i;
        return -1;
    }

    @Override
    public Row mixed(boolean some) {
        mixed = some;
        return this;
    }

    @Override
    public Row mute(Value<Boolean> muted) {
        mute = muted;
        return this;
    }

    @Override
    public Row action(Text word, boolean always, Runnable action) {
        this.action = word;
        actionAlways = always;
        act = action;
        return this;
    }

    @Override
    public Row depth(int steps) {
        depth = steps;
        return this;
    }

    @Override
    public Row opens(boolean now, Runnable turns) {
        branch = now;
        turn = turns;
        return this;
    }

    @Override
    public Row opacity() {
        opacity = true;
        return this;
    }

    @Override
    public Row value(Text words) {
        text = words;
        return this;
    }

    @Override
    public Row swatch(Swatch color) {
        swatch = color;
        return this;
    }

    @Override
    public Row open() {
        isOpen = true;
        return this;
    }

    @Override
    public Row with(Button... more) {
        buttons = Arrays.asList(more);
        return this;
    }

    @Override
    public Row hint(Text words) {
        hint = words;
        return this;
    }

    @Override
    public Row enter(Runnable action) {
        enter = action;
        return this;
    }

    @Override
    public Row columns(int most, float width) {
        columns = most;
        columnWidth = width;
        return this;
    }

    @Override
    public Row plain() {
        plain = true;
        return this;
    }
}

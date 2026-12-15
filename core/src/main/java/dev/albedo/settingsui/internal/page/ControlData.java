// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** A control with every part that any kind of control can have. */
public final class ControlData implements Control {
    public enum Kind { TOGGLE, CHOICE, PICKER, SLIDER, COLOR, CHIP, KEY, FIELD, SEARCH, WORD, NOTE, PICTURES }

    public final Kind kind;
    /** Null where the name of the row says it. */
    public final Text name;
    private final Value<?> value;
    public List<Text> options = Collections.emptyList();
    /** The place of the value in the options, or -1. */
    public int chosen = -1;
    private List<?> values = Collections.emptyList();
    public double min, max, step;
    private DoubleFunction<Text> shown;
    public Icon icon;
    /** The alpha of the color is a part of the choice. */
    public boolean isSeeThrough;
    public List<Image> images = Collections.emptyList();

    private ControlData(Kind kind, Text name, Value<?> value) {
        this.kind = kind;
        this.name = name;
        this.value = value;
    }

    public static Control of(Kind kind, Value<?> value) { return new ControlData(kind, null, value); }

    public static Control named(Kind kind, Text name, Value<?> value) { return new ControlData(kind, name, value); }

    public static <T> Control choice(Kind kind, Value<T> value, List<T> values, Function<T, Text> names) {
        ControlData control = new ControlData(kind, null, value);
        control.options = new ArrayList<>();
        for (T each : values) control.options.add(names.apply(each));
        control.values = values;
        control.chosen = values.indexOf(value.get());
        return control;
    }

    public static Control slider(Value<Double> value, double min, double max, double step, DoubleFunction<Text> shown) {
        ControlData control = new ControlData(Kind.SLIDER, null, value);
        control.min = min;
        control.max = max;
        control.step = step;
        control.shown = shown;
        return control;
    }

    public static Control seeThrough(Control color) {
        ((ControlData) color).isSeeThrough = true;
        return color;
    }

    public static Control note(Icon icon, Text word) {
        ControlData control = new ControlData(Kind.NOTE, word, null);
        control.icon = icon;
        return control;
    }

    public static Control pictures(List<Image> images) {
        ControlData control = new ControlData(Kind.PICTURES, null, null);
        control.images = images;
        return control;
    }

    public static Value<Double> numbers(Value<Integer> value) {
        return new Value<Double>() {
            @Override public Double get() { return asDouble(value.get()); }

            @Override public void set(Double next) { value.set((int) Math.round(next)); }

            @Override public void edit(UnaryOperator<Double> change) { value.edit(now -> (int) Math.round(change.apply(asDouble(now)))); }

            @Override public Double base() { return asDouble(value.base()); }

            @Override public boolean isChanged() { return value.isChanged(); }

            @Override public void reset() { value.reset(); }
        };
    }

    private static Double asDouble(Integer number) { return number == null ? null : (double) number; }

    @SuppressWarnings("unchecked")
    public <T> Value<T> value() { return (Value<T>) value; }

    public void choose(int index) { this.<Object>value().set(values.get(index)); }

    /** The value as the player reads it. Empty for a control without one. */
    public String words() {
        if (value == null) return "";
        Object now = value.get();
        boolean mayBeNull = kind == Kind.KEY || kind == Kind.FIELD || kind == Kind.SEARCH;
        if (now == null && !mayBeNull) return Text.of("albedo.ui.mixed").get();
        switch (kind) {
            case TOGGLE:
                return Text.of(Boolean.TRUE.equals(now) ? "albedo.ui.on" : "albedo.ui.off").get();
            case CHOICE:
            case PICKER:
                return chosen < 0 ? String.valueOf(now) : options.get(chosen).get();
            case SLIDER:
                return shown.apply((Double) now).get();
            case COLOR:
            case CHIP:
                return String.format("#%06X", (Integer) now & 0xFFFFFF);
            default:
                return now == null ? "" : now.toString();
        }
    }
}

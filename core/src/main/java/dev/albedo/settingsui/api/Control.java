// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.ControlData;

import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Function;

public interface Control {
    static Control toggle(Value<Boolean> value) { return ControlData.of(ControlData.Kind.TOGGLE, value); }

    static <T> Control choice(Value<T> value, List<T> values, Function<T, Text> names) {
        return ControlData.choice(ControlData.Kind.CHOICE, value, values, names);
    }

    static <T> Control picker(Value<T> value, List<T> values, Function<T, Text> names) {
        return ControlData.choice(ControlData.Kind.PICKER, value, values, names);
    }

    static Control slider(Value<Integer> value, int min, int max, DoubleFunction<Text> shown) {
        return ControlData.slider(ControlData.numbers(value), min, max, 1, shown);
    }

    static Control slider(Value<Double> value, double min, double max, double step, DoubleFunction<Text> shown) {
        return ControlData.slider(value, min, max, step, shown);
    }

    static Control color(Value<Integer> argb) { return ControlData.of(ControlData.Kind.COLOR, argb); }

    static Control chip(Text name, Value<Integer> argb) { return ControlData.named(ControlData.Kind.CHIP, name, argb); }

    static Control seeThrough(Control color) { return ControlData.seeThrough(color); }

    static Control key(Text use, Value<String> key) { return ControlData.named(ControlData.Kind.KEY, use, key); }

    static Control field(Text hint, Value<String> value) { return ControlData.named(ControlData.Kind.FIELD, hint, value); }

    static Control search(Text hint, Value<String> value) { return ControlData.named(ControlData.Kind.SEARCH, hint, value); }

    static Control word(Text word) { return ControlData.named(ControlData.Kind.WORD, word, null); }

    static Control note(Icon icon, Text word) { return ControlData.note(icon, word); }

    static Control pictures(List<Image> images) { return ControlData.pictures(images); }
}

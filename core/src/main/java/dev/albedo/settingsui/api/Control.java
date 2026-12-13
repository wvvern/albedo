// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.ControlData;

import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Function;

/** What stands in a row behind its name, or in a bar. A Button is one too. A value that is null shows as "Mixed". */
public interface Control {
    static Control toggle(Value<Boolean> value) { return ControlData.of(ControlData.Kind.TOGGLE, value); }

    /** One of a few values, side by side. */
    static <T> Control choice(Value<T> value, List<T> values, Function<T, Text> names) {
        return ControlData.choice(ControlData.Kind.CHOICE, value, values, names);
    }

    /** One of many, or of names that the player gave: a menu that opens. */
    static <T> Control picker(Value<T> value, List<T> values, Function<T, Text> names) {
        return ControlData.choice(ControlData.Kind.PICKER, value, values, names);
    }

    /** shown: the number in words, such as Text::percent. Other controls behind it in the row leave it all the room that there is. */
    static Control slider(Value<Integer> value, int min, int max, DoubleFunction<Text> shown) {
        return ControlData.slider(ControlData.numbers(value), min, max, 1, shown);
    }

    static Control slider(Value<Double> value, double min, double max, double step, DoubleFunction<Text> shown) {
        return ControlData.slider(value, min, max, step, shown);
    }

    /** A color as 0xAARRGGBB, with its code. The alpha stays as it is, see seeThrough. */
    static Control color(Value<Integer> argb) { return ControlData.of(ControlData.Kind.COLOR, argb); }

    /** Only the color, for several of them in a row. name: for the narrator. */
    static Control chip(Text name, Value<Integer> argb) { return ControlData.named(ControlData.Kind.CHIP, name, argb); }

    /** A color or a chip whose alpha the player can change too. */
    static Control seeThrough(Control color) { return ControlData.seeThrough(color); }

    /** A key such as "key.keyboard.f6", or null for none. use: the same words as for this key in InstalledMod.keys(). */
    static Control key(Text use, Value<String> key) { return ControlData.named(ControlData.Kind.KEY, use, key); }

    /** A line of text. Each letter counts at once. hint: what the empty field says. */
    static Control field(Text hint, Value<String> value) { return ControlData.named(ControlData.Kind.FIELD, hint, value); }

    static Control search(Text hint, Value<String> value) { return ControlData.named(ControlData.Kind.SEARCH, hint, value); }

    /** A quiet word, such as the style of an exception. It goes when the window is narrow. */
    static Control word(Text word) { return ControlData.named(ControlData.Kind.WORD, word, null); }

    /** A quiet word that stays, with an icon or null, such as "Added". */
    static Control note(Icon icon, Text word) { return ControlData.note(icon, word); }

    /** Small pictures with hard pixels, such as textures. As many as there is room for, and five at most. */
    static Control pictures(List<Image> images) { return ControlData.pictures(images); }
}

package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Rule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** The first choice of each look, where an exception can also leave everything to its place. */
public enum Style {
    AS_PLACE("as", null), VANILLA("vanilla", Appearance.Mode.ORIGINAL), FLAT("flat", Appearance.Mode.SOLID), TINT("tint", Appearance.Mode.RECOLOR),
    ONE_COLOR("one_color", Appearance.Mode.AVERAGE), GRAY("gray", Appearance.Mode.GRAYSCALE), HIDE("hide", Appearance.Mode.HIDDEN),
    LAYERS("layers", Appearance.Mode.LAYERS);

    private static final Set<Appearance.Field> MODE = Collections.unmodifiableSet(EnumSet.of(Appearance.Field.MODE));

    private final String key;
    private final Appearance.Mode mode;

    Style(String key, Appearance.Mode mode) {
        this.key = key;
        this.mode = mode;
    }

    /** The key of the name in the language files, where the one of {@link #AS_PLACE} takes the name of the place. */
    public String text() { return "albedo.style." + key; }

    public static Style of(Appearance.Mode mode) {
        for (Style s : values()) if (s.mode == mode) return s;
        throw new IllegalArgumentException(mode.key());
    }

    /** The styles for all textures of a place. */
    public static List<Style> of(Category c) {
        List<Style> out = new ArrayList<Style>();
        for (Appearance.Mode m : c.supportedModes()) out.add(of(m));
        return out;
    }

    static Style of(CategorySettings cs) { return of(cs.style()); }

    CategorySettings in(CategorySettings cs) { return cs.withStyle(mode); }

    /** The style of an exception, which is {@link #AS_PLACE} only while it sets nothing at all. */
    public static Style of(CategorySettings cs, Rule exception) {
        return exception.usesGlobalLook() ? AS_PLACE : of(cs.lookOf(exception).mode());
    }

    /** The exception with this style as its own one, also when its place has the same. */
    public Rule in(CategorySettings cs, Rule exception) {
        if (mode == null) return exception.withGlobalLook();
        return exception.withFieldOf(Appearance.Field.MODE, new Rule("", Collections.<String>emptyList(), Appearance.of(mode), MODE));
    }
}

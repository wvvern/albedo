package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.Colors;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Chroma;
import dev.albedo.core.config.Rule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** One setting of a look beside its {@link Style}, for a place and for an exception. */
public final class LookSetting<T> {
    private static final BiPredicate<Category, Appearance> PAINTS = (c, a) -> a.changesPixels() && c != Category.SKY && c != Category.CLOUDS;
    private static final BiPredicate<Category, Appearance> TINTS = (c, a) -> a.mode() == Appearance.Mode.RECOLOR;
    private static final BiPredicate<Category, Appearance> RAINBOWS = (c, a) -> PAINTS.test(c, a) && c.hasChroma();
    private static final BiPredicate<Category, Appearance> IN_RAINBOWS = (c, a) -> RAINBOWS.test(c, a) && a.chroma().isOn();

    public static final LookSetting<Integer> COLOR = new LookSetting<Integer>("color", Appearance.Field.COLOR, Appearance::color,
            Appearance::withColor, (c, a) -> a.mode() == Appearance.Mode.SOLID || a.mode() == Appearance.Mode.RECOLOR);
    /** Of the color, in percent. */
    public static final LookSetting<Integer> OPACITY = new LookSetting<Integer>("opacity", Appearance.Field.COLOR,
            a -> Math.round(Colors.alpha(a.color()) * 100 / 255f), (a, v) -> a.withColor(Colors.withAlpha(a.color(), Math.round(v * 255 / 100f))),
            (c, a) -> c != Category.SKY && (a.mode() == Appearance.Mode.SOLID || a.mode() == Appearance.Mode.RECOLOR));
    public static final LookSetting<Integer> DETAIL = new LookSetting<Integer>("detail", Appearance.Field.DETAIL, Appearance::detail,
            (a, v) -> a.withRecolor(v, a.keepColors(), a.keepLight()), TINTS);
    public static final LookSetting<Integer> ORIGINAL_COLORS = new LookSetting<Integer>("original_colors", Appearance.Field.KEEP_COLORS,
            Appearance::keepColors, (a, v) -> a.withRecolor(a.detail(), v, a.keepLight()), TINTS);
    public static final LookSetting<Integer> ORIGINAL_SHADING = new LookSetting<Integer>("original_shading", Appearance.Field.KEEP_LIGHT,
            Appearance::keepLight, (a, v) -> a.withRecolor(a.detail(), a.keepColors(), v), TINTS);
    public static final LookSetting<Integer> RAISED_EDGE = new LookSetting<Integer>("raised_edge", Appearance.Field.BEVEL, Appearance::bevel,
            (a, v) -> a.withEffects(v, a.outline(), a.chroma()), (c, a) -> PAINTS.test(c, a) && c.hasBevel());
    public static final LookSetting<Integer> OUTLINE = new LookSetting<Integer>("outline", Appearance.Field.OUTLINE, Appearance::outline,
            (a, v) -> a.withEffects(a.bevel(), v, a.chroma()), (c, a) -> PAINTS.test(c, a) && c.hasOutline());
    public static final LookSetting<Integer> RAINBOW = rainbow("rainbow", Chroma::strength, Chroma::withStrength, RAINBOWS);
    public static final LookSetting<Integer> RAINBOW_SPEED = rainbow("rainbow_speed", Chroma::speed, Chroma::withSpeed, IN_RAINBOWS);
    public static final LookSetting<Integer> RAINBOW_COLOR = rainbow("rainbow_color", Chroma::saturation,
            (c, v) -> c.withOptions(c.speed(), v, c.brightness()), IN_RAINBOWS);
    public static final LookSetting<Integer> RAINBOW_LIGHT = rainbow("rainbow_light", Chroma::brightness,
            (c, v) -> c.withOptions(c.speed(), c.saturation(), v), IN_RAINBOWS);
    /** Whether the rainbow is only on the outlines. */
    public static final LookSetting<Boolean> RAINBOW_ON = rainbow("rainbow_on", Chroma::edge, Chroma::withEdge,
            (c, a) -> IN_RAINBOWS.test(c, a) && c.hasOutline());
    public static final LookSetting<Appearance.Alpha> SEE_THROUGH = new LookSetting<Appearance.Alpha>("see_through", Appearance.Field.ALPHA,
            Appearance::alpha, Appearance::withAlpha, PAINTS);

    /** In the order of the menu. */
    public static final List<LookSetting<?>> ALL = Collections.unmodifiableList(Arrays.<LookSetting<?>>asList(COLOR, OPACITY, DETAIL,
            ORIGINAL_COLORS, ORIGINAL_SHADING, OUTLINE, RAISED_EDGE, SEE_THROUGH, RAINBOW, RAINBOW_ON, RAINBOW_SPEED, RAINBOW_LIGHT,
            RAINBOW_COLOR));

    private final String id;
    private final Appearance.Field field;
    private final Function<Appearance, T> get;
    private final BiFunction<Appearance, T, Appearance> with;
    private final BiPredicate<Category, Appearance> works;

    private LookSetting(String id, Appearance.Field field, Function<Appearance, T> get, BiFunction<Appearance, T, Appearance> with,
                        BiPredicate<Category, Appearance> works) {
        this.id = id;
        this.field = field;
        this.get = get;
        this.with = with;
        this.works = works;
    }

    private static <T> LookSetting<T> rainbow(String id, Function<Chroma, T> get, BiFunction<Chroma, T, Chroma> with,
                                              BiPredicate<Category, Appearance> works) {
        return new LookSetting<T>(id, Appearance.Field.CHROMA, a -> get.apply(a.chroma()),
                (a, v) -> a.withEffects(a.bevel(), a.outline(), with.apply(a.chroma(), v)), works);
    }

    public String id() { return id; }

    boolean isRainbow() { return field == Appearance.Field.CHROMA; }

    public String text() { return "albedo.look." + id; }

    public T get(Appearance a) { return get.apply(a); }

    public Appearance with(Appearance a, T value) { return with.apply(a, value); }

    /** Whether the setting changes anything in this look. */
    public boolean works(Category c, Appearance a) { return works.test(c, a); }

    public boolean works(Category c, CategorySettings cs, Rule exception) { return works(c, cs.lookOf(exception)); }

    public T get(CategorySettings cs, Rule exception) { return get(cs.lookOf(exception)); }

    public Rule with(CategorySettings cs, Rule exception, T value) {
        return exception.withLook(with(cs.lookOf(exception), value), cs.appearance());
    }

    /** The value that {@link #reset} gives the exception: that of the base, or the one of its place now where the base takes that too. */
    public T base(CategorySettings cs, CategorySettings baseOfPlace, Rule base) {
        return get(base.ownFields().contains(field) ? baseOfPlace.lookOf(base) : cs.appearance());
    }

    public Rule reset(CategorySettings cs, Rule exception, CategorySettings baseOfPlace, Rule base) {
        Rule next = with(cs, exception, base(cs, baseOfPlace, base));
        boolean own = base.ownFields().contains(field) || cs.lookOf(next).differences(cs.appearance()).contains(field);
        return own ? next : next.withFieldOf(field, null);
    }

    Setting<T> in(Category c) {
        return new Setting<T>(Places.path(c), Places.id(c) + "." + id, c == Category.SKY && this == COLOR ? "albedo.sky.color" : text(),
                p -> get(p.get(c).appearance()),
                (p, v) -> p.with(c, p.get(c).withAppearance(with(p.get(c).appearance(), v))),
                p -> p.get(c).style() != Appearance.Mode.ORIGINAL && works(c, p.get(c).appearance()));
    }

    /** Those that can work in a category with some style. */
    static List<LookSetting<?>> of(Category c) {
        List<LookSetting<?>> out = new ArrayList<LookSetting<?>>();
        for (LookSetting<?> s : ALL) {
            for (Appearance.Mode m : c.supportedModes()) {
                Appearance on = Appearance.of(m).withEffects(0, 0, Chroma.of(1));
                if (!s.works(c, on)) continue;
                out.add(s);
                break;
            }
        }
        return out;
    }
}

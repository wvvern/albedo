package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** The open look: that of a place, or that of one of its exceptions. */
abstract class Look {
    final Session session;
    final Category category;

    private Look(Session session, Category category) {
        this.session = session;
        this.category = category;
    }

    /** The index of the exception, or -1. */
    abstract int exception();

    abstract Appearance now();

    abstract Value<Style> style();

    abstract List<Style> styles();

    abstract <T> Value<T> value(LookSetting<T> s);

    Text name(Style s) { return Text.of(s.text()); }

    /** The id of the row of a setting. */
    String id(String setting) { return Places.id(category) + "." + setting; }

    /** Whether the row of a setting has any use for these textures. */
    boolean offers(LookSetting<?> s) {
        if (!s.works(category, now())) return false;
        if (s == LookSetting.SEE_THROUGH) {
            return now().alpha() != Appearance.Alpha.KEEP || session.owners.seeThrough(session.now(), category, exception());
        }
        return !s.isRainbow() || session.mod.chromaCanMove(category);
    }

    /** Whether there is a rainbow that cannot move on this computer. */
    boolean stands() { return LookSetting.RAINBOW_SPEED.works(category, now()) && offers(LookSetting.RAINBOW) && !session.mod.chromaGpuRunning(); }

    static Look of(Session session, Category c) {
        return new Look(session, c) {
            @Override int exception() { return -1; }

            @Override
            Appearance now() {
                CategorySettings cs = session.now().get(c);
                return cs.appearance().withMode(cs.style());
            }

            @SuppressWarnings("unchecked")
            @Override Value<Style> style() { return session.value((Setting<Style>) ProfileSettings.byId(id("style"))); }

            @Override List<Style> styles() { return Style.of(c); }

            @SuppressWarnings("unchecked")
            @Override <T> Value<T> value(LookSetting<T> s) { return session.value((Setting<T>) ProfileSettings.byId(id(s.id()))); }
        };
    }

    static Look of(Session session, Category c, int index) {
        Profile base = session.base();
        Rule was = base == null ? null : Exceptions.base(new Exceptions.At(session.now(), c, index), base);
        return new Look(session, c) {
            @Override int exception() { return index; }

            private Rule rule(CategorySettings cs) { return cs.rules().get(index); }

            @Override
            Appearance now() {
                CategorySettings cs = session.now().get(c);
                return cs.lookOf(rule(cs));
            }

            @Override
            Value<Style> style() {
                return part(cs -> Style.of(cs, rule(cs)), (cs, s) -> s.in(cs, rule(cs)), was == null ? null : Style.of(base.get(c), was), null);
            }

            /** The style of its place comes last, for a texture that shall not have the look of an exception below. */
            @Override
            List<Style> styles() {
                List<Style> styles = new ArrayList<Style>(Style.of(c));
                styles.add(Style.AS_PLACE);
                return styles;
            }

            @Override Text name(Style s) { return s == Style.AS_PLACE ? Text.of(s.text(), Text.of(Places.text(c))) : super.name(s); }

            @Override
            <T> Value<T> value(LookSetting<T> s) {
                return part(cs -> s.get(cs, rule(cs)), (cs, v) -> s.with(cs, rule(cs), v),
                        was == null ? null : s.base(session.now().get(c), base.get(c), was), cs -> s.reset(cs, rule(cs), base.get(c), was));
            }

            /** @param reset brings the base back in another way than setting it, or null */
            private <T> Value<T> part(Function<CategorySettings, T> get, With<T> with, T before, Function<CategorySettings, Rule> reset) {
                return new Value<T>() {
                    private void change(Function<CategorySettings, Rule> change) {
                        session.edit(p -> p.with(c, p.get(c).withRule(index, change.apply(p.get(c)))));
                    }

                    @Override public T get() { return get.apply(session.now().get(c)); }

                    @Override public void set(T next) { change(cs -> with.with(cs, next)); }

                    @Override public void edit(UnaryOperator<T> change) { set(change.apply(get())); }

                    @Override public T base() { return before; }

                    @Override
                    public void reset() {
                        if (reset == null) set(before);
                        else change(reset);
                    }
                };
            }
        };
    }

    private interface With<T> {
        Rule with(CategorySettings place, T value);
    }
}

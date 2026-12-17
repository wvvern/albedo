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
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;

abstract class Look {
    final Session session;
    final Category category;

    private Look(Session session, Category category) {
        this.session = session;
        this.category = category;
    }

    abstract int exception();

    abstract Appearance now();

    abstract Value<Style> style();

    abstract List<Style> styles();

    abstract <T> Value<T> value(LookSetting<T> setting);

    Text name(Style style) { return Text.of(style.text()); }

    String id(String setting) { return Places.id(category) + "." + setting; }

    boolean offers(LookSetting<?> setting) {
        if (!setting.works(category, now())) return false;
        if (setting == LookSetting.SEE_THROUGH) {
            return now().alpha() != Appearance.Alpha.KEEP || session.owners.seeThrough(session.now(), category, exception());
        }
        return !setting.isRainbow() || session.mod.chromaCanMove(category);
    }

    boolean stands() { return LookSetting.RAINBOW_SPEED.works(category, now()) && offers(LookSetting.RAINBOW) && !session.mod.chromaGpuRunning(); }

    static Look of(Session session, Category category) {
        return new Look(session, category) {
            @Override int exception() { return -1; }

            @Override
            Appearance now() {
                CategorySettings cs = session.now().get(category);
                return cs.appearance().withMode(cs.style());
            }

            @SuppressWarnings("unchecked")
            @Override Value<Style> style() { return session.value((Setting<Style>) ProfileSettings.byId(id("style"))); }

            @Override List<Style> styles() { return Style.of(category); }

            @SuppressWarnings("unchecked")
            @Override <T> Value<T> value(LookSetting<T> setting) { return session.value((Setting<T>) ProfileSettings.byId(id(setting.id()))); }
        };
    }

    static Look of(Session session, Category category, int index) {
        Profile base = session.base();
        Rule was = base == null ? null : Exceptions.base(new Exceptions.At(session.now(), category, index), base);
        return new Look(session, category) {
            @Override int exception() { return index; }

            private Rule rule(CategorySettings cs) { return cs.rules().get(index); }

            @Override
            Appearance now() {
                CategorySettings cs = session.now().get(category);
                return cs.lookOf(rule(cs));
            }

            @Override
            Value<Style> style() {
                return part(cs -> Style.of(cs, rule(cs)), (cs, style) -> style.in(cs, rule(cs)),
                        was == null ? null : Style.of(base.get(category), was), null);
            }

            @Override
            List<Style> styles() {
                List<Style> styles = new ArrayList<Style>(Style.of(category));
                styles.add(Style.AS_PLACE);
                return styles;
            }

            @Override
            Text name(Style style) {
                return style == Style.AS_PLACE ? Text.of(style.text(), Text.of(Places.text(category))) : super.name(style);
            }

            @Override
            <T> Value<T> value(LookSetting<T> setting) {
                return part(cs -> setting.get(cs, rule(cs)), (cs, val) -> setting.with(cs, rule(cs), val),
                        was == null ? null : setting.base(session.now().get(category), base.get(category), was),
                        cs -> setting.reset(cs, rule(cs), base.get(category), was));
            }

            private <T> Value<T> part(Function<CategorySettings, T> get, BiFunction<CategorySettings, T, Rule> with, T before,
                    Function<CategorySettings, Rule> reset) {
                return new Value<T>() {
                    private void change(Function<CategorySettings, Rule> change) {
                        session.edit(profile -> profile.with(category, profile.get(category).withRule(index, change.apply(profile.get(category)))));
                    }

                    @Override public T get() { return get.apply(session.now().get(category)); }

                    @Override public void set(T next) { change(cs -> with.apply(cs, next)); }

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
}

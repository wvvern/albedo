package dev.albedo.core.menu;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** One row for each setting, which is the same on its page and on the page Changes. */
final class SettingRows {
    private static final int FULL = 100;

    private final Session session;

    SettingRows(Session session) {
        this.session = session;
    }

    Row row(String id) { return row(ProfileSettings.byId(id)); }

    @SuppressWarnings("unchecked")
    Row row(Setting<?> s) {
        Text name = Text.of(s.text());
        Object now = s.get(session.now());
        if (now instanceof Integer) return number(name, s.id(), (Setting<Integer>) s).id(s.id());
        Value<Boolean> toggle = toggle(s, now);
        return (toggle == null ? choice(name, s, now) : Row.toggle(name, toggle)).id(s.id());
    }

    /** Null for a setting that has names for its values. */
    @SuppressWarnings("unchecked")
    private Value<Boolean> toggle(Setting<?> s, Object now) {
        if (s.id().equals("clouds.style")) return either((Setting<Style>) s, Style.VANILLA, Style.HIDE);
        if (now instanceof SkyDesign.Light) return either((Setting<SkyDesign.Light>) s, SkyDesign.Light.DAY_NIGHT, SkyDesign.Light.FIXED);
        if (now instanceof SkyDesign.Celestial) {
            return either((Setting<SkyDesign.Celestial>) s, SkyDesign.Celestial.SHOW, SkyDesign.Celestial.HIDE);
        }
        return now instanceof Boolean && !s.id().endsWith("." + LookSetting.RAINBOW_ON.id()) ? session.value((Setting<Boolean>) s) : null;
    }

    private <T> Value<Boolean> either(Setting<T> s, T on, T off) {
        return session.value(s).part(now -> now == on, (now, yes) -> yes ? on : off);
    }

    @SuppressWarnings("unchecked")
    private <T> Row choice(Text name, Setting<?> setting, T now) {
        Setting<T> s = (Setting<T>) setting;
        return Row.choice(name, session.value(s), values(s.id(), now), value -> Text.of(Texts.value(value)));
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> values(String id, T now) {
        if (now instanceof Boolean) return (List<T>) Arrays.asList(false, true);
        if (id.equals("teams.style")) return (List<T>) Arrays.asList(Style.TINT, Style.FLAT);
        if (now instanceof Style) return (List<T>) Style.of(Places.byId(id.substring(0, id.indexOf('.'))));
        return Arrays.asList((T[]) now.getClass().getEnumConstants());
    }

    private Row number(Text name, String id, Setting<Integer> s) {
        Value<Integer> value = session.value(s);
        if (id.endsWith(".color")) {
            Row color = Row.color(name, value);
            return id.startsWith("teams.") || id.equals("sky.color") ? color : color.opacity();
        }
        switch (id) {
            case "sky.turning":
                return percent(name, value).shown(v -> v == 0 ? word("sky.still") : Text.percent(v));
            case "sky.speed": return Row.slider(name, value, 1, SkyTurning.MAX_SPEED).shown(v -> word("sky.times", (int) v));
            case "sky.trails": return Row.slider(name, value, 0, SkyTurning.MAX_TRAILS).shown(Text::degrees);
            case "sky.pole": return Row.slider(name, value, 0, SkyTurning.MAX_POLE).shown(Text::degrees);
            case "sky.pole_height": return Row.slider(name, value, 0, SkyTurning.MAX_POLE_HEIGHT).shown(Text::degrees);
            default: return percent(name, value);
        }
    }

    static Row percent(Text name, Value<Integer> value) { return Row.slider(name, value, 0, FULL).shown(Text::percent); }

    /** One setting of a look, for an exception. */
    @SuppressWarnings("unchecked")
    static <T> Row look(LookSetting<T> s, Value<T> value) {
        Text name = Text.of(s.text());
        if (s == LookSetting.COLOR) return Row.color(name, (Value<Integer>) value).opacity().id(s.text());
        if (s == LookSetting.SEE_THROUGH) {
            return Row.choice(name, (Value<Appearance.Alpha>) value, Arrays.asList(Appearance.Alpha.values()), v -> Text.of(Texts.value(v)));
        }
        if (s != LookSetting.RAINBOW_ON) return percent(name, (Value<Integer>) value);
        Function<Boolean, Text> names = outlines -> Text.of(Texts.rainbowOn(outlines));
        return Row.choice(name, (Value<Boolean>) value, Arrays.asList(false, true), names);
    }
}

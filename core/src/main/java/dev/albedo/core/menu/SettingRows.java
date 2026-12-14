package dev.albedo.core.menu;

import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The rows of the settings of a profile. */
final class SettingRows {
    static final int FULL = 100;
    /** The places of the slider for the speed of the sky: tenths up to one turn in a day in its left half, whole turns in its right half. */
    private static final int ONE_TURN = 10, MOST_TURNS = ONE_TURN + SkyTurning.MAX_SPEED - 1;

    private final Session session;
    /** The speed that the sky had before it was still. */
    private double turns = 1;

    SettingRows(Session session) {
        this.session = session;
    }

    Row row(String id) { return row(ProfileSettings.byId(id)); }

    Row row(Setting<?> s) { return Row.of(Text.of(s.text()), control(s)).id(s.id()); }

    /** One container with those of the settings that do something now. */
    Block card(String... ids) {
        List<Row> rows = new ArrayList<Row>();
        Profile p = session.now();
        for (String id : ids) if (ProfileSettings.byId(id).works(p)) rows.add(row(id));
        return Block.card(rows);
    }

    /** Leaves out a container without rows. */
    static void addCard(List<Block> blocks, List<Row> rows) { if (!rows.isEmpty()) blocks.add(Block.card(rows)); }

    Control control(String id) { return control(ProfileSettings.byId(id)); }

    @SuppressWarnings("unchecked")
    private Control control(Setting<?> s) {
        Object now = s.get(session.now());
        if (s.id().equals("sky.turning")) return turning((Setting<Boolean>) s);
        if (s.id().equals("sky.speed")) return speed(session.value((Setting<Double>) s));
        if (now instanceof Integer) return number(s.id(), session.value((Setting<Integer>) s));
        if (now instanceof Boolean) return Control.toggle(session.value((Setting<Boolean>) s));
        if (now instanceof SkyDesign.Light) return either((Setting<SkyDesign.Light>) s, SkyDesign.Light.DAY_NIGHT, SkyDesign.Light.FIXED);
        if (now instanceof SkyDesign.Celestial) {
            return either((Setting<SkyDesign.Celestial>) s, SkyDesign.Celestial.SHOW, SkyDesign.Celestial.HIDE);
        }
        return choice(s, now);
    }

    @SuppressWarnings("unchecked")
    private Control turning(Setting<Boolean> s) {
        Setting<Double> speed = (Setting<Double>) ProfileSettings.byId("sky.speed");
        if (s.get(session.now())) turns = speed.get(session.now());
        return Control.toggle(session.profile.part(s::get, (p, on) -> on ? speed.with(s.with(p, true), turns) : s.with(p, false))
                .withBase(() -> Base.of(s, session.now())));
    }

    private static Control speed(Value<Double> value) {
        return Control.slider(value.part(SettingRows::place, (now, place) -> turns(place)), 1, MOST_TURNS, 1, place -> word("sky.times",
                BigDecimal.valueOf(Math.round(turns(place) * FULL), 2).stripTrailingZeros().toPlainString()));
    }

    private static double place(double turns) { return turns < 1 ? turns * ONE_TURN : turns + ONE_TURN - 1; }

    private static double turns(double place) { return place < ONE_TURN ? place / ONE_TURN : place - ONE_TURN + 1; }

    private <T> Control either(Setting<T> s, T on, T off) {
        return Control.toggle(session.value(s).part(now -> now == on, (now, yes) -> yes ? on : off));
    }

    @SuppressWarnings("unchecked")
    private <T> Control choice(Setting<?> setting, T now) {
        Setting<T> s = (Setting<T>) setting;
        return Control.choice(session.value(s), values(s.id(), now), value -> Text.of(Texts.value(value)));
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> values(String id, T now) {
        if (id.equals("teams.style")) return (List<T>) Arrays.asList(Style.FLAT, Style.TINT);
        if (now instanceof Style) return (List<T>) Style.of(Places.byId(id.substring(0, id.indexOf('.'))));
        return Arrays.asList((T[]) now.getClass().getEnumConstants());
    }

    private static Control number(String id, Value<Integer> value) {
        if (id.endsWith(".color")) return Control.color(value);
        switch (id) {
            case "sky.trails": return Control.slider(value, 0, SkyTurning.MAX_TRAILS, Text::degrees);
            case "sky.pole": return Control.slider(value, 0, SkyTurning.MAX_POLE, Text::degrees);
            case "sky.pole_height": return Control.slider(value, 0, SkyTurning.MAX_POLE_HEIGHT, Text::degrees);
            default: return percent(value);
        }
    }

    static Control percent(Value<Integer> value) { return Control.slider(value, 0, FULL, Text::percent); }
}

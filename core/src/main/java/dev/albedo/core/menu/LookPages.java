package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.TeamColor;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The look of the textures of a place, and the colors of the teams. */
final class LookPages {
    /** The strength that the switch of the rainbow gives it, until the player set another one. */
    private static final int RAINBOW = 60;

    private final Session session;
    private final SettingRows rows;
    private int strength = RAINBOW;

    LookPages(Session session) {
        this.session = session;
        this.rows = new SettingRows(session);
    }

    Page page(Category c) {
        Look look = Look.of(session, c);
        return Page.of(cards(look)).top(style(look), session.previews.place(c));
    }

    static Block style(Look look) {
        return Block.card(Row.of(word("look.style"), Control.choice(look.style(), look.styles(), look::name)).id(look.id("style")));
    }

    /** What can be set in the style of the look. */
    List<Block> cards(Look look) {
        List<Block> cards = new ArrayList<Block>();
        add(cards, look, LookSetting.COLOR, LookSetting.OPACITY, LookSetting.DETAIL, LookSetting.ORIGINAL_COLORS, LookSetting.ORIGINAL_SHADING);
        List<Row> shape = rows(look, LookSetting.OUTLINE, LookSetting.RAISED_EDGE);
        if (look.exception() < 0 && hasBiomeColors(look, Places.id(look.category) + ".biome_colors")) {
            shape.add(rows.row(Places.id(look.category) + ".biome_colors"));
        }
        shape.addAll(rows(look, LookSetting.SEE_THROUGH));
        if (look.exception() < 0 && look.category == Category.PARTICLES && look.now().mode() != Appearance.Mode.ORIGINAL) {
            shape.add(rows.row("particles.bits"));
        }
        SettingRows.addCard(cards, shape);
        if (!look.offers(LookSetting.RAINBOW)) return cards;
        List<Row> rainbow = new ArrayList<Row>();
        rainbow.add(Row.of(word("look.rainbow"), Control.toggle(rainbow(look.value(LookSetting.RAINBOW)))).id(look.id("rainbow_switch")));
        rainbow.addAll(rows(look, LookSetting.RAINBOW_ON));
        if (look.now().chroma().isOn()) {
            rainbow.add(Row.of(word("look.rainbow_strength"), Control.slider(look.value(LookSetting.RAINBOW), 1, SettingRows.FULL, Text::percent))
                    .id(look.id("rainbow")));
        }
        rainbow.addAll(rows(look, LookSetting.RAINBOW_SPEED, LookSetting.RAINBOW_LIGHT, LookSetting.RAINBOW_COLOR));
        if (look.stands()) rainbow.add(Row.of(word("look.rainbow_stands")).quiet());
        cards.add(Block.card(rainbow));
        return cards;
    }

    /** Whether the colors of the biomes can be turned off, or are off while the game draws its own textures. */
    private boolean hasBiomeColors(Look look, String id) {
        Setting<?> biome = ProfileSettings.byId(id);
        if (biome == null || look.now().mode() == Appearance.Mode.HIDDEN) return false;
        return look.now().mode() != Appearance.Mode.ORIGINAL || Boolean.FALSE.equals(biome.get(session.now()));
    }

    private Value<Boolean> rainbow(Value<Integer> value) {
        return value.part(now -> now > 0, (now, on) -> {
            if (now > 0) strength = now;
            return on ? strength : 0;
        });
    }

    private static void add(List<Block> cards, Look look, LookSetting<?>... settings) { SettingRows.addCard(cards, rows(look, settings)); }

    private static List<Row> rows(Look look, LookSetting<?>... settings) {
        List<Row> rows = new ArrayList<Row>();
        for (LookSetting<?> s : settings) if (look.offers(s)) rows.add(Row.of(Text.of(s.text()), control(look, s)).id(look.id(s.id())));
        return rows;
    }

    @SuppressWarnings("unchecked")
    private static Control control(Look look, LookSetting<?> s) {
        if (s == LookSetting.COLOR) return Control.color(look.value(LookSetting.COLOR));
        if (s == LookSetting.SEE_THROUGH || s == LookSetting.RAINBOW_ON) return choice(look.value(s));
        return SettingRows.percent(look.value((LookSetting<Integer>) s));
    }

    @SuppressWarnings("unchecked")
    private static <T> Control choice(Value<T> value) {
        List<T> all = value.get() instanceof Boolean ? (List<T>) Arrays.asList(false, true) : (List<T>) Arrays.asList(Appearance.Alpha.values());
        return Control.choice(value, all, v -> Text.of(Texts.value(v)));
    }

    // ---- teams

    Page teams() {
        Profile p = session.now();
        Block on = rows.card("teams.on");
        if (!p.get(Category.PLAYERS).teams().isOn()) return Page.of().top(on, session.previews.place(Category.PLAYERS));
        List<Row> teams = new ArrayList<Row>();
        for (TeamColor c : TeamColor.values()) teams.add(team(p, c));
        return Page.of(rows.card("teams.who", "teams.style", "teams.detail", "teams.original_colors", "teams.original_shading"),
                Block.grid(teams), rows.card("teams.skin", "teams.armor", "teams.cape")).top(on, session.previews.teams());
    }

    @SuppressWarnings("unchecked")
    private Row team(Profile p, TeamColor c) {
        Text name = Text.of(Texts.team(c));
        Setting<Boolean> on = (Setting<Boolean>) ProfileSettings.byId("teams." + c.key() + ".on");
        Setting<Integer> color = (Setting<Integer>) ProfileSettings.byId("teams." + c.key() + ".color");
        Row row = Row.of(name, Control.chip(name, session.value(color)), Control.toggle(session.value(on))).id("teams." + c.key());
        return on.get(p) ? row : row.quiet();
    }
}

package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.profile;
import static dev.albedo.core.menu.AlbedoMenu.word;

/** The sky: which one, its lights, how it turns, and the weather. */
final class SkyPages {
    static final String SKY = "sky", LIGHTS = "lights", TURNING = "turning", WEATHER = "weather";
    private static final String COLOR = "sky.color", BELOW = "sky.below";

    private final Session session;
    private final SettingRows rows;
    private final LayerBlocks layers;

    SkyPages(Session session) {
        this.session = session;
        this.rows = new SettingRows(session);
        this.layers = new LayerBlocks(session);
    }

    private CategorySettings sky() { return session.now().get(Category.SKY); }

    /** Null for a tab that this sky does not have. */
    Page page(List<String> path) {
        boolean custom = sky().style() == Appearance.Mode.LAYERS;
        Page page = blocks(path.size() > 1 ? path.get(1) : "", custom);
        if (page == null) return null;
        page.top(session.previews.sky()).tab(word("place.sky"), SKY);
        if (custom) page.tab(word("sky.lights"), SKY, LIGHTS).tab(word("sky.turning_tab"), SKY, TURNING);
        return page.tab(word("sky.weather"), SKY, WEATHER);
    }

    private Page blocks(String tab, boolean custom) {
        switch (tab) {
            case "":
                List<Block> blocks = new ArrayList<Block>(Arrays.asList(kinds(custom)));
                if (custom) blocks.add(layers.block());
                return Page.of(blocks);
            case LIGHTS: return custom ? lights() : null;
            case TURNING:
                return !custom ? null : Page.of(rows.card("sky.turning", "sky.speed", "sky.direction", "sky.clock", "sky.trails", "sky.trail_light",
                        "sky.pole", "sky.pole_height"));
            case WEATHER: return Page.of(weather(Category.CLOUDS), weather(Category.WEATHER));
            default: return null;
        }
    }

    private Page lights() {
        List<Block> cards = new ArrayList<Block>();
        cards.add(rows.card("sky.celestial", "sky.light"));
        if (ProfileSettings.byId(BELOW).works(session.now())) cards.add(rows.card(BELOW));
        cards.add(rows.card("sky.quality", "sky.rays"));
        return Page.of(cards);
    }

    private Block weather(Category c) {
        String id = Places.id(c) + ".";
        Control style = rows.control(id + "style");
        Look look = Look.of(session, c);
        Text name = Text.of(Places.text(c));
        Row row = look.offers(LookSetting.COLOR) ? Row.of(name, rows.control(id + "color"), style) : Row.of(name, style);
        List<Row> all = new ArrayList<Row>();
        all.add(row.id(id + "style"));
        for (LookSetting<?> s : Arrays.asList(LookSetting.OPACITY, LookSetting.SEE_THROUGH)) if (look.offers(s)) all.add(rows.row(id + s.id()));
        return Block.card(all);
    }

    // ---- which sky

    private Block kinds(boolean custom) {
        Control kind = Control.choice(kind(), Arrays.asList(Style.VANILLA, Style.FLAT, Style.LAYERS), SkyPages::name);
        Text name = word("place.sky");
        Row row;
        if (custom) row = Row.of(name, kind, Button.opens(word("sky.ready"), this::skies));
        else if (sky().style() == Appearance.Mode.SOLID) row = Row.of(name, rows.control(COLOR), kind);
        else row = Row.of(name, kind);
        return Block.card(row.id("sky.style"));
    }

    private static Text name(Style s) {
        return word(s == Style.VANILLA ? "sky.vanilla" : s == Style.FLAT ? "sky.one_color" : "sky.custom");
    }

    private Value<Style> kind() {
        return new Value<Style>() {
            @Override public Style get() { return Style.of(sky()); }

            @Override
            public void set(Style next) {
                session.edit(p -> {
                    if (next == Style.LAYERS) return Skies.withLayers(p);
                    for (Skies.Choice c : Skies.of(p)) {
                        if (c.kind() == (next == Style.VANILLA ? Skies.Kind.VANILLA : Skies.Kind.ONE_COLOR)) return Skies.choose(p, c);
                    }
                    return p;
                });
            }

            @Override
            public Style base() {
                Profile base = session.base();
                return base == null ? null : Style.of(base.get(Category.SKY));
            }

            @Override
            public boolean isChanged() {
                Profile base = session.base();
                return base != null && Skies.changed(session.now(), base);
            }

            @Override
            public void reset() {
                Profile base = session.base();
                session.edit(p -> Skies.reset(p, base));
            }
        };
    }

    /** The ready-made skies, then that of the built-in profile and those of the player, which never get lost. */
    private Popup skies() {
        List<Button> entries = new ArrayList<Button>();
        Skies.Kind before = Skies.Kind.READY;
        for (Skies.Choice sky : Skies.of(session.now())) {
            if (sky.design() == null) continue;
            Button entry = Button.of(name(sky), () -> session.edit(now -> Skies.choose(now, sky))).chosen(sky.chosen());
            entries.add(before == Skies.Kind.READY && sky.kind() != before ? entry.gap() : entry);
            before = sky.kind();
        }
        if (Skies.isOwn(session.now())) {
            entries.add(Button.of(word("sky.delete"), () -> {
                session.edit(Skies::removed);
                session.menu.sayWithUndo(word("sky.deleted"));
            }).red().gap());
        }
        return Popup.menu(entries);
    }

    private static Text name(Skies.Choice sky) {
        switch (sky.kind()) {
            case READY: return Text.of(Texts.readySky(sky.name()));
            case BASE: return profile(sky.name());
            default: return sky.own() == 0 ? word("sky.custom") : word("sky.custom_more", sky.own() + 1);
        }
    }
}

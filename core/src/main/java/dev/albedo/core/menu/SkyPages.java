package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyRender;
import dev.albedo.core.sky.SkyScale;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;

import static dev.albedo.core.menu.AlbedoMenu.word;

final class SkyPages {
    static final String SKY = "sky", LIGHTS = "lights", TURNING = "turning", WEATHER = "weather";
    private static final String COLOR = "sky.color";
    private static final int MOST_NAME = 32;

    private final Session session;
    private final SettingRows rows;
    private final LayerBlocks layers;

    SkyPages(Session session) {
        this.session = session;
        this.rows = new SettingRows(session);
        this.layers = new LayerBlocks(session);
    }

    private CategorySettings sky() { return session.now().get(Category.SKY); }

    Page page(List<String> path) {
        boolean custom = sky().style() == Appearance.Mode.LAYERS;
        Page page = blocks(path.size() > 1 ? path.get(1) : "", custom);
        if (page == null) return null;
        page.top(session.previews.sky()).tab(word("place.sky"), SKY);
        if (custom) page.tab(word("sky.lights"), SKY, LIGHTS).tab(word("sky.turning_tab"), SKY, TURNING);
        return page.sideTab(word("sky.weather"), SKY, WEATHER);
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
        rows.addCard(cards, "sky.celestial", "sky.light");
        rows.addCard(cards, "sky.below");
        if (session.store.get().skyRender() == SkyRender.SHARP) rows.addCard(cards, "sky.rays");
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
        if (!custom) {
            Row row = sky().style() == Appearance.Mode.SOLID ? Row.of(name, rows.control(COLOR), kind) : Row.of(name, kind);
            return Block.card(row.id("sky.style"));
        }
        Profile now = session.now();
        Skies.Choice active = Skies.chosen(now);
        Text shown = active == null ? word("sky.ready") : Skies.label(active);
        boolean own = active != null && active.kind() == Skies.Kind.OWN;
        Button pick = Button.opens(shown, this::skies);
        Button saveAs = now.get(Category.SKY).sky().isEmpty() ? Button.of(word("sky.save_as"), null)
                : Button.opens(word("sky.save_as"), () -> Popup.askChecked(word("sky.save_as"), word("name_hint"),
                        Skies.copyLabel(session.now()), raw -> editName(raw, Skies::copied)));
        Row styleRow = Row.of(name, kind).id("sky.style");
        Row designRow;
        if (own) {
            Button rename = Button.opens(word("rename"),
                    () -> Popup.askChecked(word("rename"), word("name_hint"), shown.get(), raw -> editName(raw, Skies::renamed)))
                    .small(Icon.PENCIL);
            Button delete = Button.of(word("sky.delete"), () -> {
                session.edit(Skies::removed);
                session.menu.sayWithUndo(word("sky.deleted"));
            }).icon(Icon.TRASH).red().gap();
            designRow = Row.of(word("sky.design"), pick, rename, Button.more(saveAs.icon(Icon.COPY), delete));
        } else {
            designRow = Row.of(word("sky.design"), pick, saveAs.small(Icon.COPY));
        }
        Value<SkyRender> quality = session.store.part(Config::skyRender, Config::withSkyRender).withBase(() -> SkyRender.DEFAULT);
        Row qualityRow = Row.of(word("sky.quality"),
                Control.choice(quality, Arrays.asList(SkyRender.values()), v -> Text.of(Texts.value(v)))).id("sky.quality");
        if (quality.get() != SkyRender.SHARP) return Block.card(styleRow, designRow.id("sky.design"), qualityRow);
        Value<Double> resolution = session.store.part(c -> (double) c.skyScale(), (c, percent) -> c.withSkyScale((int) Math.round(percent)))
                .withBase(() -> (double) SkyScale.FULL);
        Row resolutionRow = Row.of(word("sky.resolution"),
                Control.slider(resolution, SkyScale.MIN, SkyScale.FULL, SkyScale.STEP, Text::percent)).id("sky.resolution");
        return Block.card(styleRow, designRow.id("sky.design"), qualityRow, resolutionRow);
    }

    private Text editName(String raw, BiFunction<Profile, String, Profile> change) {
        String clean = raw == null ? "" : raw.trim();
        if (clean.isEmpty()) return word("name_empty");
        if (clean.length() > MOST_NAME) return word("name_long", MOST_NAME);
        session.edit(p -> change.apply(p, clean));
        return null;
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

    private Popup skies() {
        List<Button> entries = new ArrayList<Button>();
        Skies.Kind before = Skies.Kind.READY;
        for (Skies.Choice sky : Skies.of(session.now())) {
            if (sky.design() == null) continue;
            Button entry = Button.of(Skies.label(sky), () -> session.edit(now -> Skies.choose(now, sky))).chosen(sky.chosen());
            entries.add(before == Skies.Kind.READY && sky.kind() != before ? entry.gap() : entry);
            before = sky.kind();
        }
        return Popup.menu(entries);
    }
}

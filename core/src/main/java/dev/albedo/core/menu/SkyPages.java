package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyMask;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.config.Transform;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Cell;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Swatch;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The sky: which one, its layers, how it turns, and the weather. */
final class SkyPages {
    static final String SKY = "sky", LAYERS = "layers", MOTION = "motion", WEATHER = "weather", ADD = "add";
    private static final int SKY_COLUMNS = 5, SKY_WIDTH = 97, KIND_COLUMNS = 4, KIND_WIDTH = 100, FIRST = 4, SEEDS = 100_000;
    private static final int FULL_TURN = 360;
    /** The settings of Motion under the word More. */
    private static final List<String> RARE = Arrays.asList("sky.speed", "sky.clock", "sky.direction");
    /** Lights on the sky, which a new layer adds to what is below it. */
    private static final Set<SkyLayer.Kind> LIGHTS = Collections.unmodifiableSet(EnumSet.of(SkyLayer.Kind.STARS, SkyLayer.Kind.GALAXY,
            SkyLayer.Kind.METEORS, SkyLayer.Kind.AURORA, SkyLayer.Kind.GLOW, SkyLayer.Kind.DEEP_FIELD, SkyLayer.Kind.FRACTAL));

    private final Session session;
    private final SettingRows rows;
    private boolean alone;
    private SkyDesign averageOf;
    private Swatch average = Swatch.EMPTY;

    SkyPages(Session session) {
        this.session = session;
        this.rows = new SettingRows(session);
    }

    private CategorySettings sky() { return session.now().get(Category.SKY); }

    private boolean hasLayers() { return sky().style() == Appearance.Mode.LAYERS; }

    private void edit(UnaryOperator<SkyDesign> change) {
        session.edit(p -> ProfileSettings.withSky(p, change.apply(p.get(Category.SKY).sky())));
    }

    private Page tabs() {
        Page page = Page.of().tab(word("place.sky"), SKY);
        if (hasLayers()) page.tab(word("layers"), SKY, LAYERS).tab(word("motion"), SKY, MOTION);
        return page.tab(word("weather_tab"), SKY, WEATHER);
    }

    Page page(List<String> path) {
        String tab = path.size() > 1 ? path.get(1) : "";
        switch (tab) {
            case "": return skies();
            case WEATHER:
                Page page = tabs();
                for (Setting<?> s : ProfileSettings.on(path)) if (s.works(session.now())) page.add(rows.row(s));
                return page;
            case MOTION: return hasLayers() ? motion() : null;
            case LAYERS:
                if (!hasLayers()) return null;
                if (path.size() == 2) return layers();
                return path.get(2).equals(ADD) ? add() : layer(path.get(2));
            default: return null;
        }
    }

    // ---- which sky

    private Page skies() {
        Profile p = session.now();
        Page page = tabs().picture(session.drawings.sky(session::now, null));
        List<Skies.Choice> skies = Skies.of(p);
        Profile base = session.base();
        page.add(Row.cells(word("sky.skies"), skies.size(), i -> Cell.of(name(skies.get(i)),
                () -> session.edit(now -> Skies.choose(now, skies.get(i)))).chosen(skies.get(i).chosen())).columns(SKY_COLUMNS, SKY_WIDTH)
                .changed(base != null && Skies.changed(p, base), () -> session.reset("sky")));
        List<Row> more = new ArrayList<Row>();
        for (Setting<?> s : ProfileSettings.on(Collections.singletonList(SKY))) {
            if (!s.works(p)) continue;
            Row row = rows.row(s);
            if (s.id().equals("sky.color")) page.add(row);
            else if (s.id().equals("sky.celestial")) page.add(row.half().section());
            else if (s.id().equals("sky.light")) page.add(row.half());
            else more.add(row);
        }
        if (!more.isEmpty()) page.add(Row.more(more.toArray(new Row[0])).open());
        return Skies.isOwn(p) ? page.remove(() -> session.edit(Skies::removed)) : page;
    }

    private static Text name(Skies.Choice sky) {
        switch (sky.kind()) {
            case VANILLA: return word("sky.vanilla");
            case ONE_COLOR: return word("sky.one_color");
            case READY: return Text.of(Texts.readySky(sky.name()));
            case BASE: return Text.data(sky.name());
            default: return sky.own() == 0 ? word("sky.custom") : word("sky.custom_more", sky.own() + 1);
        }
    }

    /** The name of the sky that shows. */
    Text name() {
        for (Skies.Choice sky : Skies.of(session.now())) if (sky.chosen()) return name(sky);
        return word("layers");
    }

    Swatch swatch() {
        if (sky().style() == Appearance.Mode.ORIGINAL) return Swatch.EMPTY;
        if (!hasLayers()) return Swatch.of(sky().appearance().color());
        PixelBuffer.Heap card = sky().sky().equals(averageOf) ? null : session.pictures.card(sky().sky());
        if (card == null) return average;
        long red = 0, green = 0, blue = 0;
        for (int argb : card.argb()) {
            red += argb >> 16 & 0xFF;
            green += argb >> 8 & 0xFF;
            blue += argb & 0xFF;
        }
        int n = Math.max(1, card.argb().length);
        averageOf = sky().sky();
        return average = Swatch.of((int) (red / n) << 16 | (int) (green / n) << 8 | (int) (blue / n));
    }

    // ---- motion

    private Page motion() {
        SkyTurning turning = sky().sky().turning();
        Page page = tabs();
        if (turning.turns()) {
            page.picture(session.drawings.sky(session::now, new Drawings.Mark(turning.pole(), turning.poleHeight())), (x, y) -> edit(sky -> {
                int up = (int) Math.round(Drawings.pitch(sky(), y));
                SkyTurning now = sky.turning();
                return sky.withTurning(now.withPole(yaw(x)).withPoleHeight(Math.max(0, Math.min(SkyTurning.MAX_POLE_HEIGHT, up))));
            }));
        } else {
            page.picture(session.drawings.sky(session::now, null));
        }
        List<Row> more = new ArrayList<Row>();
        for (Setting<?> s : ProfileSettings.on(Arrays.asList(SKY, MOTION))) {
            if (!s.works(session.now())) continue;
            Row row = rows.row(s);
            if (RARE.contains(s.id())) more.add(row);
            else page.add(s.id().equals("sky.trails") || s.id().equals("sky.pole") ? row.section() : row);
        }
        return more.isEmpty() ? page : page.add(Row.more(more.toArray(new Row[0])).open());
    }

    private static int yaw(float x) { return Math.min(FULL_TURN - 1, Math.round(x * FULL_TURN)); }

    // ---- layers

    private Page layers() {
        SkyDesign sky = sky().sky();
        Page page = tabs().picture(session.drawings.sky(session::now, null));
        page.add(Row.buttons(Button.of(word("layer.add"), sky.isFull() ? null : () -> session.menu.go(SKY, LAYERS, ADD))));
        for (int i = sky.layers().size() - 1; i >= 0; i--) {
            SkyLayer layer = sky.layers().get(i), was = was(layer);
            boolean hidden = layer.output() == SkyLayer.Output.MASK_ONLY;
            Row row = Row.link(name(sky, layer), () -> session.menu.go(SKY, LAYERS, String.valueOf(layer.id()))).id(LAYERS + "/" + layer.id())
                    .value(hidden ? word("word.hidden") : Text.percent(layer.opacity()));
            if (hidden) row.swatch(Swatch.HIDDEN);
            else if (layer.kind().uses(SkyLayer.Param.COLOR_1)) row.swatch(Swatch.of(layer.param(SkyLayer.Param.COLOR_1)));
            if (was != null) row.changed(!layer.equals(was), () -> layer(layer.id(), now -> was));
            page.add(row);
        }
        return page;
    }

    private static Text name(SkyDesign sky, SkyLayer layer) {
        int twins = 0, number = 0;
        for (SkyLayer each : sky.layers()) {
            if (each.kind() != layer.kind()) continue;
            twins++;
            if (each.id() == layer.id()) number = twins;
        }
        Text kind = Text.of(Texts.kind(layer.kind()));
        return twins == 1 ? kind : word("layer.numbered", kind, number);
    }

    /** The layer that this one was in the built-in profile or the ready-made sky, or null. */
    private SkyLayer was(SkyLayer layer) {
        Profile base = session.base(), from = base == null ? null : Changes.skyBase(session.now(), base);
        SkyDesign sky = from == null ? SkyDesign.NONE : from.get(Category.SKY).sky();
        int i = sky.indexOf(layer.id());
        return i < 0 || sky.layers().get(i).kind() != layer.kind() ? null : sky.layers().get(i);
    }

    private void layer(int id, UnaryOperator<SkyLayer> change) {
        edit(sky -> sky.indexOf(id) < 0 ? sky : sky.withLayer(sky.indexOf(id), change.apply(sky.layers().get(sky.indexOf(id)))));
    }

    private Page add() {
        if (sky().sky().isFull()) return null;
        List<Cell> kinds = new ArrayList<Cell>();
        for (SkyLayer.Kind kind : SkyLayer.Kind.values()) kinds.add(Cell.of(Text.of(Texts.kind(kind)), () -> add(kind)));
        return Page.of(Row.cells(word("layer.add"), kinds).columns(KIND_COLUMNS, KIND_WIDTH)).back(SKY, LAYERS).title(word("layer.add"))
                .picture(session.drawings.sky(session::now, null));
    }

    private void add(SkyLayer.Kind kind) {
        int id = sky().sky().nextId();
        edit(sky -> {
            SkyDesign next = sky.withAdded(kind);
            int last = next.layers().size() - 1;
            return LIGHTS.contains(kind) ? next.withLayer(last, next.layers().get(last).withBlend(SkyLayer.Blend.ADD)) : next;
        });
        session.menu.go(SKY, LAYERS, String.valueOf(id));
    }

    private void move(int id, int by) {
        edit(sky -> {
            int i = sky.indexOf(id);
            SkyLayer blocked = sky.moveBlocker(i, by);
            SkyDesign free = blocked == null ? sky : sky.withLayer(sky.indexOf(blocked.id()), blocked.withMask(SkyMask.NONE));
            return free.withMoved(i, by);
        });
    }

    /** Null for a layer that is gone. */
    private Page layer(String id) {
        SkyDesign sky = sky().sky();
        int at = -1;
        for (int i = 0; i < sky.layers().size(); i++) if (String.valueOf(sky.layers().get(i).id()).equals(id)) at = i;
        if (at < 0) return null;
        int index = at;
        SkyLayer layer = sky.layers().get(index);
        Page page = Page.of().back(SKY, LAYERS).title(name(sky, layer))
                .order(index == sky.layers().size() - 1 ? null : () -> move(layer.id(), 1), index == 0 ? null : () -> move(layer.id(), -1))
                .remove(() -> {
                    edit(now -> now.withoutLayer(now.indexOf(layer.id())));
                    session.menu.go(SKY, LAYERS);
                });
        Transform place = layer.transform();
        boolean moves = layer.kind().axes().contains(Transform.Axis.YAW);
        Drawings.Mark mark = moves ? new Drawings.Mark(place.get(Transform.Axis.YAW), place.get(Transform.Axis.PITCH)) : null;
        Drawing picture = session.drawings.sky(() -> shown(layer.id()), mark);
        if (!moves) page.picture(picture);
        else page.picture(picture, (x, y) -> layer(layer.id(), now -> now.withTransform(now.transform().with(Transform.Axis.YAW, yaw(x))
                .with(Transform.Axis.PITCH, (int) Math.round(Drawings.pitch(sky(), y))))));
        return rows(page, sky, index, layer);
    }

    private Page rows(Page page, SkyDesign sky, int index, SkyLayer layer) {
        Value<SkyLayer> value = value(layer);
        List<Row> more = new ArrayList<Row>();
        int first = 0;
        for (SkyLayer.Param p : layer.kind().params()) {
            if (p == SkyLayer.Param.SEED) continue;
            Text name = Text.of(Texts.param(layer.kind(), p));
            Value<Integer> number = value.part(l -> l.param(p), (l, v) -> l.withParam(p, v));
            Row row = !p.isColor() ? Row.slider(name, number, p.min(), p.max()).shown(p == SkyLayer.Param.TILT ? Text::degrees : Text::percent)
                    : p == SkyLayer.Param.COLOR_3 ? Row.color(name, number).plain() : Row.color(name, number).plain().opacity();
            if (first++ < FIRST) page.add(row);
            else more.add(row);
        }
        if (layer.kind().axes().contains(Transform.Axis.SCALE)) page.add(axis(value, layer.kind(), Transform.Axis.SCALE));
        page.add(part(value, "layer.strength", SkyLayer::opacity, SkyLayer::withOpacity));
        Button only = Button.of(word(alone ? "layer.all" : "layer.only"), () -> alone = !alone);
        Button shuffle = Button.of(word("layer.shuffle"), () -> layer(layer.id(),
                now -> now.withParam(SkyLayer.Param.SEED, (int) ((now.param(SkyLayer.Param.SEED) * 7919L + 17) % SEEDS))));
        page.add(layer.kind().uses(SkyLayer.Param.SEED) ? Row.buttons(shuffle, only) : Row.buttons(only));
        more.add(Row.choice(word("layer.mix"), value.part(SkyLayer::blend, SkyLayer::withBlend), Arrays.asList(SkyLayer.Blend.values()),
                mix -> Text.of(Texts.value(mix))));
        more.add(Row.toggle(word("layer.shown"), value.part(l -> l.output() == SkyLayer.Output.SHOW,
                (l, on) -> l.withOutput(on ? SkyLayer.Output.SHOW : SkyLayer.Output.MASK_ONLY))));
        if (index > 0) more.add(where(sky, index, layer, value));
        for (Transform.Axis a : Transform.Axis.values()) {
            if (a == Transform.Axis.SCALE || !layer.kind().axes().contains(a)) continue;
            Row row = axis(value, layer.kind(), a);
            more.add(a == Transform.Axis.YAW ? row.section() : row);
        }
        return page.add(Row.more(more.toArray(new Row[0])).open());
    }

    private Value<SkyLayer> value(SkyLayer open) {
        return new Value<SkyLayer>() {
            @Override
            public SkyLayer get() {
                int i = sky().sky().indexOf(open.id());
                return i < 0 ? open : sky().sky().layers().get(i);
            }

            @Override public void set(SkyLayer next) { layer(open.id(), now -> next); }

            @Override public void edit(UnaryOperator<SkyLayer> change) { layer(open.id(), change); }

            @Override public SkyLayer base() { return was(open); }
        };
    }

    private static Row part(Value<SkyLayer> layer, String name, Function<SkyLayer, Integer> get, BiFunction<SkyLayer, Integer, SkyLayer> with) {
        return SettingRows.percent(word(name), layer.part(get, with));
    }

    private static Row axis(Value<SkyLayer> layer, SkyLayer.Kind kind, Transform.Axis a) {
        // A layer of the player has no other one to compare with, but every kind has a place where it starts.
        Value<Integer> place = layer.part(l -> l.transform().get(a), (l, v) -> l.withTransform(l.transform().with(a, v)));
        Integer was = place.base();
        Row row = Row.slider(Text.of(Texts.axis(a)), place.withBase(() -> was == null ? Integer.valueOf(kind.defaultTransform().get(a)) : was),
                Transform.min(a), Transform.max(a));
        return row.shown(a == Transform.Axis.SCALE ? Text::percent : Text::degrees).id(a == Transform.Axis.SCALE ? "size" : Texts.axis(a));
    }

    private static Row where(SkyDesign sky, int index, SkyLayer layer, Value<SkyLayer> value) {
        Value<SkyMask> mask = value.part(SkyLayer::mask, SkyLayer::withMask);
        List<Cell> cells = new ArrayList<Cell>();
        cells.add(Cell.of(word("layer.everywhere"), () -> mask.set(SkyMask.NONE)).chosen(layer.mask().isNone()));
        for (SkyLayer below : sky.below(index)) {
            for (SkyMask.Mode mode : SkyMask.Mode.values()) {
                SkyMask next = SkyMask.of(below.id(), mode);
                cells.add(Cell.of(Text.of(Texts.where(mode), name(sky, below)), () -> mask.set(next)).chosen(next.equals(layer.mask())));
            }
        }
        return Row.cells(word("layer.where"), cells).changed(mask.isChanged(), mask::reset);
    }

    /** The profile with the whole sky, or with only one layer of it. */
    private Profile shown(int id) {
        SkyDesign sky = sky().sky();
        int index = sky.indexOf(id);
        if (!alone || index < 0) return session.now();
        SkyLayer layer = sky.layers().get(index);
        List<SkyLayer> layers = new ArrayList<SkyLayer>();
        // A filter needs something to change.
        for (SkyLayer below : layer.kind().role() == SkyLayer.Role.FILTER ? sky.below(index) : Collections.<SkyLayer>emptyList()) {
            if (below.output() == SkyLayer.Output.SHOW) layers.add(below);
        }
        layers.add(layer.withOutput(SkyLayer.Output.SHOW).withMask(SkyMask.NONE).withOpacity(SkyLayer.FULL_OPACITY)
                .withBlend(SkyLayer.Blend.NORMAL));
        return ProfileSettings.withSky(session.now(), sky.withLayers(layers).withCelestial(SkyDesign.Celestial.HIDE));
    }
}

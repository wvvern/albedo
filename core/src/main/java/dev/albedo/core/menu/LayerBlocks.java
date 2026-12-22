package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyMask;
import dev.albedo.core.config.Transform;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

import static dev.albedo.core.menu.AlbedoMenu.word;

final class LayerBlocks {
    private static final int SEEDS = 100_000;
    private static final Set<SkyLayer.Kind> LIGHTS = Collections.unmodifiableSet(EnumSet.of(SkyLayer.Kind.STARS, SkyLayer.Kind.GALAXY,
            SkyLayer.Kind.METEORS, SkyLayer.Kind.AURORA, SkyLayer.Kind.GLOW, SkyLayer.Kind.DEEP_FIELD, SkyLayer.Kind.FRACTAL));

    private final Session session;
    private int chosen;
    private boolean moons;

    LayerBlocks(Session session) {
        this.session = session;
    }

    private SkyDesign sky() { return session.now().get(Category.SKY).sky(); }

    private void edit(UnaryOperator<SkyDesign> change) {
        session.edit(p -> Skies.edited(p, change));
    }

    private void edit(int id, UnaryOperator<SkyLayer> change) {
        edit(sky -> sky.indexOf(id) < 0 ? sky : sky.withLayer(sky.indexOf(id), change.apply(sky.layers().get(sky.indexOf(id)))));
    }

    Block block() {
        SkyDesign sky = sky();
        List<SkyLayer> layers = sky.layers();
        int top = layers.size() - 1, at = sky.indexOf(chosen) < 0 ? top : sky.indexOf(chosen);
        boolean atMoons = moons && sky.indexOf(chosen) >= 0 && hasMoons(layers.get(at));
        List<Row> rows = new ArrayList<Row>();
        List<Integer> owners = new ArrayList<Integer>();
        for (int i = top; i >= 0; i--) {
            rows.add(row(sky, i).chosen(i == at && !atMoons));
            owners.add(i);
            if (!hasMoons(layers.get(i))) continue;
            rows.add(moons(layers.get(i)).chosen(i == at && atMoons));
            owners.add(i);
        }
        Button add = sky.isFull() ? Button.of(word("layer.add"), null) : Button.opens(word("layer.add"), this::kinds);
        List<Block> list = new ArrayList<Block>();
        if (!rows.isEmpty()) list.add(Block.ordered(rows, (from, to) -> move(layers.get(owners.get(from)).id(), target(owners, from, to))));
        list.add(Block.bar(add.icon(Icon.PLUS)));
        return Block.split(list, at < 0 ? Collections.<Block>emptyList()
                : atMoons ? Collections.singletonList(Block.card(strength(value(layers.get(at))))) : settings(sky, at));
    }

    private void choose(int id, boolean itsMoons) {
        chosen = id;
        moons = itsMoons;
    }

    // The moons are a part of the eclipse, so that they stay in line with it, but the list shows them like a layer.
    private static boolean hasMoons(SkyLayer layer) { return layer.kind().uses(SkyLayer.Param.PHASES); }

    // An eclipse and its moons are two rows that move as one, and each move goes past at least one other layer.
    private static int target(List<Integer> owners, int from, int to) {
        int owner = owners.get(from), by = Integer.compare(to, from);
        Set<Integer> passed = new HashSet<Integer>();
        for (int i = from; i != to; i += by) passed.add(owners.get(i + by));
        passed.remove(owner);
        return Math.max(0, Math.min(owners.get(0), owner - by * Math.max(1, passed.size())));
    }

    private Row moons(SkyLayer layer) {
        int id = layer.id();
        boolean shows = layer.param(SkyLayer.Param.PHASES) > 0;
        Text word = word(shows ? "layer.hide" : "layer.show");
        Runnable turn = () -> edit(id, now -> now.withParam(SkyLayer.Param.PHASES, shows ? 0 : SkyLayer.Param.PHASES.max()));
        Icon icon = shows ? Icon.EYE : Icon.EYE_OFF;
        Row row = Row.of(Text.of(Texts.param(layer.kind(), SkyLayer.Param.PHASES)), Button.of(word, turn).small(icon),
                Button.more(Button.of(word, turn).icon(icon))).id("layer/" + id + "/moons").opens(() -> choose(id, true));
        return shows && layer.output() == SkyLayer.Output.SHOW ? row : row.quiet();
    }

    private static Row strength(Value<SkyLayer> eclipse) {
        SkyLayer.Param p = SkyLayer.Param.PHASES;
        return Row.of(word("layer.strength"), SettingRows.percent(eclipse.part(l -> l.param(p), (l, v) -> l.withParam(p, v)))).id(p.key);
    }

    private Row row(SkyDesign sky, int index) {
        SkyLayer layer = sky.layers().get(index);
        int id = layer.id();
        boolean shows = layer.output() == SkyLayer.Output.SHOW;
        SkyLayer.Output other = shows ? SkyLayer.Output.MASK_ONLY : SkyLayer.Output.SHOW;
        Button eye = Button.of(word(shows ? "layer.hide" : "layer.show"), () -> edit(id, now -> now.withOutput(other)))
                .small(shows ? Icon.EYE : Icon.EYE_OFF);
        List<Button> more = new ArrayList<Button>();
        if (layer.kind().uses(SkyLayer.Param.SEED)) {
            more.add(Button.of(word("layer.shuffle"), () -> edit(id,
                    now -> now.withParam(SkyLayer.Param.SEED, (int) ((now.param(SkyLayer.Param.SEED) * 7919L + 17) % SEEDS)))).icon(Icon.SPARKLES));
        }
        more.add(Button.of(word("copy"), sky.isFull() ? null : () -> {
            choose(sky().nextId(), false);
            edit(now -> now.withCopied(now.indexOf(id)));
        }).icon(Icon.COPY));
        more.add(Button.of(word("delete"), () -> {
            edit(now -> now.withoutLayer(now.indexOf(id)));
            session.menu.sayWithUndo(word("deleted", name(sky, layer)));
        }).icon(Icon.TRASH).red().gap());
        Row row = Row.of(name(sky, layer), eye, Button.more(more.toArray(new Button[0]))).id("layer/" + id).opens(() -> choose(id, false));
        return shows ? row : row.quiet();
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

    private Popup kinds() {
        List<Button> kinds = new ArrayList<Button>();
        SkyLayer.Role before = SkyLayer.Role.GENERATOR;
        for (SkyLayer.Kind kind : SkyLayer.Kind.values()) {
            Button entry = Button.of(Text.of(Texts.kind(kind)), () -> add(kind));
            kinds.add(kind.role() == before ? entry : entry.gap());
            before = kind.role();
        }
        return Popup.menu(kinds);
    }

    private void add(SkyLayer.Kind kind) {
        choose(sky().nextId(), false);
        edit(sky -> {
            SkyDesign next = sky.withAdded(kind);
            int last = next.layers().size() - 1;
            return LIGHTS.contains(kind) ? next.withLayer(last, next.layers().get(last).withBlend(SkyLayer.Blend.ADD)) : next;
        });
    }

    private void move(int id, int to) {
        edit(sky -> {
            SkyDesign next = sky;
            for (int i = sky.indexOf(id); i != to; i = next.indexOf(id)) {
                int by = to > i ? 1 : -1;
                SkyLayer blocked = next.moveBlocker(i, by);
                if (blocked != null) next = next.withLayer(next.indexOf(blocked.id()), blocked.withMask(SkyMask.NONE));
                next = next.withMoved(i, by);
            }
            return next;
        });
    }

    // ---- the chosen layer

    private List<Block> settings(SkyDesign sky, int index) {
        SkyLayer layer = sky.layers().get(index);
        Value<SkyLayer> value = value(layer);
        List<Block> cards = new ArrayList<Block>();
        SettingRows.addCard(cards, look(layer.kind(), value));
        List<Row> mix = new ArrayList<Row>();
        mix.add(Row.of(word("layer.strength"), SettingRows.percent(value.part(SkyLayer::opacity, SkyLayer::withOpacity))));
        mix.add(Row.of(word("layer.mix"), Control.picker(value.part(SkyLayer::blend, SkyLayer::withBlend), Arrays.asList(SkyLayer.Blend.values()),
                each -> Text.of(Texts.value(each)))));
        if (index > 0) mix.add(Row.of(word("layer.where"), where(sky, index, value.part(SkyLayer::mask, SkyLayer::withMask))));
        cards.add(Block.card(mix));
        List<Row> place = new ArrayList<Row>();
        for (Transform.Axis a : Arrays.asList(Transform.Axis.YAW, Transform.Axis.PITCH, Transform.Axis.SCALE, Transform.Axis.ROLL)) {
            if (layer.kind().axes().contains(a)) place.add(axis(value, layer.kind(), a));
        }
        SettingRows.addCard(cards, place);
        return cards;
    }

    private static List<Row> look(SkyLayer.Kind kind, Value<SkyLayer> value) {
        List<Control> colors = new ArrayList<Control>();
        List<Row> rows = new ArrayList<Row>();
        for (SkyLayer.Param p : kind.params()) {
            if (p == SkyLayer.Param.SEED || p == SkyLayer.Param.PHASES) continue;
            Text name = Text.of(Texts.param(kind, p));
            Value<Integer> number = value.part(l -> l.param(p), (l, v) -> l.withParam(p, v));
            if (p.isColor()) {
                Control chip = Control.chip(name, number);
                // The jets of a galaxy are light, which has no opacity.
                colors.add(p == SkyLayer.Param.COLOR_3 ? chip : Control.seeThrough(chip));
            } else {
                rows.add(Row.of(name, Control.slider(number, p.min(), p.max(), p == SkyLayer.Param.TILT ? Text::degrees : Text::percent)).id(p.key));
            }
        }
        if (!colors.isEmpty()) rows.add(0, Row.of(word("layer.colors"), colors.toArray(new Control[0])));
        return rows;
    }

    private Value<SkyLayer> value(SkyLayer open) {
        return new Value<SkyLayer>() {
            @Override
            public SkyLayer get() {
                int i = sky().indexOf(open.id());
                return i < 0 ? open : sky().layers().get(i);
            }

            @Override public void set(SkyLayer next) { LayerBlocks.this.edit(open.id(), now -> next); }

            @Override public void edit(UnaryOperator<SkyLayer> change) { LayerBlocks.this.edit(open.id(), change); }

            @Override public SkyLayer base() { return was(open); }
        };
    }

    private SkyLayer was(SkyLayer layer) {
        Profile base = session.base(), from = base == null ? null : Base.ofSky(session.now(), base);
        SkyDesign sky = from == null ? SkyDesign.NONE : from.get(Category.SKY).sky();
        int i = sky.indexOf(layer.id());
        return i < 0 || sky.layers().get(i).kind() != layer.kind() ? null : sky.layers().get(i);
    }

    private static Row axis(Value<SkyLayer> layer, SkyLayer.Kind kind, Transform.Axis a) {
        // A layer of the player has no other one to compare with, but every kind has a place where it starts.
        Value<Integer> place = layer.part(l -> l.transform().get(a), (l, v) -> l.withTransform(l.transform().with(a, v)));
        Integer was = place.base();
        Integer base = was == null ? Integer.valueOf(kind.defaultTransform().get(a)) : was;
        return Row.of(Text.of(Texts.axis(a)), Control.slider(place.withBase(() -> base), Transform.min(a), Transform.max(a),
                a == Transform.Axis.SCALE ? Text::percent : Text::degrees)).id("place/" + Texts.axis(a));
    }

    private static Control where(SkyDesign sky, int index, Value<SkyMask> mask) {
        List<SkyMask> masks = new ArrayList<SkyMask>();
        masks.add(SkyMask.NONE);
        for (SkyLayer below : sky.below(index)) for (SkyMask.Mode mode : SkyMask.Mode.values()) masks.add(SkyMask.of(below.id(), mode));
        return Control.picker(mask, masks, m -> m.isNone() ? word("layer.everywhere")
                : Text.of(Texts.where(m.mode()), name(sky, sky.layers().get(sky.indexOf(m.layer())))));
    }
}

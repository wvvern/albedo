package dev.albedo.core.config;

import dev.albedo.core.Colors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.albedo.core.config.Fields.keys;

/**
 * Reads and writes the layers of a custom sky inside the sky category, for example
 * {@code "sky": {"mode": "layers", "celestial": "hide", "layers": [{"id": 1, "kind": "gradient", ...}]}}, where
 * {@link Fields} reports and keeps what is not understood.
 */
final class SkyCodec {
    /** The keys of the sky category that exist only with the style "layers". */
    static final List<String> KEYS = Arrays.asList("celestial", "light", "extent", "render", "spikes", "turning", "layers");
    static final String TURNING = "turning";
    /** The skies of the player that do not show, each an object with {@link #KEYS}. */
    static final String OWN = "ownSkies", OWN_AT = "ownSkyAt";
    private static final List<String> TURNING_KEYS = Arrays.asList("amount", "speed", "clock", "height", "direction", "pole", "trails",
            "trailLight");
    private static final List<String> LAYER_KEYS = Arrays.asList("id", "kind", "blend", "opacity", "output", "mask", "color1", "color2",
            "color3", "amount", "height", "tilt", "dust", "jets", "detail", "motion", "seed", "speed", "length", "shower", "twinkle",
            "pulse", "transform");
    private static final String MASK = "mask";
    private static final List<String> MASK_KEYS = Arrays.asList("layer", "mode");
    /** Left out at 0, so that the file stays short. */
    private static final Set<SkyLayer.Param> OPTIONAL_PARAMS =
            EnumSet.of(SkyLayer.Param.TWINKLE, SkyLayer.Param.PULSE, SkyLayer.Param.DETAIL, SkyLayer.Param.MOTION);
    private static final List<String> TRANSFORM_KEYS = keys(Arrays.asList(Transform.Axis.values()));

    private SkyCodec() {}

    /** The custom sky of a sky category, or {@link SkyDesign#NONE} when the style is not "layers". */
    static SkyDesign decode(Fields category, boolean layersStyle) {
        if (!layersStyle) {
            // A style that is not understood can use them, so that one report is enough.
            for (String k : KEYS) category.keepWith("mode", k, category.refused("mode") ? null : "works only with \"mode\": \"layers\"");
            return SkyDesign.NONE;
        }
        return design(category);
    }

    /** The skies in {@link #OWN}, where the file keeps the text of all of them as long as one is not understood. */
    static OwnSkies decodeOwn(Fields category) {
        List<SkyDesign> skies = new ArrayList<SkyDesign>();
        boolean understood = true;
        for (Fields f : category.list(OWN)) {
            f.only(KEYS);
            skies.add(design(f));
            understood &= f.keepsNothing();
        }
        if (!understood) category.refuse(OWN, null);
        return skies.isEmpty() ? OwnSkies.NONE : new OwnSkies(skies, category.number(OWN_AT, 0, skies.size() - 1, -1));
    }

    static void encode(Map<String, Object> out, OwnSkies own) {
        if (own.skies().isEmpty()) return;
        List<Object> skies = new ArrayList<Object>();
        for (SkyDesign d : own.skies()) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            encode(m, d);
            skies.add(m);
        }
        out.put(OWN, skies);
        if (own.at() >= 0) out.put(OWN_AT, own.at());
    }

    private static SkyDesign design(Fields category) {
        List<Fields> list = category.list("layers");
        if (list.size() > SkyDesign.MAX_LAYERS) {
            category.refuse("layers", "a sky has a maximum of " + SkyDesign.MAX_LAYERS + " layers");
            list = list.subList(0, SkyDesign.MAX_LAYERS);
        }
        Set<Integer> written = new HashSet<Integer>(), below = new HashSet<Integer>();
        for (Fields l : list) if (l.get("id") instanceof Number) written.add((int) ((Number) l.get("id")).doubleValue());
        List<SkyLayer> layers = new ArrayList<SkyLayer>();
        for (Fields l : list) {
            SkyLayer layer = layer(l, below, written);
            below.add(layer.id());
            layers.add(layer);
        }
        return new SkyDesign(layers, category.choice("celestial", SkyDesign.Celestial.SHOW), category.choice("light", SkyDesign.Light.FIXED),
                category.choice("extent", SkyDesign.Extent.HORIZON), category.choice("render", SkyDesign.Render.SHARP),
                category.choice("spikes", SkyDesign.Spikes.SCREEN), turning(category.object(TURNING)));
    }

    /** The turning of a design, where each missing key keeps the value of {@link SkyTurning#STILL}, as in older files. */
    private static SkyTurning turning(Fields f) {
        if (f == null) return SkyTurning.DEFAULT;
        f.only(TURNING_KEYS);
        SkyTurning d = SkyTurning.STILL;
        return new SkyTurning(
                f.number("amount", 0, 100, d.amount()),
                f.number("speed", 1, SkyTurning.MAX_SPEED, d.speed()),
                f.choice("clock", d.clock()),
                f.number("height", 0, SkyTurning.MAX_POLE_HEIGHT, d.poleHeight()),
                f.choice("direction", d.direction()),
                f.number("pole", 0, SkyTurning.MAX_POLE, d.pole()),
                f.number("trails", 0, SkyTurning.MAX_TRAILS, d.trails()),
                f.number("trailLight", 0, 100, d.trailLight()));
    }

    /**
     * One layer, whose mask may name only an id in {@code below}.
     *
     * @param written the ids in the file, which a layer without an own id does not get
     */
    private static SkyLayer layer(Fields f, Set<Integer> below, Set<Integer> written) {
        int id = f.number("id", 1, SkyLayer.MAX_ID, 0);
        if (id == 0 || below.contains(id)) {
            // The new id goes into the file, because a mask can name it.
            if (!f.refused("id")) f.report("id", id == 0 ? "use a whole number from 1" : "another layer has id " + id);
            for (id = 1; below.contains(id) || written.contains(id); ) id++;
        }
        SkyLayer.Kind kind = f.choice("kind", null, Arrays.asList(SkyLayer.Kind.values()));
        if (kind == null) {
            if (!f.refused("kind")) f.refuse("kind", "use one of " + keys(Arrays.asList(SkyLayer.Kind.values())));
            // A layer that nobody sees takes the place of the unknown one, so that the player can still move or delete it.
            SkyLayer unseen = SkyLayer.of(id, SkyLayer.Kind.GRADIENT).withOpacity(0);
            return unseen.withKept(f.keptWhole(encode(unseen)));
        }
        f.only(LAYER_KEYS);
        Map<SkyLayer.Param, Integer> params = new EnumMap<SkyLayer.Param, Integer>(SkyLayer.Param.class);
        for (SkyLayer.Param p : SkyLayer.Param.values()) {
            if (!f.has(p.key)) continue;
            if (!kind.uses(p)) f.refuse(p.key, "has no meaning for " + kind.key() + ". It uses " + paramKeys(kind));
            else params.put(p, p.isColor() ? f.color(p.key, kind.defaultValue(p)) : f.number(p.key, p.min(), p.max(), kind.defaultValue(p)));
        }
        SkyLayer layer = new SkyLayer(id, kind, f.choice("blend", SkyLayer.Blend.NORMAL),
                f.number("opacity", 0, 100, SkyLayer.FULL_OPACITY), f.choice("output", SkyLayer.Output.SHOW), mask(f, below), params,
                transform(f.object("transform"), kind));
        return layer.withKept(f.kept(encode(layer)));
    }

    private static SkyMask mask(Fields layer, Set<Integer> below) {
        Fields f = layer.object(MASK);
        if (f == null) return SkyMask.NONE;
        int id = f.number("layer", 1, SkyLayer.MAX_ID, 0);
        if (!below.contains(id)) {
            layer.refuse(MASK, id == 0 ? "set \"layer\" to the id of a lower layer" : "no layer below this one has id " + id);
            return SkyMask.NONE;
        }
        f.only(MASK_KEYS);
        return SkyMask.of(id, f.choice("mode", SkyMask.Mode.LIGHT));
    }

    private static Transform transform(Fields f, SkyLayer.Kind kind) {
        Transform t = Transform.IDENTITY;
        if (f == null) return t;
        f.only(TRANSFORM_KEYS);
        for (Transform.Axis a : Transform.Axis.values()) {
            String key = a.key();
            if (!f.has(key)) continue;
            if (!kind.axes().contains(a)) f.refuse(key, "has no meaning for " + kind.key() + ". It uses " + keys(kind.axes()));
            else t = t.with(a, f.number(key, Transform.min(a), Transform.max(a), Transform.identity(a)));
        }
        return t;
    }

    /** What a layer keeps, where a mask that the player removed takes its own unknown values along. */
    private static Kept kept(SkyLayer l) {
        return l.mask().isNone() ? l.kept().with(MASK, Kept.NONE) : l.kept();
    }

    /** The design after a save, as in {@link ConfigCodec#settled}. */
    static SkyDesign settled(SkyDesign design) {
        List<SkyLayer> layers = new ArrayList<SkyLayer>();
        for (SkyLayer l : design.layers()) layers.add(l.withKept(kept(l).after(encode(l))));
        return design.withLayers(layers);
    }

    static void encode(Map<String, Object> out, SkyDesign design) {
        if (design.celestial() != SkyDesign.Celestial.SHOW) out.put("celestial", design.celestial().key());
        if (design.light() != SkyDesign.Light.FIXED) out.put("light", design.light().key());
        if (design.extent() != SkyDesign.Extent.HORIZON) out.put("extent", design.extent().key());
        if (design.render() != SkyDesign.Render.SHARP) out.put("render", design.render().key());
        if (design.spikes() != SkyDesign.Spikes.SCREEN) out.put("spikes", design.spikes().key());
        if (!design.turning().equals(SkyTurning.DEFAULT)) out.put(TURNING, encode(design.turning()));
        List<Object> layers = new ArrayList<Object>();
        for (SkyLayer l : design.layers()) {
            Map<String, Object> m = encode(l);
            kept(l).addTo(m);
            layers.add(m);
        }
        out.put("layers", layers);
    }

    /** The keys of a turning whose values differ from {@link SkyTurning#STILL}, which the decoder reads back the same. */
    static Map<String, Object> encode(SkyTurning t) {
        SkyTurning d = SkyTurning.STILL;
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        if (t.amount() != d.amount()) m.put("amount", t.amount());
        if (t.speed() != d.speed()) m.put("speed", t.speed());
        if (t.clock() != d.clock()) m.put("clock", t.clock().key());
        if (t.poleHeight() != d.poleHeight()) m.put("height", t.poleHeight());
        if (t.direction() != d.direction()) m.put("direction", t.direction().key());
        if (t.pole() != d.pole()) m.put("pole", t.pole());
        if (t.trails() != d.trails()) m.put("trails", t.trails());
        if (t.trailLight() != d.trailLight()) m.put("trailLight", t.trailLight());
        return m;
    }

    private static Map<String, Object> encode(SkyLayer l) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("id", l.id());
        m.put("kind", l.kind().key());
        if (l.blend() != SkyLayer.Blend.NORMAL) m.put("blend", l.blend().key());
        if (l.opacity() != SkyLayer.FULL_OPACITY) m.put("opacity", l.opacity());
        if (l.output() != SkyLayer.Output.SHOW) m.put("output", l.output().key());
        if (!l.mask().isNone()) {
            Map<String, Object> mask = new LinkedHashMap<String, Object>();
            mask.put("layer", l.mask().layer());
            mask.put("mode", l.mask().mode().key());
            m.put(MASK, mask);
        }
        for (SkyLayer.Param p : l.kind().params()) {
            if (OPTIONAL_PARAMS.contains(p) && l.param(p) == 0) continue;
            m.put(p.key, p.isColor() ? (Object) Colors.format(l.param(p)) : l.param(p));
        }
        Map<String, Object> t = new LinkedHashMap<String, Object>();
        for (Transform.Axis a : l.kind().axes()) {
            if (l.transform().get(a) != Transform.identity(a)) t.put(a.key(), l.transform().get(a));
        }
        if (!t.isEmpty()) m.put("transform", t);
        return m;
    }

    private static List<String> paramKeys(SkyLayer.Kind kind) {
        List<String> out = new ArrayList<String>();
        for (SkyLayer.Param p : kind.params()) out.add(p.key);
        if (!kind.axes().isEmpty()) out.add("transform");
        return out;
    }
}

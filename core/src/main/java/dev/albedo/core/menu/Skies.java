package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.OwnSkies;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.sky.SkyPresets;

import java.util.ArrayList;
import java.util.List;

/**
 * The skies that a profile can choose from: the one of the game, one color, the ready-made ones, the one that the profile began with,
 * and those that the player made, which never get lost. Two skies with the same layers are the same one, however they turn.
 */
public final class Skies {
    public enum Kind { VANILLA, ONE_COLOR, READY, BASE, OWN }

    public static final class Choice {
        private final Kind kind;
        private final String name;
        private final SkyDesign design;
        private final int own;
        private final boolean chosen;

        private Choice(Kind kind, String name, SkyDesign design, int own, boolean chosen) {
            this.kind = kind;
            this.name = name;
            this.design = design;
            this.own = own;
            this.chosen = chosen;
        }

        public Kind kind() { return kind; }

        /** The key of a ready-made sky, the name of the base profile, or null. */
        public String name() { return name; }

        /** The layers, or null for a sky without them. */
        public SkyDesign design() { return design; }

        /** The number of a sky of the player from 0 on. */
        public int own() { return own; }

        public boolean chosen() { return chosen; }
    }

    private Skies() {}

    public static List<Choice> of(Profile p) {
        CategorySettings sky = p.get(Category.SKY);
        Appearance.Mode style = sky.style();
        SkyDesign now = style == Appearance.Mode.LAYERS ? sky.sky() : null, base = base(p);
        List<Choice> out = new ArrayList<Choice>();
        out.add(new Choice(Kind.VANILLA, null, null, 0, style == Appearance.Mode.ORIGINAL));
        out.add(new Choice(Kind.ONE_COLOR, null, null, 0, style == Appearance.Mode.SOLID));
        for (SkyPresets.Preset r : SkyPresets.all()) out.add(new Choice(Kind.READY, r.key(), r.design(), 0, same(now, r.design())));
        if (base != null && ready(base) == null) out.add(new Choice(Kind.BASE, Presets.baseOf(p).name(), base, 0, same(now, base)));
        List<SkyDesign> own = new ArrayList<SkyDesign>(sky.ownSkies().skies());
        int shown = isOwn(p) ? place(sky) : -1;
        if (shown >= 0) own.add(shown, now);
        for (int i = 0; i < own.size(); i++) out.add(new Choice(Kind.OWN, null, own.get(i), i, i == shown));
        return out;
    }

    /** Shows another sky, and keeps the one that the player made. */
    public static Profile choose(Profile p, Choice next) {
        if (next.chosen) return p;
        CategorySettings sky = parked(p);
        switch (next.kind) {
            case VANILLA: return p.with(Category.SKY, sky.withStyle(Appearance.Mode.ORIGINAL));
            case ONE_COLOR: return p.with(Category.SKY, sky.withStyle(Appearance.Mode.SOLID));
            case READY: return p.with(Category.SKY, shown(sky, started(next.design, p.get(Category.SKY))));
            case BASE: return p.with(Category.SKY, shown(sky, next.design));
            default:
                List<SkyDesign> own = new ArrayList<SkyDesign>(sky.ownSkies().skies());
                SkyDesign mine = own.remove(next.own);
                return p.with(Category.SKY, shown(sky, mine).withOwnSkies(new OwnSkies(own, next.own)));
        }
    }

    /** Shows a sky with layers: the one before another style, else one of the player, the one that the profile began with, or a ready-made one. */
    static Profile withLayers(Profile p) {
        SkyDesign before = p.get(Category.SKY).sky();
        Choice next = null;
        for (Choice c : of(p)) {
            if (c.design == null) continue;
            if (same(c.design, before)) return choose(p, c);
            if (next == null || c.kind.ordinal() > next.kind.ordinal()) next = c;
        }
        return choose(p, next);
    }

    /** Takes away the sky that shows now, which the player made. After it comes the one that the profile began with, or that of the game. */
    public static Profile removed(Profile p) {
        if (!isOwn(p)) return p;
        CategorySettings sky = p.get(Category.SKY);
        sky = sky.withOwnSkies(new OwnSkies(sky.ownSkies().skies(), -1));
        SkyDesign before = base(p);
        if (before != null) return p.with(Category.SKY, shown(sky, before));
        Profile base = Presets.baseOf(p);
        return p.with(Category.SKY, sky.withStyle(base == null ? Appearance.Mode.ORIGINAL : base.get(Category.SKY).style()));
    }

    /** Whether the player made the sky that shows now. */
    public static boolean isOwn(Profile p) {
        CategorySettings sky = p.get(Category.SKY);
        if (sky.style() != Appearance.Mode.LAYERS || sky.sky().isEmpty()) return false;
        return ready(sky.sky()) == null && !same(sky.sky(), base(p));
    }

    /** What the settings beside the layers had before the player changed them, or null where there is nothing to compare them with. */
    static SkyDesign started(Profile now, Profile base) {
        SkyDesign sky = now.get(Category.SKY).sky(), from = layers(base);
        if (from != null && (same(sky, from) || ready(sky) == null)) return from;
        return ready(sky);
    }

    static boolean changed(Profile now, Profile base) {
        CategorySettings a = now.get(Category.SKY), b = base.get(Category.SKY);
        return a.style() != b.style() || a.style() == Appearance.Mode.LAYERS && !same(a.sky(), b.sky());
    }

    static Profile reset(Profile now, Profile base) {
        return now.with(Category.SKY, base.get(Category.SKY).withOwnSkies(parked(now).ownSkies()));
    }

    private static boolean same(SkyDesign a, SkyDesign b) { return a != null && b != null && a.layers().equals(b.layers()); }

    private static SkyDesign layers(Profile p) {
        CategorySettings sky = p == null ? null : p.get(Category.SKY);
        return sky == null || sky.style() != Appearance.Mode.LAYERS ? null : sky.sky();
    }

    private static SkyDesign base(Profile p) { return layers(Presets.baseOf(p)); }

    private static SkyDesign ready(SkyDesign sky) {
        for (SkyPresets.Preset r : SkyPresets.all()) if (same(sky, r.design())) return r.design();
        return null;
    }

    /** A ready-made sky turns as the one before it, unless it needs a turning of its own. */
    private static SkyDesign started(SkyDesign ready, CategorySettings before) {
        boolean keeps = ready.turning().equals(SkyTurning.DEFAULT) && before.style() == Appearance.Mode.LAYERS;
        return keeps ? ready.withTurning(before.sky().turning()) : ready;
    }

    private static CategorySettings shown(CategorySettings sky, SkyDesign design) {
        return sky.withStyle(Appearance.Mode.LAYERS).withSky(design);
    }

    private static int place(CategorySettings sky) { return sky.ownSkies().at() < 0 ? sky.ownSkies().skies().size() : sky.ownSkies().at(); }

    /** The sky settings where the sky that shows is among the kept ones too, if the player made it. */
    private static CategorySettings parked(Profile p) {
        CategorySettings sky = p.get(Category.SKY);
        List<SkyDesign> own = new ArrayList<SkyDesign>(sky.ownSkies().skies());
        if (isOwn(p)) own.add(place(sky), sky.sky());
        return sky.withOwnSkies(new OwnSkies(own, -1));
    }
}

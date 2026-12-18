package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.OwnSkies;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.sky.SkyPresets;
import dev.albedo.settingsui.api.Text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.UnaryOperator;

import static dev.albedo.core.menu.AlbedoMenu.word;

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

        public String name() { return name; }

        public SkyDesign design() { return design; }

        public int own() { return own; }

        public boolean chosen() { return chosen; }
    }

    private Skies() {}

    public static List<Choice> of(Profile p) {
        CategorySettings sky = p.get(Category.SKY);
        Appearance.Mode style = sky.style();
        SkyDesign now = style == Appearance.Mode.LAYERS ? sky.sky() : null, base = base(p);
        boolean activeOwn = isOwn(p);
        List<Choice> out = new ArrayList<Choice>();
        out.add(new Choice(Kind.VANILLA, null, null, 0, style == Appearance.Mode.ORIGINAL));
        out.add(new Choice(Kind.ONE_COLOR, null, null, 0, style == Appearance.Mode.SOLID));
        for (SkyPresets.Preset r : SkyPresets.all()) {
            out.add(new Choice(Kind.READY, r.key(), r.design(), 0, !activeOwn && same(now, r.design())));
        }
        if (base != null && ready(base) == null) {
            out.add(new Choice(Kind.BASE, Presets.baseOf(p).name(), base, 0, !activeOwn && same(now, base)));
        }
        List<SkyDesign> own = new ArrayList<SkyDesign>(sky.ownSkies().skies());
        int shown = activeOwn ? place(sky) : -1;
        if (shown >= 0) own.add(shown, now);
        for (int i = 0; i < own.size(); i++) out.add(new Choice(Kind.OWN, own.get(i).name(), own.get(i), i, i == shown));
        return out;
    }

    public static Choice chosen(Profile p) {
        for (Choice c : of(p)) if (c.chosen) return c;
        return null;
    }

    public static Profile renamed(Profile p, String name) {
        String clean = name == null ? "" : name.trim();
        CategorySettings sky = p.get(Category.SKY);
        if (clean.isEmpty() || sky.style() != Appearance.Mode.LAYERS || sky.sky().isEmpty()) return p;
        return p.with(Category.SKY, sky.withSky(sky.sky().withName(clean)));
    }

    public static Profile copied(Profile p, String name) {
        CategorySettings sky = p.get(Category.SKY);
        if (sky.style() != Appearance.Mode.LAYERS || sky.sky().isEmpty()) return p;
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty()) clean = copyLabel(p);
        CategorySettings parked = parked(p);
        return p.with(Category.SKY, shown(parked, sky.sky().withName(clean)));
    }

    public static Profile edited(Profile p, UnaryOperator<SkyDesign> change) {
        boolean wasOwn = isOwn(p);
        Choice before = wasOwn ? null : chosen(p);
        Profile next = ProfileSettings.withSky(p, change.apply(p.get(Category.SKY).sky()));
        if (!wasOwn && isOwn(next) && next.get(Category.SKY).sky().name().isEmpty() && before != null && before.design() != null) {
            String auto = freeName(next, word("profile.mine", label(before)).get());
            next = renamed(next, auto);
        }
        return next;
    }

    static String copyLabel(Profile p) {
        Choice now = chosen(p);
        String base = now == null ? word("sky.custom").get() : label(now).get();
        return freeName(p, word("profile.copy", base).get());
    }

    static Text label(Choice sky) {
        switch (sky.kind()) {
            case READY: return Text.of(Texts.readySky(sky.name()));
            case BASE: return ProfileNames.of(sky.name());
            default:
                if (sky.name() != null && !sky.name().isEmpty()) return Text.data(sky.name());
                return sky.own() == 0 ? word("sky.custom") : word("sky.custom_more", sky.own() + 1);
        }
    }

    private static String freeName(Profile p, String wanted) {
        Set<String> used = new HashSet<String>();
        for (Choice c : of(p)) if (c.kind() == Kind.OWN && c.name() != null && !c.name().isEmpty()) used.add(c.name().toLowerCase(Locale.ROOT));
        if (!used.contains(wanted.toLowerCase(Locale.ROOT))) return wanted;
        for (int n = 2;; n++) {
            String candidate = wanted + " " + n;
            if (!used.contains(candidate.toLowerCase(Locale.ROOT))) return candidate;
        }
    }

    public static Profile choose(Profile p, Choice next) {
        if (next.chosen && (next.design == null || next.kind == Kind.OWN || next.design.equals(p.get(Category.SKY).sky()))) return p;
        CategorySettings sky = parked(p);
        switch (next.kind) {
            case VANILLA: return p.with(Category.SKY, sky.withStyle(Appearance.Mode.ORIGINAL));
            case ONE_COLOR: return p.with(Category.SKY, sky.withStyle(Appearance.Mode.SOLID));
            case READY:
            case BASE: return p.with(Category.SKY, shown(sky, next.design));
            default:
                List<SkyDesign> own = new ArrayList<SkyDesign>(sky.ownSkies().skies());
                SkyDesign mine = own.remove(next.own);
                return p.with(Category.SKY, shown(sky, mine).withOwnSkies(new OwnSkies(own, next.own)));
        }
    }

    static Profile withLayers(Profile p) {
        SkyDesign before = p.get(Category.SKY).sky();
        Choice sameLayers = null, next = null;
        for (Choice c : of(p)) {
            if (c.design == null) continue;
            if (c.design.equals(before)) return choose(p, c);
            if (sameLayers == null && same(c.design, before)) sameLayers = c;
            if (next == null || c.kind.ordinal() > next.kind.ordinal()) next = c;
        }
        return choose(p, sameLayers != null ? sameLayers : next);
    }

    public static Profile removed(Profile p) {
        if (!isOwn(p)) return p;
        CategorySettings sky = p.get(Category.SKY);
        sky = sky.withOwnSkies(new OwnSkies(sky.ownSkies().skies(), -1));
        SkyDesign before = base(p);
        if (before != null) return p.with(Category.SKY, shown(sky, before));
        Profile base = Presets.baseOf(p);
        return p.with(Category.SKY, sky.withStyle(base == null ? Appearance.Mode.ORIGINAL : base.get(Category.SKY).style()));
    }

    public static boolean isOwn(Profile p) {
        CategorySettings sky = p.get(Category.SKY);
        if (sky.style() != Appearance.Mode.LAYERS || sky.sky().isEmpty()) return false;
        return !sky.sky().name().isEmpty() || ready(sky.sky()) == null && !same(sky.sky(), base(p));
    }

    static SkyDesign started(Profile now, Profile base) {
        SkyDesign sky = now.get(Category.SKY).sky(), from = layers(base);
        if (from != null && (same(sky, from) || ready(sky) == null)) return from;
        return ready(sky);
    }

    static boolean changed(Profile now, Profile base) {
        CategorySettings a = now.get(Category.SKY), b = base.get(Category.SKY);
        return a.style() != b.style()
                || a.style() == Appearance.Mode.LAYERS && (!same(a.sky(), b.sky()) || !a.sky().name().equals(b.sky().name()));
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

    private static CategorySettings shown(CategorySettings sky, SkyDesign design) {
        return sky.withStyle(Appearance.Mode.LAYERS).withSky(design);
    }

    private static int place(CategorySettings sky) { return sky.ownSkies().at() < 0 ? sky.ownSkies().skies().size() : sky.ownSkies().at(); }

    private static CategorySettings parked(Profile p) {
        CategorySettings sky = p.get(Category.SKY);
        List<SkyDesign> own = new ArrayList<SkyDesign>(sky.ownSkies().skies());
        if (isOwn(p)) own.add(place(sky), sky.sky());
        return sky.withOwnSkies(new OwnSkies(own, -1));
    }
}

package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.OwnSkies;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.Teams;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.texture.Foliage;
import dev.albedo.core.texture.Layout;
import dev.albedo.core.texture.TextureKey;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every rendering decision, answered from one immutable profile snapshot, thread-safe because texture loading runs on
 * worker threads on modern versions.
 */
public final class Policy {
    public static final Policy DISABLED = new Policy(null);
    /** Far above the brightness slider's maximum of 1.0: the lightmap ends up fully lit everywhere. */
    static final float FULLBRIGHT_GAMMA = 16f;

    private final Profile profile; // null when disabled
    private final ConcurrentHashMap<TextureKey, Appearance> cache = new ConcurrentHashMap<TextureKey, Appearance>();

    private Policy(Profile profile) {
        this.profile = profile;
    }

    public static Policy of(Config config) {
        return config.enabled() ? new Policy(config.activeProfile()) : DISABLED;
    }

    public static Policy of(Profile profile) {
        return new Policy(profile);
    }

    public enum SkyStyle {
        VANILLA,
        FLAT,
        LAYERS
    }

    public boolean sameTextures(Policy other) {
        if (profile == null || other.profile == null) return profile == other.profile;
        return textureLooks(profile).equals(textureLooks(other.profile)) && profile.is(Toggle.FOLIAGE) == other.profile.is(Toggle.FOLIAGE);
    }

    public boolean sameMeshes(Policy other) {
        return shows(Toggle.SHADING) == other.shows(Toggle.SHADING) && removeTint(Category.BLOCKS) == other.removeTint(Category.BLOCKS)
                && removeTint(Category.FLUIDS) == other.removeTint(Category.FLUIDS);
    }

    // Strip the settings that change no texture of the game, so that their edits do not trigger texture repaints.
    private static Map<Category, CategorySettings> textureLooks(Profile p) {
        Map<Category, CategorySettings> out = new EnumMap<Category, CategorySettings>(Category.class);
        out.putAll(p.configured());
        CategorySettings sky = out.get(Category.SKY);
        if (sky != null) out.put(Category.SKY, sky.withSky(sky.sky().texturesOnly()).withOwnSkies(OwnSkies.NONE));
        // The item bits and the team looks are in copies of the textures.
        out.put(Category.PARTICLES, p.get(Category.PARTICLES).withItemBits(false));
        out.put(Category.PLAYERS, p.get(Category.PLAYERS).withTeams(Teams.OFF));
        return out;
    }

    public Appearance appearanceFor(TextureKey key) {
        if (profile == null) return Appearance.ORIGINAL;
        Appearance cached = cache.get(key);
        if (cached != null) return cached;
        Appearance a = resolve(key);
        cache.put(key, a);
        return a;
    }

    private Appearance resolve(TextureKey key) {
        Category c = key.category();
        if (c == Category.COLORMAPS) {
            // Biome colormaps tint grass/leaves; flattening them is the renderer-independent half of tint removal.
            return removeTint(Category.BLOCKS) ? Appearance.solid(0xFFFFFFFF) : Appearance.ORIGINAL;
        }
        CategorySettings s = profile.get(c);
        Rule group = s.ruleFor(key.id());
        TextureKey sheet = group == null ? Layout.sheetOf(key) : null;
        // A group for a full 1.8.9 sheet, such as "particles", covers each tile that no group names.
        if (sheet != null) group = s.ruleFor(sheet.id());
        if (group == null) {
            // Groups win; otherwise two world-wide decisions come before the category's look.
            if (c == Category.BLOCKS && !profile.is(Toggle.FOLIAGE) && Foliage.matches(key.id())) {
                // Invisible plants: zero alpha is skipped by cutout rendering on every version.
                return Appearance.of(Appearance.Mode.HIDDEN);
            }
            if (c == Category.SKY && overridesSky() && !key.id().contains("end_sky")) {
                // A flat sky has no sun, moon or stars; the End's sky texture takes the flat color instead.
                return Appearance.of(Appearance.Mode.HIDDEN);
            }
            if (c == Category.SKY && skyStyle() == SkyStyle.LAYERS) {
                // The layers are drawn by the sky hooks, so the textures only show or hide the sun and moon.
                boolean hide = s.sky().celestial() == SkyDesign.Celestial.HIDE && !key.id().contains("end_sky");
                return hide ? Appearance.of(Appearance.Mode.HIDDEN) : Appearance.ORIGINAL;
            }
        }
        return s.lookOf(group);
    }

    public boolean cloudsHidden() {
        return profile != null && profile.get(Category.CLOUDS).appearance().mode() == Appearance.Mode.HIDDEN;
    }

    public boolean removeTint(Category c) {
        return profile != null && profile.get(c).removeTint();
    }

    /** Whether some bits of items and blocks (snowball hits, crumbs, block breaking) take a look of the particles. */
    public boolean recolorsItemBits() {
        if (profile == null) return false;
        CategorySettings s = profile.get(Category.PARTICLES);
        if (!s.itemBits()) return false;
        if (!s.lookOf(null).isOriginal()) return true;
        for (Rule r : s.rules()) if (!s.lookOf(r).isOriginal()) return true;
        return false;
    }

    /** The looks of players by team color, which {@link Teams#isOn} turns on. */
    public Teams teams() {
        return profile == null ? Teams.OFF : profile.get(Category.PLAYERS).teams();
    }

    public boolean overridesSky() {
        return skyStyle() == SkyStyle.FLAT;
    }

    public SkyStyle skyStyle() {
        if (profile == null) return SkyStyle.VANILLA;
        switch (profile.get(Category.SKY).appearance().mode()) {
            case SOLID: return SkyStyle.FLAT;
            case LAYERS: return SkyStyle.LAYERS;
            default: return SkyStyle.VANILLA;
        }
    }

    public SkyDesign skyDesign() {
        return skyStyle() == SkyStyle.LAYERS ? profile.get(Category.SKY).sky() : null;
    }

    /** Flat sky color as {r, g, b} in 0..1, or null when not overridden. */
    public float[] skyRgb() {
        if (!overridesSky()) return null;
        int c = profile.get(Category.SKY).appearance().color();
        return new float[]{Colors.red(c) / 255f, Colors.green(c) / 255f, Colors.blue(c) / 255f};
    }

    public double gamma(double setting) {
        return profile != null && profile.is(Toggle.FULLBRIGHT) ? FULLBRIGHT_GAMMA : setting;
    }

    /** The state of a switch, which with the mod off is what the game does itself. */
    public boolean shows(Toggle t) {
        return profile == null ? t.defaultOn : profile.is(t);
    }
}

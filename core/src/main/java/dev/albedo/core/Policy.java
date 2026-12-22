package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.OwnSkies;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Rule;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyRender;
import dev.albedo.core.config.Teams;
import dev.albedo.core.config.Toggle;
import dev.albedo.core.sky.SkyScale;
import dev.albedo.core.texture.Foliage;
import dev.albedo.core.texture.Layout;
import dev.albedo.core.texture.TextureKey;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Policy {
    public static final Policy DISABLED = new Policy(null, false, SkyRender.DEFAULT, SkyScale.FULL);

    private final Profile profile; // null when disabled
    private final boolean shaderPack;
    private final SkyRender skyRender;
    private final int skyScale;
    private final ConcurrentHashMap<TextureKey, Appearance> cache = new ConcurrentHashMap<TextureKey, Appearance>();

    private Policy(Profile profile, boolean shaderPack, SkyRender skyRender, int skyScale) {
        this.profile = profile;
        this.shaderPack = shaderPack;
        this.skyRender = skyRender;
        this.skyScale = skyScale;
    }

    public static Policy of(Config config) {
        return of(config, false);
    }

    public static Policy of(Config config, boolean shaderPack) {
        return config.enabled() ? new Policy(config.activeProfile(), shaderPack, config.skyRender(), config.skyScale()) : DISABLED;
    }

    public static Policy of(Profile profile) {
        return of(profile, false);
    }

    public static Policy of(Profile profile, boolean shaderPack) {
        return new Policy(profile, shaderPack, SkyRender.DEFAULT, SkyScale.FULL);
    }

    public enum SkyStyle {
        VANILLA,
        FLAT,
        LAYERS
    }

    public boolean sameTextures(Policy other) {
        if (profile == null || other.profile == null) return profile == other.profile;
        return textureLooks(profile, shaderPack).equals(textureLooks(other.profile, other.shaderPack))
                && profile.is(Toggle.FOLIAGE) == other.profile.is(Toggle.FOLIAGE);
    }

    public boolean sameMeshes(Policy other) {
        return shows(Toggle.SHADING) == other.shows(Toggle.SHADING) && removeTint(Category.BLOCKS) == other.removeTint(Category.BLOCKS)
                && removeTint(Category.FLUIDS) == other.removeTint(Category.FLUIDS);
    }

    // Exclude non-texture settings so editing them does not trigger texture repaints.
    private static Map<Category, CategorySettings> textureLooks(Profile p, boolean shaderPack) {
        Map<Category, CategorySettings> out = new EnumMap<Category, CategorySettings>(Category.class);
        out.putAll(p.configured());
        if (shaderPack) {
            out.remove(Category.SKY);
        } else {
            CategorySettings sky = out.get(Category.SKY);
            if (sky != null) {
                CategorySettings normalized = sky.withSky(sky.sky().texturesOnly()).withOwnSkies(OwnSkies.NONE);
                if (normalized.equals(CategorySettings.UNTOUCHED)) out.remove(Category.SKY);
                else out.put(Category.SKY, normalized);
            }
        }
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
        if (c == Category.OTHER) return Appearance.ORIGINAL;
        if (c == Category.COLORMAPS) {
            // Biome colormaps tint grass/leaves; flattening them is the renderer-independent half of tint removal.
            return removeTint(Category.BLOCKS) ? Appearance.solid(0xFFFFFFFF) : Appearance.ORIGINAL;
        }
        if (c == Category.SKY && shaderPack) {
            // Shader packs own the sky dome, celestials, and atmospheric fog.
            return Appearance.ORIGINAL;
        }
        if (c == Category.BLOCKS && !profile.is(Toggle.FOLIAGE) && Foliage.matches(key.id())) {
            // World toggle takes priority over block groups; zero alpha is skipped by cutout rendering on every version.
            return Appearance.of(Appearance.Mode.HIDDEN);
        }
        CategorySettings s = profile.get(c);
        Rule group = s.ruleFor(key.id());
        if (group == null) {
            // A group for a full 1.8.9 sheet, such as "particles", covers each tile that no group names.
            TextureKey sheet = Layout.sheetOf(key);
            if (sheet != null) group = s.ruleFor(sheet.id());
        }
        if (group != null) return s.lookOf(group);
        if (c == Category.SKY) {
            // Groups win; otherwise the two sky decisions come before the category's look.
            switch (skyStyle()) {
                case FLAT:
                    // A flat sky has no sun, moon or stars; the End's sky texture takes the flat color instead.
                    if (!key.id().contains("end_sky")) return Appearance.of(Appearance.Mode.HIDDEN);
                    break;
                case LAYERS:
                    // The layers are drawn by the sky hooks, so the textures only show or hide the sun and moon.
                    boolean hide = s.sky().celestial() == SkyDesign.Celestial.HIDE && !key.id().contains("end_sky");
                    return hide ? Appearance.of(Appearance.Mode.HIDDEN) : Appearance.ORIGINAL;
                default:
                    break;
            }
        }
        return s.lookOf(null);
    }

    public boolean cloudsHidden() {
        return profile != null && cloudsHidden(profile);
    }

    public static boolean cloudsHidden(Profile profile) {
        return profile.get(Category.CLOUDS).style() == Appearance.Mode.HIDDEN;
    }

    public boolean removeTint(Category c) {
        return profile != null && profile.get(c).removeTint();
    }

    public boolean recolorsItemBits() {
        if (profile == null) return false;
        CategorySettings s = profile.get(Category.PARTICLES);
        if (!s.itemBits()) return false;
        if (!s.lookOf(null).isOriginal()) return true;
        for (Rule r : s.rules()) if (!s.lookOf(r).isOriginal()) return true;
        return false;
    }

    public Teams teams() {
        return profile == null ? Teams.OFF : profile.get(Category.PLAYERS).teams();
    }

    public boolean overridesSky() {
        return skyStyle() == SkyStyle.FLAT;
    }

    public SkyStyle skyStyle() {
        if (profile == null || shaderPack) return SkyStyle.VANILLA;
        switch (profile.get(Category.SKY).style()) {
            case SOLID: return SkyStyle.FLAT;
            case LAYERS: return SkyStyle.LAYERS;
            default: return SkyStyle.VANILLA;
        }
    }

    public SkyDesign skyDesign() {
        return skyStyle() == SkyStyle.LAYERS ? profile.get(Category.SKY).sky() : null;
    }

    public SkyRender skyRender() {
        return skyRender;
    }

    public int skyScale() {
        return skyScale;
    }

    public float[] skyRgb() {
        if (!overridesSky()) return null;
        int c = profile.get(Category.SKY).appearance().color();
        return new float[]{Colors.red(c) / 255f, Colors.green(c) / 255f, Colors.blue(c) / 255f};
    }

    public boolean shows(Toggle t) {
        return profile == null ? t.defaultOn : profile.is(t);
    }
}

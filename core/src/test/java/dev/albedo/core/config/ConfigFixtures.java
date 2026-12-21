package dev.albedo.core.config;

import dev.albedo.core.Category;

import java.util.Collections;

public final class ConfigFixtures {
    private ConfigFixtures() {
    }

    public static Config with(Category category, CategorySettings settings) {
        Config c = Config.defaults().withEnabled(true).withActiveProfile("quake-white");
        return c.withProfile(c.activeProfile().with(category, settings));
    }

    public static CategorySettings layers(SkyDesign sky) {
        return new CategorySettings(Appearance.of(Appearance.Mode.LAYERS), false, false, Collections.<Rule>emptyList(), sky);
    }

    public static Appearance solid(int color, int bevel, int outline, int chroma) {
        return Appearance.solid(color).withEffects(bevel, outline, still(Chroma.of(chroma)));
    }

    public static Chroma still(Chroma c) {
        return c.withSpeed(0);
    }

    public static Appearance recolor(int color, int detail, int keepColors, int keepLight) {
        return new Appearance(Appearance.Mode.RECOLOR, color, Appearance.Alpha.KEEP, detail, keepColors, keepLight);
    }
}

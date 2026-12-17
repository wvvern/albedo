package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;

final class Base {
    private Base() {}

    static <T> T of(Setting<T> s, Profile now) {
        Profile base = Presets.baseOf(now);
        if (base != null && s.id().startsWith("sky.") && !s.id().equals("sky.color")) base = ofSky(now, base);
        return base == null ? null : s.get(base);
    }

    static Profile ofSky(Profile now, Profile base) {
        SkyDesign from = now.get(Category.SKY).style() == Appearance.Mode.LAYERS ? Skies.started(now, base) : null;
        return from == null ? null : ProfileSettings.withSky(base, from);
    }
}

package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;

/** What Reset brings back: the value in the built-in profile that the open one began as. */
final class Base {
    private Base() {}

    /** Null when there is no such value. */
    static <T> T of(Setting<T> s, Profile now) {
        Profile base = Presets.baseOf(now);
        if (base != null && s.id().startsWith("sky.") && !s.id().equals("sky.color")) base = ofSky(now, base);
        return base == null ? null : s.get(base);
    }

    /** The profile that the layers of the sky are compared with, because a ready-made sky brings its own settings; null for none. */
    static Profile ofSky(Profile now, Profile base) {
        SkyDesign from = now.get(Category.SKY).style() == Appearance.Mode.LAYERS ? Skies.started(now, base) : null;
        return from == null ? null : ProfileSettings.withSky(base, from);
    }
}

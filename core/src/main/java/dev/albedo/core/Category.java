package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.FileKey;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public enum Category implements FileKey {
    BLOCKS,
    FLUIDS,
    BLOCK_ENTITIES,
    DECORATIONS,
    COLORMAPS,
    BLOCK_BREAKING,
    ITEMS,
    ENTITIES,
    PLAYERS,
    PARTICLES,
    SKY,
    CLOUDS,
    WEATHER,
    OTHER;

    public List<Appearance.Mode> supportedModes() {
        switch (this) {
            case SKY: return Arrays.asList(Appearance.Mode.ORIGINAL, Appearance.Mode.SOLID, Appearance.Mode.LAYERS);
            case CLOUDS: return Arrays.asList(Appearance.Mode.ORIGINAL, Appearance.Mode.HIDDEN);
            case WEATHER: return Arrays.asList(Appearance.Mode.ORIGINAL, Appearance.Mode.SOLID, Appearance.Mode.HIDDEN);
            default: return Arrays.asList(Appearance.Mode.ORIGINAL, Appearance.Mode.SOLID, Appearance.Mode.RECOLOR,
                    Appearance.Mode.AVERAGE, Appearance.Mode.GRAYSCALE, Appearance.Mode.HIDDEN);
        }
    }

    public boolean hasChroma() {
        return supportedModes().contains(Appearance.Mode.RECOLOR) && this != COLORMAPS && this != ENTITIES && this != PLAYERS;
    }

    public boolean hasBevel() {
        return this == BLOCKS || this == FLUIDS;
    }

    public boolean hasOutline() {
        return hasBevel() || this == ITEMS || this == DECORATIONS;
    }

    public static Category byKey(String key) {
        try {
            return valueOf(key.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.FileKey;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyMask;
import dev.albedo.core.config.SkyTurning;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.config.Transform;

import java.util.Locale;

/** The keys in the language files of what has no setting of its own name: values, layers, and teams. */
public final class Texts {
    private Texts() {}

    /** The word for a value that is one of a few; those of a switch have none. */
    public static String value(Object value) {
        if (value instanceof Boolean) return rainbowOn((Boolean) value);
        if (value instanceof Style) return ((Style) value).text();
        if (value instanceof Appearance.Alpha) return key("see_through", (Enum<?>) value);
        if (value instanceof Teams.Who) return key("who", (Enum<?>) value);
        if (value instanceof SkyDesign.Render) return key("quality", (Enum<?>) value);
        if (value instanceof SkyDesign.Spikes) return key("rays", (Enum<?>) value);
        if (value instanceof SkyDesign.Extent) return key("below", (Enum<?>) value);
        if (value instanceof SkyTurning.Clock) return key("clock", (Enum<?>) value);
        if (value instanceof SkyTurning.Direction) return key("direction", (Enum<?>) value);
        if (value instanceof SkyLayer.Blend) return key("mix", (Enum<?>) value);
        throw new IllegalArgumentException(String.valueOf(value));
    }

    public static String rainbowOn(boolean outlines) { return outlines ? "albedo.rainbow_on.outlines" : "albedo.rainbow_on.everything"; }

    public static String team(TeamColor c) { return "albedo.team." + c.key(); }

    public static String kind(SkyLayer.Kind k) { return key("kind", k); }

    public static String param(SkyLayer.Kind k, SkyLayer.Param p) { return kind(k) + "." + p.key; }

    /** The place of a layer on the sky. */
    public static String axis(Transform.Axis a) { return key("axis", a); }

    /** Where a layer shows, with the name of another layer as the first part. */
    public static String where(SkyMask.Mode m) { return m == SkyMask.Mode.DARK ? "albedo.layer.dark" : "albedo.layer.bright"; }

    public static String readySky(String key) { return "albedo.skies." + key; }

    /** The name of a profile that comes with the mod. */
    public static String builtIn(String profile) { return "albedo.built_in." + profile; }

    public static String place(Category c) { return Places.text(c); }

    private static String key(String group, Enum<?> value) {
        String name = value instanceof FileKey ? ((FileKey) value).key() : value.name().toLowerCase(Locale.ROOT);
        return "albedo." + group + "." + name;
    }
}

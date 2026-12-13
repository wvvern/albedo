// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import java.util.Arrays;
import java.util.List;

/** A theme that the player can pick. One more line in ALL is one more theme. */
public final class Preset {
    public static final List<Preset> ALL = Arrays.asList(
        new Preset("Default", 0x121519, 0x4D8EFF),
        new Preset("Black", 0x000000, 0x4D8EFF),
        new Preset("Gray", 0x1C1C1C, 0xC8C8C8),
        new Preset("Brown", 0x1C1713, 0xE0A050),
        new Preset("Light", 0xF2F4F7, 0x1F5FCC));

    /** Also what the file says, so it never changes. */
    public final String name;
    /** As 0xRRGGBB. */
    final int ground, accent;

    private Preset(String name, int ground, int accent) {
        this.name = name;
        this.ground = ground;
        this.accent = accent;
    }

    /** The first one for a name that this version does not know. */
    public static Preset of(String name) {
        for (Preset each : ALL) if (each.name.equals(name)) return each;
        return ALL.get(0);
    }
}

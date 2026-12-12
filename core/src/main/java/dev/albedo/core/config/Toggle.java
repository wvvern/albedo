package dev.albedo.core.config;

/** World-wide on/off switches of a profile, where the default of each is what the game does without the mod. */
public enum Toggle {
    /** Light everything as if at noon, which the game reads each frame. */
    FULLBRIGHT("fullbright", false),
    /** Smooth lighting (ambient occlusion) and darker block sides, which are stored in chunk meshes. */
    SHADING("shading", true),
    /** Grass, flowers, ferns, vines and other small plants, hidden through their textures. */
    FOLIAGE("foliage", true),
    /** The round shadows under mobs and players, which the game reads each frame. */
    SHADOWS("shadows", true),
    /** The armor and elytra that players wear and everything in their head slot, which the game reads each frame. */
    ARMOR("armor", true),
    /** The capes that players wear, which the game reads each frame. */
    CAPE("cape", true),
    /** The names above players with the score below them, which the game reads each frame. */
    NAME_TAGS("nameTags", true),
    /** The title and subtitle of a server, which the game reads each frame, as all the text below. */
    TITLES("titles", true),
    /** The message line above the hotbar, without the name of the held item. */
    ACTION_BAR("actionBar", true),
    /** The boss bars at the top of the screen. */
    BOSS_BARS("bossBars", true),
    /** The scoreboard at the right edge of the screen. */
    SCOREBOARD("scoreboard", true);

    public final String key;
    public final boolean defaultOn;

    Toggle(String key, boolean defaultOn) {
        this.key = key;
        this.defaultOn = defaultOn;
    }

    public static Toggle byKey(String key) {
        for (Toggle t : values()) if (t.key.equals(key)) return t;
        return null;
    }
}

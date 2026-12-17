package dev.albedo.core.config;

public enum Toggle {
    FULLBRIGHT("fullbright", false),
    SHADING("shading", true),
    FOLIAGE("foliage", true),
    SHADOWS("shadows", true),
    ARMOR("armor", true),
    CAPE("cape", true),
    NAME_TAGS("nameTags", true),
    TITLES("titles", true),
    ACTION_BAR("actionBar", true),
    BOSS_BARS("bossBars", true),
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

package dev.albedo.core.config;

public enum SkyRender implements FileKey {
    FAST,
    FAST_8K,
    SHARP;

    public static final SkyRender DEFAULT = FAST_8K;
}

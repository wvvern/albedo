package dev.albedo.core.config;

import java.util.Locale;

public interface FileKey {
    String name();

    default String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}

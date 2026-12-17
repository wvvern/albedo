package dev.albedo.core.config;

import java.util.UUID;

public enum TeamColor implements FileKey {
    RED('c', 0xFFFF5555), BLUE('9', 0xFF5555FF), GREEN('a', 0xFF55FF55), YELLOW('e', 0xFFFFFF55),
    AQUA('b', 0xFF55FFFF), WHITE('f', 0xFFFFFFFF), LIGHT_PURPLE('d', 0xFFFF55FF), GRAY('7', 0xFFAAAAAA),
    GOLD('6', 0xFFFFAA00), DARK_RED('4', 0xFFAA0000), DARK_BLUE('1', 0xFF0000AA), DARK_GREEN('2', 0xFF00AA00),
    DARK_AQUA('3', 0xFF00AAAA), DARK_PURPLE('5', 0xFFAA00AA), DARK_GRAY('8', 0xFF555555), BLACK('0', 0xFF000000);

    private static final char FORMAT = '\u00A7', RESET = 'r';
    private static final int NPC_UUID_VERSION = 2;

    private final char code;
    public final int argb;

    TeamColor(char code, int argb) {
        this.code = code;
        this.argb = argb;
    }

    public static TeamColor of(UUID player, TeamColor field, TeamColor prefix) {
        if (player.version() == NPC_UUID_VERSION) return null;
        return field != null ? field : prefix;
    }

    public static TeamColor ofRgb(int rgb) {
        for (TeamColor c : values()) if (((c.argb ^ rgb) & 0xFFFFFF) == 0) return c;
        return null;
    }

    public static TeamColor after(TeamColor color, String text) {
        TeamColor out = color;
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) != FORMAT) continue;
            char code = Character.toLowerCase(text.charAt(++i));
            if (code == RESET) out = null;
            for (TeamColor c : values()) if (c.code == code) out = c;
        }
        return out;
    }
}

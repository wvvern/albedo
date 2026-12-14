package dev.albedo.core.menu;

import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.Toggle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BaseTest {
    private static final Profile WHITE = Presets.all().get("quake-white").renamed("mine"), HOUR = Presets.all().get("blue-hour").renamed("mine");

    @SuppressWarnings("unchecked")
    private static <T> Setting<T> setting(String id) { return (Setting<T>) ProfileSettings.byId(id); }

    private static <T> void goesBack(String id, Profile p, T value) {
        Setting<T> s = setting(id);
        assertEquals(s.get(p), Base.of(s, s.with(p, value)), id);
    }

    @Test
    void aSettingGoesBackToTheBuiltInProfile() {
        goesBack("blocks.outline", WHITE, 30);
        goesBack("world." + Toggle.SCOREBOARD.key, WHITE, false);
        goesBack("teams.red.color", WHITE, 0xFF123456);
        goesBack("sky.color", WHITE, 0xFF123456);
        goesBack("sky.turning", HOUR, true);
    }

    @Test
    void theSettingsOfAReadySkyGoBackToThoseThatItCameWith() {
        Profile p = WHITE;
        for (Skies.Choice c : Skies.of(WHITE)) if ("nebula".equals(c.name())) p = Skies.choose(WHITE, c);
        goesBack("sky.speed", p, 3.0);
    }

    @Test
    void aSkyWithoutLayersHasNoSettingsToGoBackTo() { assertNull(Base.of(setting("sky.speed"), WHITE)); }
}

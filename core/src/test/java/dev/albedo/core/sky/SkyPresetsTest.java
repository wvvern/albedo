package dev.albedo.core.sky;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.SkyDesign;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyPresetsTest {
    @Test
    void eachPresetHasItsOwnKeyAndADesign() {
        Set<String> keys = new HashSet<String>();
        for (SkyPresets.Preset p : SkyPresets.all()) {
            // The key is part of a texture id and one word of a harness command.
            assertTrue(p.key().matches("[a-z0-9]+"), p.key());
            assertTrue(keys.add(p.key()), "two presets with the key " + p.key());
            assertTrue(p.facing() >= 0 && p.facing() < 360, p.key());
            assertFalse(p.design().layers().isEmpty(), p.key());
            assertSame(p.design(), SkyPresets.byName(" " + p.key().toUpperCase(Locale.ROOT) + " "), "the key finds the preset in any case");
        }
        assertNull(SkyPresets.byName("none"));
    }

    @Test
    void eachReadyMadeSkyAndThatOfEachBuiltInProfileIsTheSameAtEachTimeAndInRain() {
        Map<String, SkyDesign> skies = new LinkedHashMap<String, SkyDesign>();
        for (SkyPresets.Preset p : SkyPresets.all()) skies.put(p.key(), p.design());
        for (Profile p : Presets.all().values()) {
            CategorySettings sky = p.get(Category.SKY);
            if (sky.style() == Appearance.Mode.LAYERS) skies.put(p.name(), sky.sky());
        }
        for (Map.Entry<String, SkyDesign> e : skies.entrySet()) {
            for (int time = 0; time < 24000; time += 1000) {
                assertEquals(1f, SkyLight.of(e.getValue(), time, 0, 0), e.getKey());
                assertEquals(1f, SkyLight.of(e.getValue(), time, 1, 1), e.getKey() + " in a thunderstorm");
            }
            assertEquals(SkyDesign.Celestial.HIDE, e.getValue().celestial(), e.getKey() + " has no sun, moon or stars of the game");
        }
    }
}

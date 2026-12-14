package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Json;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.SkyDesign;
import dev.albedo.core.config.SkyLayer;
import dev.albedo.core.config.SkyMask;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Transform;
import dev.albedo.core.sky.SkyPresets;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Map;
import java.util.Scanner;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextsTest {
    @SuppressWarnings("unchecked")
    private static Map<String, Object> texts() {
        InputStream in = TextsTest.class.getResourceAsStream("/assets/albedo/lang/en_us.json");
        return (Map<String, Object>) Json.parse(new Scanner(in, "UTF-8").useDelimiter("\\A").next());
    }

    private final Map<String, Object> texts = texts();

    private void has(String key) { assertTrue(texts.containsKey(key) || key.startsWith("albedo.ui."), key); }

    private static boolean isSwitch(Object v) { return v instanceof SkyDesign.Celestial || v instanceof SkyDesign.Light; }

    @Test
    void everySettingAndEveryValueHasAText() {
        for (Setting<?> s : ProfileSettings.all()) {
            has(s.text());
            Object v = s.get(Presets.all().get("blue-hour"));
            if (v instanceof Integer || v instanceof Boolean || v instanceof Style || isSwitch(v)) continue;
            for (Object o : v.getClass().getEnumConstants()) has(Texts.value(o));
        }
        has(Texts.rainbowOn(true));
        has(Texts.rainbowOn(false));
        for (LookSetting<?> s : LookSetting.ALL) has(s.text());
        for (Style s : Style.values()) has(s.text());
        for (Appearance.Alpha a : Appearance.Alpha.values()) has(Texts.value(a));
        for (Category c : Places.ALL) has(Texts.place(c));
        for (TeamColor c : TeamColor.values()) has(Texts.team(c));
        for (String profile : Presets.all().keySet()) has(Texts.builtIn(profile));
    }

    @Test
    void aCopyThatTheModMadeHasTheNameOfItsProfile() {
        assertEquals("Blue Hour", AlbedoMenu.profile("blue-hour").get());
        assertEquals("My Blue Hour", AlbedoMenu.profile("blue-hour-custom").get());
        assertEquals("My Blue Hour 2", AlbedoMenu.profile("blue-hour-custom-2").get());
        assertEquals("my-custom", AlbedoMenu.profile("my-custom").get(), "a name that the player typed");
    }

    @Test
    void everyPartOfASkyHasAText() {
        for (SkyPresets.Preset p : SkyPresets.all()) has(Texts.readySky(p.key()));
        for (SkyLayer.Kind k : SkyLayer.Kind.values()) {
            has(Texts.kind(k));
            for (SkyLayer.Param p : k.params()) if (p != SkyLayer.Param.SEED) has(Texts.param(k, p));
        }
        for (SkyLayer.Blend b : SkyLayer.Blend.values()) has(Texts.value(b));
        for (SkyMask.Mode m : SkyMask.Mode.values()) has(Texts.where(m));
        for (Transform.Axis a : Transform.Axis.values()) has(Texts.axis(a));
    }

    @Test
    void theFileIsInOrderAndHasNoEmptyText() {
        assertEquals(new ArrayList<String>(new TreeSet<String>(texts.keySet())), new ArrayList<String>(texts.keySet()));
        texts.forEach((key, text) -> {
            assertTrue(key.startsWith("albedo."), key);
            assertTrue(text instanceof String && !((String) text).trim().isEmpty(), key);
        });
    }
}

package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.Json;
import dev.albedo.core.config.Presets;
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

    private void has(String key) { assertTrue(texts.containsKey(key) || key.startsWith("settingsui."), key); }

    @Test
    void everySettingAndEveryValueHasAText() {
        for (Setting<?> s : ProfileSettings.all()) {
            has(s.text());
            Object v = s.get(Presets.all().get("blue-hour"));
            if (v instanceof Integer || v instanceof Style) continue;
            if (v instanceof Boolean) {
                has(Texts.value(s, true));
                has(Texts.value(s, false));
            } else {
                for (Object o : v.getClass().getEnumConstants()) has(Texts.value(s, o));
            }
        }
        for (LookSetting<?> s : LookSetting.ALL) has(s.text());
        for (Style s : Style.values()) has(s.text());
        for (Appearance.Alpha a : Appearance.Alpha.values()) has(Texts.value(a));
        for (Category c : Places.ALL) has(Texts.place(c));
        for (TeamColor c : TeamColor.values()) has(Texts.team(c));
    }

    @Test
    void everyPartOfASkyHasAText() {
        for (SkyPresets.Preset p : SkyPresets.all()) has(Texts.readySky(p.key()));
        for (SkyLayer.Kind k : SkyLayer.Kind.values()) {
            has(Texts.kind(k));
            for (SkyLayer.Param p : k.params()) if (p != SkyLayer.Param.SEED) has(Texts.param(k, p));
        }
        for (SkyLayer.Blend b : SkyLayer.Blend.values()) has(Texts.value(b));
        for (SkyLayer.Output o : SkyLayer.Output.values()) has(Texts.value(o));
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

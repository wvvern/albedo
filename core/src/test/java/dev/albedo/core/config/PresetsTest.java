package dev.albedo.core.config;

import dev.albedo.core.Category;
import dev.albedo.core.ModFiles;
import dev.albedo.core.sky.SkyPresets;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PresetsTest {
    @Test
    void aThemeFileIsWhatAnExportOfTheThemeWrites() throws IOException {
        for (String name : Presets.THEMES) {
            assertEquals(ModFiles.read("profiles/" + name + ".json").trim(),
                    ConfigCodec.encodeProfileFile(Presets.all().get(name)).trim());
        }
    }

    @Test
    void ripeWheatHasItsOwnLookUnderTheOldAndTheNewNameOfItsTexture() {
        for (String name : new String[]{"blue-hour", "woodblock"}) {
            for (String id : new String[]{"wheat_stage_7", "wheat_stage7"}) {
                assertEquals("Ripe wheat", Presets.all().get(name).get(Category.BLOCKS).ruleFor(id).name(), name + " " + id);
            }
        }
    }

    @Test
    void theBaseOfACopyComesFromItsNoteOrFromTheNameThatAnOlderVersionGave() {
        Profile white = Presets.all().get("quake-white");
        assertEquals(white, Presets.baseOf(white.renamed("mine")));
        Profile old = new Profile("quake-white-custom", white.configured(), Profile.defaultToggles());
        assertEquals(white, Presets.baseOf(old));
        assertEquals(white, Presets.baseOf(old.renamed("quake-white-custom-2")));
        assertEquals(null, Presets.baseOf(old.renamed("quake-white-customs")));
        assertEquals(null, Presets.baseOf(old.renamed("mine")));
        assertEquals(null, Presets.baseOf(old.renamed("mine").withBase("gone")));
        assertEquals(Presets.all().get("pastel"), Presets.baseOf(old.withBase("pastel")), "the note counts more than the name");
    }

    @Test
    void theTotalityThemeHasTheReadyMadeSkyOfTheSameName() {
        assertEquals(SkyPresets.TOTALITY, Presets.all().get("totality").get(Category.SKY).sky());
    }

    @Test
    void whichBuiltInProfilesAreAlwaysBright() {
        Set<String> bright = new TreeSet<>();
        for (Profile p : Presets.all().values()) if (p.is(Toggle.FULLBRIGHT)) bright.add(p.name());
        assertEquals(new TreeSet<>(Arrays.asList("bedwars", "pastel", "prismatic", "quake-black", "quake-white")), bright);
    }

    @Test
    void aSavedCopyDoesNotTakeItsSwitchesFromItsBase() {
        for (String base : Presets.all().keySet()) {
            for (boolean on : new boolean[]{true, false}) {
                Profile saved = ConfigCodec.decode("{\"activeProfile\": \"mine\", \"profiles\": {\"mine\": {\"base\": \"" + base + "\""
                        + (on ? ", \"fullbright\": true" : "") + "}}}").activeProfile();
                assertEquals(on, saved.is(Toggle.FULLBRIGHT), base);
                assertEquals(base, saved.base());
            }
        }
    }
}

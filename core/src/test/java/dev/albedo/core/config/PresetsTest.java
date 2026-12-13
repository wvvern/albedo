package dev.albedo.core.config;

import dev.albedo.core.ModFiles;
import org.junit.jupiter.api.Test;

import java.io.IOException;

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
}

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
}

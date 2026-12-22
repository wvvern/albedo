package dev.albedo.core;

import dev.albedo.core.config.Config;
import dev.albedo.core.config.ConfigCodec;
import dev.albedo.core.config.Profile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A profile from another player must not hang the game or write its own lines into the log. */
class SharedProfileTest {
    @TempDir
    File dir;

    private static String profile(String name, String body) {
        return "{\"albedoProfile\": 1, \"name\": \"" + name + "\", \"profile\": " + body + "}";
    }

    private static String repeat(String part, int count) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < count; i++) out.append(part);
        return out.toString();
    }

    @Test
    void theLogGetsNoLookupsAndNoLinesOfTheProfile() {
        FakePlatform platform = new FakePlatform(dir);
        StringBuilder body = new StringBuilder("{\"a\\nb\": 1");
        for (int i = 0; i < 50; i++) body.append(", \"key").append(i).append("\": 1");
        Set<String> problems = new LinkedHashSet<String>();
        ConfigCodec.decodeProfileFile(profile("x", body + "}"), problems::add);
        new ConfigFile(platform).warnNotUnderstood("the imported profile", problems);
        String warning = platform.warnings.get(0);
        assertEquals(22, warning.split("\n").length, warning);
        assertTrue(warning.contains("'a b'") && warning.endsWith("and 31 more"), warning);
        assertEquals("$ {jndi:x} $$ {a}", LogText.plain("${jndi:x} $${a}"));
    }

    @Test
    void anImportedNameIsShortAndPlain() {
        Profile p = ConfigCodec.decodeProfileFile(profile("My\\u001bname" + repeat("-copy", 100), "{}"));
        assertEquals(Config.MOST_NAME, p.name().length());
        assertTrue(p.name().startsWith("my-name-copy"), p.name());
    }

    @Test
    void anImportHasLimits() {
        String[] tooMuch = {"{\"blocks\": {\"groups\": [" + repeat("{\"match\": \"a\"},", 3000) + "{}]}}",
            "{\"fog\": " + repeat("1", 1000000) + "}",
            "{\"blocks\": {\"groups\": [{\"match\": \"/" + repeat("(", 20000) + repeat(")", 20000) + "/\"}]}}"};
        for (String body : tooMuch) {
            assertThrows(IllegalArgumentException.class, () -> ConfigCodec.decodeProfileFile(profile("x", body), problem -> {}));
        }
    }
}

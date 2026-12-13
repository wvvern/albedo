// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.theme;

import dev.albedo.settingsui.internal.text.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The look of the menu, in one file for all mods of the family. Copies of every version read and write it, so the names and the meaning of
 * its setting never change, and what a copy does not know stays in the file.
 */
public final class Looks {
    private static final String THEME = "theme";

    private final Path file;
    private final Consumer<String> warn;
    private Theme theme = Theme.ALL.get(0);
    // A theme that cannot be saved counts until the game ends.
    private boolean broken, saved = true;

    public Looks(Path file, Consumer<String> warn) {
        this.file = file;
        this.warn = warn;
        reload();
    }

    public Theme now() { return theme; }

    public void show(Theme next) { theme = next; }

    /** Another mod, another game or the player can have changed the file. */
    public void reload() {
        if (!saved) return;
        Map<String, String> values = read();
        if (!broken) theme = themeOf(values);
    }

    /** Returns false when it could not be saved. */
    public boolean keep() {
        try {
            Map<String, String> values = read();
            if (broken) Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            if (themeOf(values) != theme) values.put(THEME, JsonObject.quote(theme.name));
            write(JsonObject.write(values));
            broken = false;
            saved = true;
        } catch (IOException | SecurityException failed) {
            if (saved) warn.accept("Cannot save " + file + ": " + failed);
            saved = false;
        }
        return saved;
    }

    private void write(String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.write(part, text.getBytes(StandardCharsets.UTF_8));
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Empty without a file, or with one that is broken. */
    private Map<String, String> read() {
        boolean wasBroken = broken;
        broken = false;
        try {
            return JsonObject.read(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        } catch (NoSuchFileException missing) {
            return new LinkedHashMap<>();
        } catch (IOException | IllegalArgumentException | SecurityException problem) {
            broken = true;
            if (!wasBroken) warn.accept("Cannot read " + file + ": " + problem);
            return new LinkedHashMap<>();
        }
    }

    private static Theme themeOf(Map<String, String> values) { return Theme.of(JsonObject.string(values.get(THEME))); }
}

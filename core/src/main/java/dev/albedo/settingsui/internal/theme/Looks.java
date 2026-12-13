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
 * its three settings never change, and what a copy does not know stays in the file.
 */
public final class Looks {
    private static final String THEME = "theme", SCALE = "scale", OPACITY = "opacity";

    private final Path file;
    private final Consumer<String> warn;
    private Look look = Look.DEFAULT;
    private Theme theme = new Theme(look);
    // A look that cannot be saved counts until the game ends.
    private boolean broken, saved = true;

    public Looks(Path file, Consumer<String> warn) {
        this.file = file;
        this.warn = warn;
        reload();
    }

    public Look now() { return look; }

    public void show(Look next) { look = next; }

    public Theme theme() {
        if (!theme.look.equals(look)) theme = new Theme(look);
        return theme;
    }

    /** Another mod, another game or the player can have changed the file. */
    public void reload() {
        if (!saved) return;
        Map<String, String> values = read();
        if (!broken) look = lookOf(values);
    }

    /** Returns false when it could not be saved. */
    public boolean keep() {
        try {
            Map<String, String> values = read();
            if (broken) Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            Look known = lookOf(values), usual = Look.DEFAULT;
            if (!known.theme.equals(look.theme)) put(values, THEME, look.theme.equals(usual.theme) ? null : JsonObject.quote(look.theme));
            if (known.scale != look.scale) put(values, SCALE, look.scale == usual.scale ? null : String.valueOf(look.scale));
            if (known.opacity != look.opacity) put(values, OPACITY, look.opacity == usual.opacity ? null : String.valueOf(look.opacity));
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

    private static void put(Map<String, String> values, String key, String value) {
        if (value == null) values.remove(key);
        else values.put(key, value);
    }

    private static Look lookOf(Map<String, String> values) {
        Look usual = Look.DEFAULT;
        String theme = JsonObject.string(values.get(THEME));
        return new Look(theme == null ? usual.theme : theme, number(values.get(SCALE), usual.scale, 0, Integer.MAX_VALUE),
            number(values.get(OPACITY), usual.opacity, Look.MIN_OPACITY, Look.MAX_OPACITY));
    }

    private static int number(String value, int usual, int min, int max) {
        if (value == null) return usual;
        try {
            return (int) Math.round(Math.max(min, Math.min(max, Double.parseDouble(value))));
        } catch (NumberFormatException notANumber) {
            return usual;
        }
    }
}

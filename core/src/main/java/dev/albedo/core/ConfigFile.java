package dev.albedo.core;

import dev.albedo.core.config.Config;
import dev.albedo.core.config.ConfigCodec;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** The config file in {@code <config dir>/albedo/config.json} and the profile files beside it. */
final class ConfigFile {
    private final Platform platform;
    private final File dir;
    private final File file;
    /** The time stamp of the file at the last read or write. */
    private long lastModified;
    /** Whether the file did not load at the last read, so that a save must not lose what the player can still repair. */
    private boolean broken;
    /** Whether the file is from a newer version of the mod and has no backup. */
    private boolean backUp;
    private int format;
    private Set<String> problems = Collections.emptySet();

    ConfigFile(Platform platform) {
        this.platform = platform;
        this.dir = new File(platform.configDir(), Albedo.MOD_ID);
        this.file = new File(dir, "config.json");
    }

    /** The config in the file, or the defaults, which go into a missing file. */
    Config loadOrCreate() {
        if (!file.isFile()) {
            Config defaults = Config.defaults();
            save(defaults);
            return defaults;
        }
        try {
            return load();
        } catch (IOException | RuntimeException e) {
            warnInvalid(e);
            return Config.defaults();
        }
    }

    /** Reads the file; the time stamp moves also for an invalid file, so only the next change on disk reads it again. */
    Config load() throws IOException {
        lastModified = file.lastModified();
        broken = true;
        backUp = false;
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        Set<String> found = new LinkedHashSet<String>();
        Config config = ConfigCodec.decode(text, found::add);
        broken = false;
        // A newer version wrote the file, unless it is what a save of this one left, which then needs no second backup.
        backUp = config.format() > 1 && !(aside(newer(config.format()), 1).exists() && ConfigCodec.encode(config).equals(text));
        format = config.format();
        Set<String> more = new LinkedHashSet<String>(found);
        more.removeAll(problems);
        problems = found;
        warnNotUnderstood(file.toString(), more);
        return config;
    }

    /** The number of settings in the file at the last {@link #load} that this version does not understand. */
    int problems() {
        return problems.size();
    }

    void warnNotUnderstood(String source, Set<String> settings) {
        if (settings.isEmpty()) return;
        platform.warn("This version does not understand these settings in " + source + ". They have no effect and are kept:\n  "
                + String.join("\n  ", settings), null);
    }

    /** Whether a program other than this one wrote the file since the last read or write. */
    boolean changedOnDisk() {
        return file.lastModified() != lastModified;
    }

    void warnInvalid(Exception e) {
        platform.warn("Config file " + file + " is not valid. The previous settings stay.", e);
    }

    /** Writes the file after a copy of one that does not load or is from a newer version, or not at all without that copy; returns whether it did. */
    boolean save(Config config) {
        try {
            if (changedOnDisk()) check();
            // An empty file holds nothing to lose.
            if (broken && file.length() > 0) setAside("invalid");
            else if (backUp) setAside(newer(format));
            broken = backUp = false;
            dir.mkdirs();
            write(ConfigCodec.encode(config).getBytes(StandardCharsets.UTF_8));
            lastModified = file.lastModified();
            return true;
        } catch (IOException e) {
            platform.warn("Cannot save " + file, e);
            return false;
        }
    }

    /** Looks at a file that changed after the last read, whose settings the next tick loads if the save does not replace it. */
    private void check() {
        long seen = lastModified;
        try {
            load();
        } catch (IOException | RuntimeException e) {
            // The save sets it aside.
        }
        lastModified = seen;
    }

    /** Copies the file to {@code config.<kind>.json}, or with a number, because this version writes only what it understands and keeps. */
    private void setAside(String kind) throws IOException {
        int n = 1;
        while (aside(kind, n).exists()) n++;
        File copy = aside(kind, n);
        try {
            Files.copy(file.toPath(), copy.toPath());
        } catch (IOException e) {
            Files.deleteIfExists(copy.toPath());
            throw new IOException("the old file cannot be copied to " + copy, e);
        }
        platform.warn("The old config file was " + (broken ? "not valid" : "from a newer version") + ". A copy is in " + copy + ".", null);
    }

    private File aside(String kind, int n) {
        return new File(dir, "config." + kind + (n == 1 ? "" : "-" + n) + ".json");
    }

    private static String newer(int format) {
        return "format-" + format;
    }

    /** A config.json that is a symbolic link stays one, and the file that it names changes, or is made. */
    private void write(byte[] json) throws IOException {
        if (!file.exists()) {
            Files.write(file.toPath(), json);
            return;
        }
        // A crash or a full disk during the write leaves the old file whole.
        Path target = file.toPath().toRealPath(), temp = target.resolveSibling("config.json.tmp");
        try {
            Files.write(temp, json);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (FileSystemException e) { // a folder that takes no new file, or a file that is a mount point, but not a full disk
            Files.write(target, json);
            Files.deleteIfExists(temp);
        }
    }

    /** Writes the text of a profile file to {@code profiles/<name>.json}. */
    File exportProfile(String name, String json) throws IOException {
        File out = new File(new File(dir, "profiles"), name.replaceAll("[^A-Za-z0-9_.-]", "_") + ".json");
        Files.createDirectories(out.getParentFile().toPath());
        Files.write(out.toPath(), json.getBytes(StandardCharsets.UTF_8));
        return out;
    }
}

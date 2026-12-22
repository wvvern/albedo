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

final class ConfigFile {
    private static final int MOST_LINES = 20;

    private final Platform platform;
    private final File dir;
    private final File file;
    private long lastModified;
    private boolean broken;
    private boolean backUp;
    private int format;
    private Set<String> problems = Collections.emptySet();

    ConfigFile(Platform platform) {
        this.platform = platform;
        this.dir = new File(platform.configDir(), Albedo.MOD_ID);
        this.file = new File(dir, "config.json");
    }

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

    int problems() {
        return problems.size();
    }

    void warnNotUnderstood(String source, Set<String> settings) {
        if (settings.isEmpty()) return;
        StringBuilder text = new StringBuilder("Unrecognized settings in " + source + " (ignored and preserved):");
        settings.stream().limit(MOST_LINES).forEach(setting -> text.append("\n  ").append(LogText.line(setting)));
        if (settings.size() > MOST_LINES) text.append("\n  and ").append(settings.size() - MOST_LINES).append(" more");
        platform.warn(text.toString(), null);
    }

    boolean changedOnDisk() {
        return file.lastModified() != lastModified;
    }

    void warnInvalid(Exception e) {
        platform.warn("Invalid config file " + file + "; keeping previous settings.", e);
    }

    boolean save(Config config) {
        try {
            if (changedOnDisk()) check();
            if (broken && file.length() > 0) setAside("invalid");
            else if (backUp) setAside(newer(format));
            broken = backUp = false;
            dir.mkdirs();
            write(ConfigCodec.encode(config).getBytes(StandardCharsets.UTF_8));
            lastModified = file.lastModified();
            return true;
        } catch (IOException e) {
            platform.warn("Failed to save " + file, e);
            return false;
        }
    }

    private void check() {
        long seen = lastModified;
        try {
            load();
        } catch (IOException | RuntimeException e) {
            // The save sets it aside.
        }
        lastModified = seen;
    }

    private void setAside(String kind) throws IOException {
        int n = 1;
        while (aside(kind, n).exists()) n++;
        File copy = aside(kind, n);
        try {
            Files.copy(file.toPath(), copy.toPath());
        } catch (IOException e) {
            Files.deleteIfExists(copy.toPath());
            throw new IOException("could not back up config to " + copy, e);
        }
        platform.warn("Backed up " + (broken ? "invalid" : "newer-version") + " config to " + copy + ".", null);
    }

    private File aside(String kind, int n) {
        return new File(dir, "config." + kind + (n == 1 ? "" : "-" + n) + ".json");
    }

    private static String newer(int format) {
        return "format-" + format;
    }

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

    File exportProfile(String name, String json) throws IOException {
        File out = new File(new File(dir, "profiles"), name.replaceAll("[^A-Za-z0-9_.-]", "_") + ".json");
        Files.createDirectories(out.getParentFile().toPath());
        Files.write(out.toPath(), json.getBytes(StandardCharsets.UTF_8));
        return out;
    }
}

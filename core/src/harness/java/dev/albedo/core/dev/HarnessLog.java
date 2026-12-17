package dev.albedo.core.dev;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

public final class HarnessLog {
    public static final String FAIL_PREFIX = "! ";

    private static volatile File logFile;

    private HarnessLog() {}

    static void open(File dir) {
        logFile = new File(dir, "log.txt");
    }

    public static void log(String message) {
        File f = logFile;
        if (f != null) write(f, message + System.getProperty("line.separator"), true);
    }

    public static void fail(String message) {
        log(FAIL_PREFIX + message);
    }

    static synchronized void write(File f, String text, boolean append) {
        try {
            Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
                    append ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException ignored) {
            // Logging must never break the game.
        }
    }
}

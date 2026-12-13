package dev.albedo.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** The text files in {@code assets/albedo/} of the jar. A Fabric game without Fabric API does not load them as assets. */
public final class ModFiles {
    private ModFiles() {}

    public static String read(String path) throws IOException {
        try (InputStream in = ModFiles.class.getResourceAsStream("/assets/albedo/" + path)) {
            if (in == null) throw new IOException("no file " + path);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0;) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}

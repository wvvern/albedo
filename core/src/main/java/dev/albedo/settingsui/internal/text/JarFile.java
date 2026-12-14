// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.text;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** A file in the jar of a mod. */
public final class JarFile {
    private static final int BUFFER = 8192;

    private JarFile() {}

    /** of: a class from the same jar. path: from the top of the jar, with a slash before it. Null when there is no such file. */
    public static byte[] read(Class<?> of, String path) throws IOException {
        try (InputStream in = of.getResourceAsStream(path)) {
            if (in == null) return null;
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[BUFFER];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) bytes.write(buffer, 0, n);
            return bytes.toByteArray();
        }
    }
}

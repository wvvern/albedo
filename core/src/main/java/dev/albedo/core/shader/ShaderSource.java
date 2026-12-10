package dev.albedo.core.shader;

import dev.albedo.core.Albedo;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The text of the shaders from the jar of the mod with their includes in them, which the adapters give to the GPU
 * themselves, because a Fabric game without Fabric API does not load the assets of a mod.
 */
public final class ShaderSource {
    public interface Includes {
        String read(String id) throws IOException;
    }

    public enum Dialect {
        BLOCKS_330("#version 330\n#define ALBEDO_TRANSFORM_BLOCKS\n"),
        BLOCKS_330_REVERSED("#version 330\n#define ALBEDO_TRANSFORM_BLOCKS\n#define ALBEDO_REVERSED_DEPTH\n"),
        BLOCKS_330_REVERSED_ZERO_TO_ONE(
                "#version 330\n#define ALBEDO_TRANSFORM_BLOCKS\n#define ALBEDO_REVERSED_DEPTH\n#define ALBEDO_DEPTH_ZERO_TO_ONE\n"),
        UNIFORMS_150("#version 150\n#define ALBEDO_PLAIN_UNIFORMS\n"),
        FIXED_130("#version 130\n#define ALBEDO_PLAIN_UNIFORMS\n#define ALBEDO_FIXED_FUNCTION\n"),
        FIXED_120_EXT("#version 120\n#extension GL_EXT_gpu_shader4 : require\n#define uint unsigned int\n"
                + "#define ALBEDO_PLAIN_UNIFORMS\n#define ALBEDO_FIXED_FUNCTION\n"),
        FIXED_120("#version 120\n#define ALBEDO_PLAIN_UNIFORMS\n#define ALBEDO_FIXED_FUNCTION\n");

        public static final String NO_SHARP_DIALECT = "The GPU has no OpenGL 3.0 or EXT_gpu_shader4, so the sky draws from the baked image";

        private final String header;

        Dialect(String header) {
            this.header = header;
        }

        public String header() { return header; }

        public static Dialect sharp(boolean gl30, boolean gpuShader4, boolean textureFloat, boolean halfFloatPixel) {
            if (gl30) return FIXED_130;
            if (gpuShader4 && textureFloat && halfFloatPixel) return FIXED_120_EXT;
            return null;
        }

        public static Dialect chroma(boolean gl30) {
            return gl30 ? FIXED_130 : FIXED_120;
        }
    }

    public static final String CHROMA = "core/chroma_classic";
    public static final String CHROMA_COPY = "core/chroma_copy_classic";

    private static final String FOLDER = "/assets/albedo/shaders/";
    private static final Pattern INCLUDE = Pattern.compile("\\s*#\\s*include\\s*[<\"]([^>\"]+)[>\"].*");
    private static final int MAX_INCLUDE_DEPTH = 10;

    private ShaderSource() {}

    public static String read(String path) throws IOException {
        try (InputStream in = ShaderSource.class.getResourceAsStream(FOLDER + path)) {
            if (in == null) throw new IOException("no file " + path);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0;) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static String classic(String name, boolean vertex, Dialect dialect, Includes includes) throws IOException {
        return dialect.header() + inline(read(name + (vertex ? ".vsh" : ".fsh")), includes);
    }

    public static String classic(String name, boolean vertex, Dialect dialect) throws IOException {
        return classic(name, vertex, dialect, ShaderSource::readInclude);
    }

    public static String readInclude(String id) throws IOException {
        String prefix = Albedo.MOD_ID + ":";
        if (!id.startsWith(prefix)) throw new IOException("no include " + id);
        return read("include/" + id.substring(prefix.length()));
    }

    /** Inlines all #include directives up front so shader compilers never need Java callbacks. */
    public static String inline(String text, Includes includes) throws IOException {
        StringBuilder out = new StringBuilder(text.length());
        inline(text, includes, 0, out);
        return out.toString();
    }

    private static void inline(String text, Includes includes, int depth, StringBuilder out) throws IOException {
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            Matcher include = INCLUDE.matcher(lines[i]);
            if (!include.matches()) {
                out.append(lines[i]).append('\n');
                continue;
            }
            String id = include.group(1);
            if (depth >= MAX_INCLUDE_DEPTH) throw new IOException("includes too deep at " + id);
            String body = includes.read(id);
            if (body == null) throw new IOException("no include " + id);
            inline(body, includes, depth + 1, out);
            // The lines after the include keep their numbers in the messages of the compiler.
            out.append("#line ").append(i + 2).append('\n');
        }
    }
}

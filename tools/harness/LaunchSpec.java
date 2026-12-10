import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.management.ManagementFactory;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The main class of a run task in a harness prepare (launch-spec.gradle): writes how the JVM was started to the file in
 * ALBEDO_LAUNCH_SPEC and ends, so that tools/harness/launch_spec.py can start each game with the same command and no Gradle.
 */
public final class LaunchSpec {
    static final String FILE = "ALBEDO_LAUNCH_SPEC";
    static final String MAIN = "ALBEDO_LAUNCH_MAIN";

    private LaunchSpec() {
    }

    public static void main(String[] args) throws IOException, URISyntaxException {
        Path own = Paths.get(LaunchSpec.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
        List<String> classPath = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            if (!Paths.get(entry).toAbsolutePath().equals(own)) classPath.add(entry);
        }
        Map<String, String> environment = new TreeMap<>(System.getenv());
        environment.remove(FILE);
        environment.remove(MAIN);
        try (Writer out = new OutputStreamWriter(Files.newOutputStream(Paths.get(System.getenv(FILE))), StandardCharsets.UTF_8)) {
            out.write("{\"java\": ");
            string(out, Paths.get(System.getProperty("java.home"), "bin", "java").toString());
            out.write(", \"jvm_args\": ");
            strings(out, ManagementFactory.getRuntimeMXBean().getInputArguments());
            out.write(", \"class_path\": ");
            strings(out, classPath);
            out.write(", \"main\": ");
            string(out, System.getenv(MAIN));
            out.write(", \"args\": ");
            strings(out, Arrays.asList(args));
            out.write(", \"cwd\": ");
            string(out, System.getProperty("user.dir"));
            out.write(", \"environment\": {");
            String separator = "";
            for (Map.Entry<String, String> variable : environment.entrySet()) {
                out.write(separator);
                string(out, variable.getKey());
                out.write(": ");
                string(out, variable.getValue());
                separator = ", ";
            }
            out.write("}}\n");
        }
    }

    private static void strings(Writer out, List<String> values) throws IOException {
        out.write('[');
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) out.write(", ");
            string(out, values.get(i));
        }
        out.write(']');
    }

    private static void string(Writer out, String value) throws IOException {
        out.write('"');
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.write('\\');
                out.write(c);
            } else if (c < 0x20) {
                out.write(String.format("\\u%04x", (int) c));
            } else {
                out.write(c);
            }
        }
        out.write('"');
    }
}

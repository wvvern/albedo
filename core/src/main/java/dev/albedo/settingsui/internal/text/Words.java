// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.text;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The words of the keys: from the language files that the game read, else from the English files in the jar, because Fabric without Fabric
 * API does not read the files of a mod.
 */
public final class Words {
    private static final Pattern HOLE = Pattern.compile("%(?:(\\d{1,4})\\$)?s|%%");
    private static final int BUFFER = 8192;

    private static Map<String, String> english = new HashMap<>();
    private static UnaryOperator<String> game = key -> null;
    private static Consumer<String> warn = problem -> { };
    private static final Set<String> MISSING = new HashSet<>();

    private Words() {}

    /** modId: the folder of the mod in assets/. fromGame gives null, or the key itself, for a key that the game does not have. */
    public static void install(String modId, UnaryOperator<String> fromGame, Consumer<String> log) {
        english = new HashMap<>();
        game = fromGame;
        warn = log;
        read("/assets/albedo_settingsui/lang/en_us.json");
        read("/assets/" + modId + "/lang/en_us.json");
    }

    public static String of(String key, Object... args) {
        String here = game.apply(key), ours = english.get(key);
        if (here != null && !here.equals(key)) {
            String text = fill(here, args);
            if (text != null) return text;
        }
        String text = ours == null ? null : fill(ours, args);
        if (text != null) return text;
        if (MISSING.add(key)) warn.accept("No words for " + key);
        return key;
    }

    /** Null when the text asks for an argument that there is not, or leaves one out. */
    static String fill(String text, Object... args) {
        if (args.length == 0 && text.indexOf('%') < 0) return text;
        Matcher hole = HOLE.matcher(text);
        StringBuilder out = new StringBuilder();
        Set<Integer> used = new HashSet<>();
        int from = 0, next = 0;
        while (hole.find()) {
            out.append(text, from, hole.start());
            from = hole.end();
            if (hole.group().equals("%%")) {
                out.append('%');
                continue;
            }
            int index = hole.group(1) == null ? next++ : Integer.parseInt(hole.group(1)) - 1;
            if (index < 0 || index >= args.length) return null;
            used.add(index);
            out.append(args[index]);
        }
        return used.size() == args.length ? out.append(text.substring(from)).toString() : null;
    }

    private static void read(String file) {
        try (InputStream in = Words.class.getResourceAsStream(file)) {
            if (in == null) return;
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[BUFFER];
            for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) bytes.write(buffer, 0, n);
            for (Map.Entry<String, String> word : JsonObject.read(new String(bytes.toByteArray(), StandardCharsets.UTF_8)).entrySet()) {
                english.put(word.getKey(), JsonObject.string(word.getValue()));
            }
        } catch (IOException | IllegalArgumentException broken) {
            warn.accept("Cannot read " + file + ": " + broken);
        }
    }
}

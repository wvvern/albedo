// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.text;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Words {
    private static final Pattern HOLE = Pattern.compile("%(?:(\\d{1,4})\\$)?s|%%");

    private static final Map<String, String> ENGLISH = new ConcurrentHashMap<>();
    private static volatile UnaryOperator<String> game = key -> null;
    private static volatile Consumer<String> warn = problem -> { };
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();

    private Words() {}

    public static void install(String modId, UnaryOperator<String> fromGame, Consumer<String> log) {
        game = fromGame;
        warn = log;
        read("/assets/albedo_settingsui/lang/en_us.json");
        read("/assets/" + modId + "/lang/en_us.json");
    }

    public static String of(String key, Object... args) {
        if (key == null) return "";
        String here = game.apply(key), ours = ENGLISH.get(key);
        if (here != null && !here.equals(key)) {
            String text = fill(here, args);
            if (text != null) return text;
        }
        String text = ours == null ? null : fill(ours, args);
        if (text != null) return text;
        if (MISSING.add(key)) warn.accept("No words for " + key);
        return key;
    }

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
        try {
            byte[] bytes = JarFile.read(Words.class, file);
            if (bytes == null) return;
            for (Map.Entry<String, String> word : JsonObject.read(new String(bytes, StandardCharsets.UTF_8)).entrySet()) {
                String value = JsonObject.string(word.getValue());
                if (value != null) ENGLISH.put(word.getKey(), value);
            }
        } catch (IOException | IllegalArgumentException broken) {
            warn.accept("Cannot read " + file + ": " + broken);
        }
    }
}

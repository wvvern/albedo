// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.text;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** One JSON object. Its values stay as they are written, so a file keeps what this version does not know. */
public final class JsonObject {
    private static final Pattern PLAIN = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?|true|false|null");
    private static final String ESCAPES = "\"\\/bfnrt", ESCAPED = "\"\\/\b\f\n\r\t";
    private static final char BYTE_ORDER_MARK = 0xFEFF;
    private static final int HEX_DIGITS = 4, HEX = 16, DEEPEST = 100;

    private final String text;
    private int at, depth;

    private JsonObject(String text) {
        this.text = text;
    }

    /** Throws IllegalArgumentException when the text is not one JSON object. */
    public static Map<String, String> read(String text) {
        JsonObject reader = new JsonObject(text.isEmpty() || text.charAt(0) != BYTE_ORDER_MARK ? text : text.substring(1));
        Map<String, String> values = reader.object();
        reader.space();
        if (reader.at < reader.text.length()) throw reader.wrong();
        return values;
    }

    public static String write(Map<String, String> values) {
        StringBuilder out = new StringBuilder("{");
        for (Map.Entry<String, String> value : values.entrySet()) {
            out.append(out.length() == 1 ? "\n  " : ",\n  ").append(quote(value.getKey())).append(": ").append(value.getValue());
        }
        return out.append("\n}\n").toString();
    }

    public static String quote(String value) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            int escape = ESCAPED.indexOf(c);
            if (escape >= 0 && c != '/') out.append('\\').append(ESCAPES.charAt(escape));
            else if (c < ' ') out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }

    /** The text of a value, or null when it is no string. */
    public static String string(String value) {
        return value != null && value.startsWith("\"") ? new JsonObject(value).string() : null;
    }

    private Map<String, String> object() {
        Map<String, String> values = new LinkedHashMap<>();
        expect('{');
        if (next('}')) return values;
        do {
            space();
            String key = string();
            expect(':');
            space();
            int from = at;
            value();
            values.put(key, text.substring(from, at));
        } while (next(','));
        expect('}');
        return values;
    }

    private void value() {
        space();
        if (++depth > DEEPEST) throw wrong();
        char first = peek();
        if (first == '{') object();
        else if (first == '"') string();
        else if (first == '[') array();
        else plain();
        depth--;
    }

    private void array() {
        expect('[');
        if (next(']')) return;
        do value();
        while (next(','));
        expect(']');
    }

    private void plain() {
        int from = at;
        while (at < text.length() && ",]} \t\r\n".indexOf(text.charAt(at)) < 0) at++;
        if (!PLAIN.matcher(text.substring(from, at)).matches()) throw wrong();
    }

    private String string() {
        if (peek() != '"') throw wrong();
        at++;
        StringBuilder out = new StringBuilder();
        while (peek() != '"') {
            char c = text.charAt(at++);
            if (c < ' ') throw wrong();
            out.append(c == '\\' ? escape() : c);
        }
        at++;
        return out.toString();
    }

    private char escape() {
        char c = peek();
        at++;
        int known = ESCAPES.indexOf(c);
        if (known >= 0) return ESCAPED.charAt(known);
        if (c != 'u' || at + HEX_DIGITS > text.length()) throw wrong();
        int code = 0;
        for (int end = at + HEX_DIGITS; at < end; at++) {
            int digit = Character.digit(text.charAt(at), HEX);
            if (digit < 0) throw wrong();
            code = code * HEX + digit;
        }
        return (char) code;
    }

    private void space() {
        while (at < text.length() && " \t\r\n".indexOf(text.charAt(at)) >= 0) at++;
    }

    private char peek() {
        if (at >= text.length()) throw wrong();
        return text.charAt(at);
    }

    private boolean next(char c) {
        space();
        if (at >= text.length() || text.charAt(at) != c) return false;
        at++;
        return true;
    }

    private void expect(char c) {
        if (!next(c)) throw wrong();
    }

    private IllegalArgumentException wrong() {
        return new IllegalArgumentException("not JSON at character " + at);
    }
}

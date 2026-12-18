// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.text;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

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
        for (char ch : value.toCharArray()) {
            int escape = ESCAPED.indexOf(ch);
            if (escape >= 0 && ch != '/') out.append('\\').append(ESCAPES.charAt(escape));
            else if (ch < ' ') out.append(String.format("\\u%04x", (int) ch));
            else out.append(ch);
        }
        return out.append('"').toString();
    }

    public static String string(String value) {
        if (value == null || !value.startsWith("\"")) return null;
        JsonObject reader = new JsonObject(value);
        String text = reader.string();
        reader.space();
        return reader.at == value.length() ? text : null;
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
            char ch = text.charAt(at++);
            if (ch < ' ') throw wrong();
            out.append(ch == '\\' ? escape() : ch);
        }
        at++;
        return out.toString();
    }

    private char escape() {
        char ch = peek();
        at++;
        int known = ESCAPES.indexOf(ch);
        if (known >= 0) return ESCAPED.charAt(known);
        if (ch != 'u' || at + HEX_DIGITS > text.length()) throw wrong();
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

    private boolean next(char ch) {
        space();
        if (at >= text.length() || text.charAt(at) != ch) return false;
        at++;
        return true;
    }

    private void expect(char ch) {
        if (!next(ch)) throw wrong();
    }

    private IllegalArgumentException wrong() {
        return new IllegalArgumentException("not JSON at character " + at);
    }
}

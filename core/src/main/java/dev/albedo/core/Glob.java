package dev.albedo.core;

import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class Glob {
    private static final Pattern NAMESPACE_FIRST = Pattern.compile("^\\^?[a-z0-9_.-]+:");
    // A usual expression reads the characters of a texture name a few hundred times.
    private static final int MOST_READS = 100000;

    private final String text;
    private final Pattern regex;
    private final boolean withNamespace;
    private volatile boolean tooSlow;

    private Glob(String text, Pattern regex, boolean withNamespace) {
        this.text = text;
        this.regex = regex;
        this.withNamespace = withNamespace;
    }

    public static Glob compile(String text) {
        String g = text.trim();
        if (isRegex(g)) {
            String body = g.substring(1, g.length() - 1);
            // Only a namespace at the start ("^mymod:") brings it in; "(?:" and "(?i:" are regex syntax.
            return new Glob(g, Pattern.compile(body, Pattern.CASE_INSENSITIVE), NAMESPACE_FIRST.matcher(body).find());
        }
        g = g.toLowerCase(Locale.ROOT);
        return new Glob(g, null, g.indexOf(':') >= 0);
    }

    public static boolean isRegex(String text) {
        String t = text.trim();
        return t.length() >= 2 && t.charAt(0) == '/' && t.charAt(t.length() - 1) == '/';
    }

    public static String problem(String text) {
        if (!isRegex(text)) return null;
        if (text.trim().length() == 2) return "type an expression between the slashes";
        try {
            compile(text);
            return null;
        } catch (PatternSyntaxException e) {
            return e.getDescription() + (e.getIndex() >= 0 ? " at character " + (e.getIndex() + 1) : "");
        }
    }

    public boolean matches(String id) {
        String s = id.toLowerCase(Locale.ROOT);
        if (!withNamespace) s = s.substring(s.indexOf(':') + 1);
        if (regex == null) return matchesGlob(s);
        if (tooSlow) return false;
        try {
            return regex.matcher(new CountedText(s)).find();
        } catch (TooManyReads e) {
            tooSlow = true;
            Albedo albedo = Albedo.get();
            if (albedo != null) albedo.platform().warn("The pattern " + LogText.line(text) + " is too slow and matches nothing.", null);
            return false;
        }
    }

    private boolean matchesGlob(String s) {
        int at = 0, star = -1, retry = 0, i = 0;
        while (i < s.length()) {
            char c = at < text.length() ? text.charAt(at) : 0;
            if (c == '*') {
                star = at++;
                retry = i;
            } else if (at < text.length() && (c == '?' || c == s.charAt(i))) {
                at++;
                i++;
            } else if (star >= 0) {
                at = star + 1;
                i = ++retry;
            } else {
                return false;
            }
        }
        while (at < text.length() && text.charAt(at) == '*') at++;
        return at == text.length();
    }

    private static final class TooManyReads extends RuntimeException {
        TooManyReads() {
            super(null, null, false, false);
        }
    }

    /** Stops an expression such as (a+)+$ from a shared profile, which would hang the game. */
    private static final class CountedText implements CharSequence {
        private final String text;
        private int reads;

        CountedText(String text) {
            this.text = text;
        }

        @Override
        public char charAt(int index) {
            if (++reads > MOST_READS) throw new TooManyReads();
            return text.charAt(index);
        }

        @Override public int length() { return text.length(); }

        @Override public CharSequence subSequence(int start, int end) { return text.subSequence(start, end); }

        @Override public String toString() { return text; }
    }
}

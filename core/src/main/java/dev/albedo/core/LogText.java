package dev.albedo.core;

/** Makes text safe for the game log, because a profile that another player shared can put its names and settings there. */
public final class LogText {
    private static final int LONGEST = 300;

    private LogText() {}

    // Log4j before 2.15 runs ${...} inside a message (CVE-2021-44228), and the old game versions ship it.
    public static String plain(String message) {
        return message.replace("${", "$ {");
    }

    static String line(String text) {
        String line = text.length() > LONGEST ? text.substring(0, LONGEST) + "..." : text;
        return line.replaceAll("\\p{Cntrl}", " ");
    }
}

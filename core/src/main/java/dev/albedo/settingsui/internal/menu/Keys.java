// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

/** The keys that the menu itself uses, by the names that the game saves. */
final class Keys {
    private static final String KEY = "key.keyboard.";
    static final String ESCAPE = KEY + "escape", ENTER = KEY + "enter", KEYPAD_ENTER = KEY + "keypad.enter", SPACE = KEY + "space", TAB = KEY + "tab";
    static final String BACKSPACE = KEY + "backspace", DELETE = KEY + "delete", HOME = KEY + "home", END = KEY + "end";
    static final String LEFT = KEY + "left", RIGHT = KEY + "right", UP = KEY + "up", DOWN = KEY + "down";
    static final String PAGE_UP = KEY + "page.up", PAGE_DOWN = KEY + "page.down";

    private Keys() {}

    static int across(String key) { return key.equals(LEFT) ? -1 : key.equals(RIGHT) ? 1 : 0; }

    static int down(String key) { return key.equals(UP) ? -1 : key.equals(DOWN) ? 1 : 0; }

    static int page(String key) { return key.equals(PAGE_UP) ? -1 : key.equals(PAGE_DOWN) ? 1 : 0; }

    /** The letter of a key as it is printed, because Z and Y change places between keyboards. Else that of its place. */
    static String letter(String key, String printed) {
        if (printed.length() == 1 && printed.charAt(0) < 128) return printed.toLowerCase(java.util.Locale.ROOT);
        return key.startsWith(KEY) ? key.substring(KEY.length()) : "";
    }
}

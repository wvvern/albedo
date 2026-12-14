// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import org.lwjgl.input.Keyboard;

import java.util.HashMap;
import java.util.Map;

/** The names that newer versions save for keys, such as "key.keyboard.f6", so that a setting means the same in all versions. */
final class KeyIds {
    private static final String KEY = "key.keyboard.", MOUSE = "key.mouse.", OTHER = KEY + "code.";
    /** The code of a mouse button in the controls is its number and this. */
    private static final int MOUSE_CODES = -100, SIDE_BUTTONS = 3;
    private static final String[] BUTTONS = {"left", "right", "middle"};
    private static final Map<String, Integer> CODES = new HashMap<>();
    private static final Map<Integer, String> IDS = new HashMap<>();

    static {
        for (char letter = 'A'; letter <= 'Z'; letter++) put(String.valueOf(letter).toLowerCase(), Keyboard.getKeyIndex(String.valueOf(letter)));
        for (int i = 0; i <= 9; i++) {
            put(String.valueOf(i), Keyboard.getKeyIndex(String.valueOf(i)));
            put("keypad." + i, Keyboard.getKeyIndex("NUMPAD" + i));
        }
        for (int i = 1; i <= 19; i++) put("f" + i, Keyboard.getKeyIndex("F" + i));
        put("escape", Keyboard.KEY_ESCAPE);
        put("enter", Keyboard.KEY_RETURN);
        put("tab", Keyboard.KEY_TAB);
        put("space", Keyboard.KEY_SPACE);
        put("backspace", Keyboard.KEY_BACK);
        put("insert", Keyboard.KEY_INSERT);
        put("delete", Keyboard.KEY_DELETE);
        put("home", Keyboard.KEY_HOME);
        put("end", Keyboard.KEY_END);
        put("page.up", Keyboard.KEY_PRIOR);
        put("page.down", Keyboard.KEY_NEXT);
        put("left", Keyboard.KEY_LEFT);
        put("right", Keyboard.KEY_RIGHT);
        put("up", Keyboard.KEY_UP);
        put("down", Keyboard.KEY_DOWN);
        put("left.shift", Keyboard.KEY_LSHIFT);
        put("right.shift", Keyboard.KEY_RSHIFT);
        put("left.control", Keyboard.KEY_LCONTROL);
        put("right.control", Keyboard.KEY_RCONTROL);
        put("left.alt", Keyboard.KEY_LMENU);
        put("right.alt", Keyboard.KEY_RMENU);
        put("left.win", Keyboard.KEY_LMETA);
        put("right.win", Keyboard.KEY_RMETA);
        put("menu", Keyboard.KEY_APPS);
        put("caps.lock", Keyboard.KEY_CAPITAL);
        put("num.lock", Keyboard.KEY_NUMLOCK);
        put("scroll.lock", Keyboard.KEY_SCROLL);
        put("pause", Keyboard.KEY_PAUSE);
        put("print.screen", Keyboard.KEY_SYSRQ);
        put("minus", Keyboard.KEY_MINUS);
        put("equal", Keyboard.KEY_EQUALS);
        put("left.bracket", Keyboard.KEY_LBRACKET);
        put("right.bracket", Keyboard.KEY_RBRACKET);
        put("semicolon", Keyboard.KEY_SEMICOLON);
        put("apostrophe", Keyboard.KEY_APOSTROPHE);
        put("grave.accent", Keyboard.KEY_GRAVE);
        put("backslash", Keyboard.KEY_BACKSLASH);
        put("comma", Keyboard.KEY_COMMA);
        put("period", Keyboard.KEY_PERIOD);
        put("slash", Keyboard.KEY_SLASH);
        put("keypad.enter", Keyboard.KEY_NUMPADENTER);
        put("keypad.add", Keyboard.KEY_ADD);
        put("keypad.subtract", Keyboard.KEY_SUBTRACT);
        put("keypad.multiply", Keyboard.KEY_MULTIPLY);
        put("keypad.divide", Keyboard.KEY_DIVIDE);
        put("keypad.decimal", Keyboard.KEY_DECIMAL);
        put("keypad.equal", Keyboard.KEY_NUMPADEQUALS);
        for (int i = 0; i < BUTTONS.length; i++) putId(MOUSE + BUTTONS[i], MOUSE_CODES + i);
        for (int i = SIDE_BUTTONS; i < 16; i++) putId(MOUSE + (i + 1), MOUSE_CODES + i);
    }

    private KeyIds() {}

    private static void put(String name, int code) { putId(KEY + name, code); }

    private static void putId(String id, int code) {
        CODES.put(id, code);
        IDS.put(code, id);
    }

    /** Null for no key. */
    static String of(int code) { return code == Keyboard.KEY_NONE ? null : IDS.getOrDefault(code, OTHER + code); }

    static String ofButton(int button) { return of(MOUSE_CODES + button); }

    /** 0 for no key, and for one that this version does not know. */
    static int code(String id) {
        if (id == null) return Keyboard.KEY_NONE;
        if (id.startsWith(OTHER) && id.substring(OTHER.length()).matches("-?\\d{1,5}")) return Integer.parseInt(id.substring(OTHER.length()));
        return CODES.getOrDefault(id, Keyboard.KEY_NONE);
    }
}

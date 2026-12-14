// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

import java.nio.file.Path;
import java.util.List;

/** What the menu needs of the game besides drawing. Keys are ids such as "key.keyboard.f6". */
public interface Game {
    /** What a screen of the game shows and gives its input to. Places are GUI units. */
    interface View {
        void draw(Surface surface, float mouseX, float mouseY);

        void tick();

        void press(float x, float y);

        /** The right button. */
        void pressRight(float x, float y);

        void drag(float x, float y);

        void release();

        /** steps: of the wheel, below 0 to the top. A touchpad sends parts of one. */
        void wheel(float steps);

        /** A button of the mouse that is neither the left nor the right one, such as "key.mouse.4". */
        void pressOther(String button);

        /** Also for each repeat of a key that is held. Returns false for a key that the menu does not use. */
        boolean key(String key, boolean ctrl, boolean shift);

        /** The next key is for a setting, so the game must not act on it. */
        boolean takesKey();

        void type(String text);

        /** The screen is gone, for whatever reason. */
        void left();
    }

    Path configFolder();

    /** From the language files that the game read. Null, or the key itself, for one that they do not have. */
    String translate(String key);

    /** Opens a screen with this view in place of the one that is open. Never passes "no screen", which would center the mouse. */
    void show(View view);

    void close();

    /** The one that opens and closes the inventory. Null when the player took it away. */
    String inventoryKey();

    /** Always false for a button of the mouse. */
    boolean isDown(String key);

    /** Null when the player took the key away. */
    String menuKey();

    /** Saves it too. */
    void setMenuKey(String key);

    /** As the player knows it: "F6". */
    String nameOf(String key);

    /** The controls of the game and of other mods on this key, without the one of this menu. */
    List<String> usesOf(String key);

    String clipboard();

    void copy(String text);

    /** Reads it to a player who has the narrator on. */
    void say(String text);

    /** The place that takes letters now, as left, top, right, bottom in GUI units, or null. Newer versions only send letters then. */
    void typing(float[] place);
}

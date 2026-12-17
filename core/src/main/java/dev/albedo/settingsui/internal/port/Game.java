// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

import java.nio.file.Path;
import java.util.List;

public interface Game {
    interface View {
        void draw(Surface surface, float mouseX, float mouseY);

        void tick();

        void press(float x, float y);

        void pressRight(float x, float y);

        void drag(float x, float y);

        void release();

        void wheel(float steps);

        void pressOther(String button);

        boolean key(String key, boolean ctrl, boolean shift);

        boolean takesKey();

        void type(String text);

        void left();
    }

    Path configFolder();

    String translate(String key);

    void show(View view);

    void close();

    String inventoryKey();

    boolean isDown(String key);

    String menuKey();

    void setMenuKey(String key);

    String nameOf(String key);

    List<String> usesOf(String key);

    String clipboard();

    void copy(String text);

    void say(String text);

    void typing(float[] place);
}

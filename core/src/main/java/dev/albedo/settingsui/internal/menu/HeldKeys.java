// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.internal.port.Game;

import java.util.ArrayList;
import java.util.List;

/** Tells a new press from the repeats of a key that is held, which the game sends as presses too. */
final class HeldKeys {
    private final Game game;
    private final List<String> keys = new ArrayList<>();

    HeldKeys(Game game) {
        this.game = game;
    }

    /** Returns true for a new press. A repeat can come when the key is up already, in the same frame, so only look forgets it. */
    boolean press(String key) {
        if (keys.contains(key)) return false;
        hold(key);
        return true;
    }

    /** Null is no key. */
    void hold(String key) { if (key != null && !keys.contains(key) && game.isDown(key)) keys.add(key); }

    /** In each frame: forgets the keys that are up again. */
    void look() { for (int i = keys.size() - 1; i >= 0; i--) if (!game.isDown(keys.get(i))) keys.remove(i); }
}

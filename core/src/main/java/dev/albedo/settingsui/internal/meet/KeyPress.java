// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.meet;

/** Turns the state of the shared key into presses. Each copy has its own, and the first copy to tick opens the menu. */
public final class KeyPress {
    private boolean wasDown, wasInScreen;

    /**
     * clicked: the game counted a press since the last tick. It also counts a tap shorter than a tick and a mouse button, but up to 1.21.8 only
     * one of two uses of a key gets the count, so the state of the key counts too. A key that is still held is no new press, and neither is
     * the one that closed the menu since the last tick.
     */
    public boolean pressed(boolean clicked, boolean down, boolean inScreen) {
        boolean pressed = (clicked || down) && !wasDown && !inScreen && !wasInScreen;
        wasDown = down;
        wasInScreen = inScreen;
        return pressed;
    }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.meet;

public final class KeyPress {
    private boolean wasDown, wasInScreen;

    public boolean pressed(boolean clicked, boolean down, boolean inScreen) {
        boolean pressed = (clicked || down) && !wasDown && !inScreen && !wasInScreen;
        wasDown = down;
        wasInScreen = inScreen;
        return pressed;
    }
}

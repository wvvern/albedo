// Synced from settings-ui (Apache-2.0).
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

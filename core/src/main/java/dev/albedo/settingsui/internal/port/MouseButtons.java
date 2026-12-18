// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

/** The buttons of the mouse in the names that the game saves, such as "key.mouse.4", for the adapters that ask whether one is down. */
public final class MouseButtons {
    private static final String MOUSE = "key.mouse.";
    private static final String[] NAMED = {"left", "right", "middle"};
    /** As many as the controls of 1.8.9 know. GLFW knows 8. */
    private static final int MOST = 16;
    public static final int GLFW_MOST = 8;

    private MouseButtons() {}

    /** The number that GLFW and LWJGL 2 give it, from 0 for the left one. -1 for what is no button of the mouse, and for null. */
    public static int of(String id) {
        if (id == null || !id.startsWith(MOUSE)) return -1;
        String name = id.substring(MOUSE.length());
        for (int i = 0; i < NAMED.length; i++) if (NAMED[i].equals(name)) return i;
        if (!name.matches("[1-9][0-9]?")) return -1;
        int button = Integer.parseInt(name) - 1;
        return button >= NAMED.length && button < MOST ? button : -1;
    }

    /** The number that SDL gives a button of GLFW, where the middle one comes before the right one and the left one is 1. */
    public static int sdl(int button) { return button == 1 ? 3 : button == 2 ? 2 : button + 1; }

    /** Whether SDL's flags of the buttons that are down have this one of GLFW. */
    public static boolean isDownIn(int sdlFlags, int button) { return button >= 0 && button < MOST && (sdlFlags & 1 << (sdl(button) - 1)) != 0; }
}

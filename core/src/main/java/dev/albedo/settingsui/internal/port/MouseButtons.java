// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.port;

public final class MouseButtons {
    private static final String MOUSE = "key.mouse.";
    private static final String[] NAMED = {"left", "right", "middle"};
    private static final int MOST = 16;
    public static final int GLFW_MOST = 8;

    private MouseButtons() {}

    public static int of(String id) {
        if (id == null || !id.startsWith(MOUSE)) return -1;
        String name = id.substring(MOUSE.length());
        for (int i = 0; i < NAMED.length; i++) if (NAMED[i].equals(name)) return i;
        if (!name.matches("[1-9][0-9]?")) return -1;
        int button = Integer.parseInt(name) - 1;
        return button >= NAMED.length && button < MOST ? button : -1;
    }

    public static int sdl(int button) { return button == 1 ? 3 : button == 2 ? 2 : button + 1; }

    public static boolean isDownIn(int sdlFlags, int button) { return button >= 0 && (sdlFlags & 1 << (sdl(button) - 1)) != 0; }
}

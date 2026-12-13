// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.api;

/** A word that does one thing. */
public final class Button {
    private final Text name;
    private final Runnable action;
    private final boolean red;

    private Button(Text name, Runnable action, boolean red) {
        this.name = name;
        this.action = action;
        this.red = red;
    }

    /** action: null while there is nothing to do. */
    public static Button of(Text name, Runnable action) {
        return new Button(name, action, false);
    }

    /** It takes something away. */
    public Button red() {
        return new Button(name, action, true);
    }

    public Text name() { return name; }

    public Runnable action() { return action; }

    public boolean isRed() { return red; }
}

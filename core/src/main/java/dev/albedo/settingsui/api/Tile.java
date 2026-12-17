// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.api;

public final class Tile {
    private final Text name;
    private final Image picture;
    private final boolean chosen;
    private final Runnable press;

    private Tile(Text name, Image picture, boolean chosen, Runnable press) {
        this.name = name;
        this.picture = picture;
        this.chosen = chosen;
        this.press = press;
    }

    public static Tile of(Text name, Image picture, boolean chosen, Runnable press) {
        return new Tile(name, picture, chosen, press);
    }

    public Text name() { return name; }

    public Image picture() { return picture; }

    public boolean isChosen() { return chosen; }

    public Runnable press() { return press; }
}

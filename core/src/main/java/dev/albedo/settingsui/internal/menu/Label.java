// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

/** Words on the screen, for the checks. */
final class Label {
    final String text;
    /** What was to be shown. */
    final String whole;
    /** A name from outside can be longer than any place for it. */
    final boolean mayBeCut;
    final float x, y, w;

    Label(String text, String whole, boolean mayBeCut, float x, float y, float w) {
        this.text = text;
        this.whole = whole;
        this.mayBeCut = mayBeCut;
        this.x = x;
        this.y = y;
        this.w = w;
    }

    boolean isOver(Label other) {
        return x < other.x + other.w && other.x < x + w && y < other.y + HEIGHT && other.y < y + HEIGHT;
    }

    /** From the top of the capitals to the baseline. */
    static final float HEIGHT = 10;
}

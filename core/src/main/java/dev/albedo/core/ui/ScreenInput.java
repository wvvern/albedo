package dev.albedo.core.ui;

/** Input that a development build feeds into the settings screen in place of the mouse. */
public interface ScreenInput {
    ScreenInput NONE = new ScreenInput() {
        @Override public boolean active() { return false; }

        @Override public Canvas beginFrame(Canvas canvas, Ui ui) { return canvas; }

        @Override public int x(int mouseX) { return mouseX; }

        @Override public int y(int mouseY) { return mouseY; }

        @Override public void endFrame(Ui ui) {}
    };

    boolean active();

    /** Returns the canvas to draw this frame on. */
    Canvas beginFrame(Canvas canvas, Ui ui);

    int x(int mouseX);

    int y(int mouseY);

    void endFrame(Ui ui);

    /** Starts a draw of the screen, which can come twice in a frame, so the text fields of the last draw are those of the frame. */
    default void drawBegin() {}

    /** The text that a text field of this draw shows, by widget id. */
    default void fieldText(String id, String text) {}
}

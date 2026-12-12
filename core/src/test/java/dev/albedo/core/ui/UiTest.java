package dev.albedo.core.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiTest {
    private final RecordingCanvas canvas = new RecordingCanvas(200, 40);
    private final Ui ui = new Ui(() -> "", ScreenInput.NONE);
    private final TextField field = new TextField(8, TextField.ANY);

    @Test
    void anOverlayHidesThePointerOnlyFromTheWidgetsDrawnBeforeIt() {
        Rect area = new Rect(0, 0, 100, 40);
        ui.begin(canvas, 20, 15);
        assertTrue(ui.hover(10, 10, 50, 20));
        ui.reserveOverlay(area);
        assertFalse(ui.hover(10, 10, 50, 20), "reserved");
        assertTrue(ui.pointerIn(10, 10, 50, 20));
        ui.openOverlay(area);
        assertTrue(ui.hover(10, 10, 50, 20), "the overlay itself");
        ui.end();
        assertSame(area, ui.overlayDrawn(), "until the next frame");
        ui.begin(canvas, 20, 15);
        assertNull(ui.overlayDrawn());
        ui.end();
    }

    @Test
    void aFocusThatNoTextFieldDrawsInAFrameIsDropped() {
        ui.begin(canvas, -1, -1);
        ui.focus("f");
        ui.end();
        assertTrue(ui.isFocused("f"), "a focus set in the frame stays for the next frame");
        ui.begin(canvas, -1, -1);
        ui.textField("f", field, 10, 10, 100, Ui.H, "Name", null);
        ui.end();
        assertTrue(ui.isFocused("f"), "the field drew");
        ui.begin(canvas, -1, -1);
        ui.end();
        assertFalse(ui.isFocused("f"));
        assertNull(ui.textCursor());
    }

    @Test
    void aClickThatEndsBeforeItsFrameLeavesNoDragForTheNextPress() {
        ui.mousePressed();
        ui.mouseReleased();
        assertNotNull(dragAt(20), "the click itself counts");
        ui.mousePressed();
        assertNull(dragAt(150), "a press beside the area");
    }

    private float[] dragAt(int mouseX) {
        ui.begin(canvas, mouseX, 15);
        float[] drag = ui.dragArea("slider", 10, 10, 50, 20);
        ui.end();
        return drag;
    }
}

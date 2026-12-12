package dev.albedo.core.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ColorPickerTest {
    private static final Rect PAGE = new Rect(0, 0, 300, 160);
    /** Where the controls of the popover of "low" start. */
    private static final int LEFT = 14, TOP = 30;
    private final RecordingCanvas canvas = new RecordingCanvas(300, 160);
    private final Ui ui = new Ui(() -> "#123456", ScreenInput.NONE);
    private final ColorPicker picker = new ColorPicker(ui);
    private int low = 0xFF0000FF, high = 0x80FFFFFF;
    private boolean lowShown = true, opacity = true;
    private int edits;

    private void draw(int x, int y) {
        canvas.texts.clear();
        ui.begin(canvas, x, y);
        picker.beginFrame();
        if (lowShown) picker.button("low", 10, 10, low, opacity, c -> { low = c; edits++; });
        picker.button("high", 10, 130, high, true, c -> high = c);
        picker.endFrame(PAGE);
        ui.end();
    }

    private void click(int x, int y) {
        ui.mousePressed();
        draw(x, y);
        ui.mouseReleased();
        draw(x, y);
    }

    private void type(String s) {
        for (char c : s.toCharArray()) ui.typed(c);
        draw(0, 0);
    }

    private void key(UiKey key) {
        ui.key(key);
        draw(0, 0);
    }

    private boolean isOpen() { return ui.overlayDrawn() != null; }


    @Test
    void theFirstClickTakesATypedColorAndTabGoesToTheNumbers() {
        click(15, 15);
        assertTrue(isOpen());
        type("#FF0088");
        assertEquals(0xFFFF0088, low);
        key(UiKey.TAB);
        type("1");
        assertEquals(0xFF010088, low, "a number takes effect while it is typed");
        type("99");
        assertEquals(0xFFC70088, low);
        key(UiKey.BACKSPACE);
        key(UiKey.BACKSPACE);
        key(UiKey.BACKSPACE);
        int kept = low;
        draw(0, 0);
        assertEquals(kept, low, "an empty number changes nothing");
        type("300");
        assertEquals(0xFFFF0088, low, "a number above 255 is 255");
    }

    @Test
    void escAndTheSwatchAndAClickOutsideClose() {
        click(15, 15);
        key(UiKey.ESCAPE);
        assertFalse(isOpen());
        assertFalse(ui.takeKey(UiKey.ESCAPE));
        click(15, 15);
        click(15, 15);
        assertFalse(isOpen(), "the swatch closes its own popover");
        click(15, 15);
        click(290, 5);
        assertFalse(isOpen());
        assertNull(ui.textCursor());
    }

    @Test
    void aClickOnAnotherSwatchMovesThePopoverThere() {
        click(15, 15);
        click(15, 135);
        assertTrue(isOpen());
        assertEquals(130 - 2 - 84, ui.overlayDrawn().y, "above the button, so that the rows under it stay in reach");
        type("000");
        assertEquals(0xFF000000, high);
        assertEquals(0xFF0000FF, low);
    }

    @Test
    void theHueStaysWhenTheSquareTakesTheSaturationAway() {
        click(15, 15);
        ui.mousePressed();
        draw(14, 48); // the top-left corner of the square
        assertEquals(0xFFFFFFFF, low);
        draw(300, 0); // the drag goes on outside the popover
        assertEquals(0xFF0000FF, low);
        ui.mouseReleased();
        draw(299, 0);
        assertTrue(isOpen(), "a drag that ends outside does not close");
    }

    @Test
    void aPaletteColorKeepsTheOpacityAndTheOldColorComesBack() {
        high = 0x80112233;
        click(15, 135);
        click(LEFT + 104 + 5, 44 + 4 + 7);
        assertEquals(0x80FFFFFF, high);
        click(20, 44 + 4 + 7);
        assertEquals(0x80112233, high);
    }

    @Test
    void aColorWithoutOpacityShowsAndIsSetOpaque() {
        opacity = false;
        low = 0x400000FF;
        click(15, 15);
        assertNull(canvas.texts.get("A"));
        assertNotNull(canvas.texts.get("#0000FF"));
        assertEquals(0, edits, "opening writes nothing");
        type("#80FF0088");
        assertEquals(0xFFFF0088, low);
        for (int i = 0; i < 4; i++) key(UiKey.TAB);
        assertTrue(ui.isFocused("color.field.0"), "Tab goes past the three numbers back to the hex input");
    }

    @Test
    void theOpacityKeepsTheExactColorAndTheHueOfGray() {
        for (int rgb : new int[]{0x010203, 0x7F8081, 0xFEFDFC, 0x123457, 0x808080}) {
            low = 0xFF000000 | rgb;
            click(15, 15);
            click(LEFT + 100 + 58, TOP + 17 + 45 + 7); // the middle of the opacity strip
            assertEquals(rgb, low & 0xFFFFFF);
            assertEquals(128, low >>> 24, 2);
            key(UiKey.ESCAPE);
        }
        click(15, 15); // gray
        int gray = low;
        ui.mousePressed();
        draw(LEFT + 55, TOP + 18 + 48 + 5); // the blue part of the hue strip
        ui.mouseReleased();
        assertEquals(gray, low, "a hue does not change gray");
        click(LEFT + 100 + 20, TOP + 17 + 45 + 7);
        click(LEFT + 83, TOP + 18); // full saturation and brightness
        assertEquals(0xFF, low & 0xFF, "the hue stays through an edit of the opacity");
        assertEquals(0, low >> 8 & 0xFF, 10);
    }

    @Test
    void itClosesWhenItsRowScrollsAwayAndAClosedOneWritesNothing() {
        click(15, 15);
        lowShown = false;
        draw(0, 0);
        assertFalse(isOpen() && ui.isFocused("color.field.0"));
        lowShown = true;
        draw(0, 0);
        assertFalse(isOpen());
        assertEquals(0, edits);
    }
}

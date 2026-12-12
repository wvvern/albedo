package dev.albedo.core.ui;

final class Form {
    static final int INDENT = 8;

    private final Ui ui;
    private final int x, w, labelW;

    Form(Ui ui, int x, int w, int labelW) {
        this.ui = ui;
        this.x = x;
        this.w = w;
        this.labelW = labelW;
    }

    int lx() { return x + labelW; }

    int cw() { return w - labelW; }

    Form indented() { return new Form(ui, x + INDENT, w - INDENT, labelW - INDENT); }

    void guide(int y, int h) {
        ui.fill(x + 2, y, 1, h, Ui.BORDER);
    }

    void label(int y, int h, String text, String tip) {
        ui.text(text, x, y + (h - Ui.LINE) / 2 + 1, Ui.MUTED);
        ui.tip(x, y, labelW, h, tip);
    }

    int slider(String id, int y, String label, String tip, int value) {
        return slider(id, y, label, tip, value, value + "%");
    }

    int slider(String id, int y, String label, String tip, int value, String valueText) {
        label(y, Ui.SLIDER_H, label, tip);
        return ui.slider(id, lx(), y, cw(), value, valueText, tip);
    }

    boolean toggle(String id, int y, String label, String tip, boolean on) {
        label(y, Ui.H, label, tip);
        boolean flipped = ui.toggle(id, lx(), y + 2, on, tip) != on;
        return (flipped || ui.press(id + ".label", x, y, labelW, Ui.H)) != on;
    }

    int range(String id, int y, String label, String tip, int value, int min, int max, String unit) {
        label(y, Ui.SLIDER_H, label, tip);
        return ui.rangeSlider(id, lx(), y, cw(), value, min, max, unit, tip);
    }

    static int slidersHeight(int n) {
        return rowsHeight(n) - 3 + Ui.GAP;
    }

    static int rowsHeight(int n) {
        return n * (Ui.SLIDER_H + 3);
    }

    void sliders(String id, String[] labels, String[] tips, int[] values, int y) {
        for (int i = 0; i < labels.length; i++) values[i] = slider(id + "." + i, y + rowsHeight(i), labels[i], tips[i], values[i]);
    }
}

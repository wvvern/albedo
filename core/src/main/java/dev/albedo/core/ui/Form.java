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

    static int slidersHeight(int n, boolean oneRow) {
        return (oneRow ? Ui.SLIDER_H : rowsHeight(n) - 3) + Ui.GAP;
    }

    static int rowsHeight(int n) {
        return n * (Ui.SLIDER_H + 3);
    }

    int sliders(String id, String title, String[] labels, String[] tips, int[] values, int y, boolean oneRow) {
        int n = labels.length;
        if (!oneRow) {
            for (int i = 0; i < n; i++) values[i] = slider(id + "." + i, y + rowsHeight(i), labels[i], tips[i], values[i]);
            return y + slidersHeight(n, false);
        }
        int partW = (cw() - (n - 1) * Ui.GAP) / n;
        ui.text(title, x, y + 2, Ui.MUTED);
        for (int i = 0; i < n; i++) {
            int sx = lx() + i * (partW + Ui.GAP), sw = partW;
            String name = sw - ui.width(labels[i]) - 4 >= ui.width("100%") + 36 ? labels[i] : labels[i].substring(0, 1);
            int nameW = ui.width(name) + 4;
            ui.text(name, sx, y + 2, Ui.MUTED);
            ui.tip(sx, y, nameW, Ui.SLIDER_H, tips[i]);
            values[i] = ui.slider(id + "." + i, sx + nameW, y, sw - nameW, values[i], tips[i]);
        }
        return y + slidersHeight(n, true);
    }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.internal.draw.Weight;
import dev.albedo.settingsui.internal.draw.Writer;
import dev.albedo.settingsui.internal.page.ControlData;
import dev.albedo.settingsui.internal.page.ControlData.Kind;
import dev.albedo.settingsui.internal.page.RowData;

/** Where the name and the controls of a row are, from its left side. */
final class RowPlan {
    /** What a row stands in, which says how much room is around its parts. */
    enum Place { CARD, GRID, ROWS, INSIDE, LIST, ORDERED, BAR, MODS, FOOT }

    static final float PADDING = 14, ICON_GAP = 10, ARROW_ROOM = 30, BEFORE_NAME = 8, LEAD = 32, CHECK = 20, GRIP = 22;
    static final float PADDING_FOOT = 16, MOD_ICON = 64, BEFORE_MOD = 10;
    private static final float NAME = 132, NAME_NARROW = 104, NAME_INSIDE = 140, NAME_OF_ROWS = 220, NAME_OF_ROWS_NARROW = 150, LEAST_NAME = 64;
    private static final float CHIP = 22, SLIDER = 330, LEAST_SLIDER = 120, NAME_FIELD = 260, LEAST_FIELD = 90, LEAST_BAR_FIELD = 130;
    static final float SUBTITLE = 16, SAMPLE = 26;
    private static final float ITEM = 44, SAMPLE_ROW = 60, AROUND = 12, AROUND_ITEM = 8, AROUND_MOD = 20, STACK_GAP = 4;

    final float nameX, nameW;
    final float[] x, w;
    /** The controls stand below the name. */
    final boolean isStacked;
    private final RowData row;
    private final Place place;
    private final Ui ui;
    private final Controls controls;
    /** Between the controls. */
    private final float gap;
    private final boolean isItem, isBar, hasChipFirst;
    /** The control that takes what is left, or -1. */
    private final int wide;

    RowPlan(RowData row, Place place, float width, Ui ui, Controls controls) {
        this.row = row;
        this.place = place;
        this.ui = ui;
        this.controls = controls;
        isItem = place == Place.LIST || place == Place.ORDERED;
        isBar = place == Place.BAR;
        gap = isItem || isBar ? Sizes.NEAR : place == Place.MODS ? PADDING : Sizes.GAP;
        hasChipFirst = place == Place.GRID && !row.controls.isEmpty() && kindOf(0) == Kind.CHIP;
        float right = width - (isBar ? 0 : isItem ? Sizes.NEAR : place == Place.FOOT ? PADDING_FOOT : PADDING);
        nameX = left();
        x = new float[row.controls.size()];
        w = new float[x.length];
        float fixed = 0;
        int widest = -1;
        for (int i = 0; i < x.length; i++) {
            w[i] = i == 0 && hasChipFirst ? CHIP : controls.width(row.controls.get(i), row.id + "/" + i, right - nameX, isBar);
            if (w[i] == 0) widest = i;
            if (i > 0 || !hasChipFirst) fixed += w[i] + gap;
        }
        wide = widest;
        float all = right - nameX, room = all - fixed, name = row.name == null ? 0 : nameWidth(room);
        isStacked = row.name != null && (wide < 0 ? room < leastName() : room - name < (isSlider() ? LEAST_SLIDER : LEAST_FIELD));
        nameW = Math.max(0, isStacked ? all : name);
        if (wide >= 0) widen(isStacked || row.name == null ? room + gap : room - name);
        place(right);
    }

    /** Where the name begins. */
    private float left() {
        float left = row.inside == null ? 0 : ARROW_ROOM;
        switch (place) {
            case BAR:
                return left;
            case ORDERED:
                return left + 4 + GRIP + gap + 2;
            case LIST:
                return left + 12 + CHECK + gap + 2;
            case INSIDE:
                return left + PADDING + LEAD;
            case MODS:
                return left + BEFORE_MOD + MOD_ICON + PADDING;
            case FOOT:
                return left + PADDING_FOOT;
            default:
                return left + PADDING + (hasChipFirst ? CHIP + Sizes.GAP : 0);
        }
    }

    private float nameWidth(float room) {
        if (wide < 0) return room;
        if (!isSlider()) return words() + 1;
        if (place == Place.ROWS) return ui.sizes.narrow ? NAME_OF_ROWS_NARROW : NAME_OF_ROWS;
        return place == Place.INSIDE ? NAME_INSIDE : ui.sizes.narrow ? NAME_NARROW : NAME;
    }

    private float words() { return ui.width(row.name, Weight.STRONG) + iconRoom(); }

    private float leastName() { return Math.min(words(), LEAST_NAME); }

    private void widen(float left) {
        float room = left;
        // Buttons of a bar only keep their icon where the field would get too small.
        for (int i = x.length - 1; isBar && i >= 0 && room < LEAST_BAR_FIELD; i--) {
            Button button = row.controls.get(i) instanceof Button ? (Button) row.controls.get(i) : null;
            if (button == null || button.icon() == null || button.isSmall()) continue;
            float before = w[i];
            w[i] = ui.buttonWidth(null, button.icon(), false);
            room += before - w[i];
        }
        float most = Float.MAX_VALUE;
        boolean isAlone = wide == x.length - 1 && place != Place.ROWS && place != Place.INSIDE && !isStacked;
        if (isSlider() && isAlone) most = SLIDER;
        else if (isBar && wide + 1 < x.length && kindOf(wide + 1) == Kind.CHOICE) most = NAME_FIELD;
        w[wide] = Math.max(0, Math.min(most, room));
    }

    private boolean isSlider() { return kindOf(wide) == Kind.SLIDER; }

    private Kind kindOf(int index) {
        Control control = row.controls.get(index);
        return control instanceof ControlData ? ((ControlData) control).kind : null;
    }

    float iconRoom() { return (row.icon == null && !row.isDisabled()) || place == Place.MODS ? 0 : Sizes.ICON + ICON_GAP; }

    /** Those of a bar stand at the left up to the one that takes what is left, all others at the right. */
    private void place(float right) {
        int first = !isBar ? 0 : wide < 0 ? x.length : wide + 1;
        float at = nameX;
        for (int i = 0; i < first; i++) {
            x[i] = at;
            at += w[i] + gap;
        }
        at = right;
        for (int i = x.length - 1; i >= first; i--) {
            x[i] = at - w[i];
            at = x[i] - gap;
        }
        if (hasChipFirst) x[0] = PADDING;
    }

    /** The room behind its controls that the rows inside of it need for more of them. */
    static float behind(RowData row) {
        int most = row.controls.size();
        for (RowData each : row.inside) most = Math.max(most, each.controls.size());
        return (most - row.controls.size()) * (Sizes.SMALL_BUTTON + Sizes.GAP);
    }

    private float controlsHeight() {
        float high = 0;
        for (Control control : row.controls) high = Math.max(high, Controls.height(control));
        return high;
    }

    float nameExtra() { return (row.subtitle == null ? 0 : SUBTITLE) + (row.sample == null ? 0 : SAMPLE); }

    /** hasLine: a divider is above it. */
    float height(boolean hasLine) {
        if (place == Place.BAR) return Math.max(Writer.LINE, controlsHeight());
        float least = isItem ? ITEM : row.sample != null ? SAMPLE_ROW : ui.sizes.row;
        float name = Writer.LINE + nameExtra(), inside = Math.max(controlsHeight(), name);
        if (isStacked) inside = name + STACK_GAP + controlsHeight();
        if (place == Place.MODS) return Math.max(inside, MOD_ICON) + AROUND_MOD + (hasLine ? 1 : 0);
        return Math.max(least, inside + (isItem ? AROUND_ITEM : AROUND) + (hasLine ? 1 : 0));
    }

    /** Where the line of the name and that of the controls begin, and how high they are. top: below the divider. */
    float nameTop(float top, float h) {
        float nameH = Writer.LINE + nameExtra();
        return isStacked ? top + (h - nameH - STACK_GAP - controlsHeight()) / 2 : top;
    }

    float nameHeight(float h) { return isStacked ? Writer.LINE + nameExtra() : h; }

    float controlTop(float top, float h, float high) {
        if (!isStacked) return top + (h - high) / 2;
        float nameH = Writer.LINE + nameExtra();
        float all = controlsHeight();
        return nameTop(top, h) + nameH + STACK_GAP + (all - high) / 2;
    }
}

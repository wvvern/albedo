// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.internal.page.RowData;

/** Where a row goes, from the top left corner of the rows. */
final class Spot {
    final float x, y, w, h;
    /** Where the controls of the row begin, from its left end. */
    final float column;
    // A row of a list is made when somebody needs it.
    private final RowData list;
    private final int index;
    private final boolean stacked;
    private RowData row;

    Spot(RowData list, int index, boolean stacked, float y, float w, float h, float column) {
        this.list = list;
        this.index = index;
        this.stacked = stacked;
        this.x = 0;
        this.y = y;
        this.w = w;
        this.h = h;
        this.column = column;
    }

    Spot(RowData row, float x, float y, float w, float h, float column) {
        list = null;
        index = 0;
        stacked = false;
        this.row = row;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.column = column;
    }

    RowData row() {
        if (row == null) {
            row = (RowData) list.list.apply(index);
            row.stacked = stacked;
        }
        return row;
    }

    boolean isOfList() { return list != null; }
}

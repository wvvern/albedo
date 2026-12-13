// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Cell;
import dev.albedo.settingsui.api.Swatch;
import dev.albedo.settingsui.api.Text;

public final class CellData implements Cell {
    public final Text name;
    public final Runnable action;
    public boolean chosen, quiet;
    public Swatch swatch;
    public Text note;
    public Drawn drawn;
    public String detail;

    public CellData(Text name, Runnable action) {
        this.name = name;
        this.action = action;
    }

    @Override
    public Cell chosen(boolean now) {
        chosen = now;
        return this;
    }

    @Override
    public Cell swatch(Swatch color) {
        swatch = color;
        return this;
    }

    @Override
    public Cell note(Text text) {
        note = text;
        return this;
    }

    @Override
    public Cell drawn(Drawn picture) {
        drawn = picture;
        return this;
    }

    @Override
    public Cell detail(String technicalName) {
        detail = technicalName;
        return this;
    }

    @Override
    public Cell quiet() {
        quiet = true;
        return this;
    }
}

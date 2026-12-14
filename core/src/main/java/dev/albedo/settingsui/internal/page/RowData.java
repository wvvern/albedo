// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;

public final class RowData implements Row {
    /** Null for a row of controls alone. */
    public final Text name;
    public final List<Control> controls;
    public String id, detail;
    public Icon icon;
    public Runnable open;
    public boolean chosen, quiet, wrong;
    /** Null for a row that nobody opens. */
    public List<RowData> inside;
    public Drawn drawn, sample;
    /** For a mod on the first page: its own icon, whose longer side is as long as this number says, or null. */
    public IntFunction<Image> picture;

    public RowData(Text name, Control... controls) {
        this.name = name;
        this.controls = Collections.unmodifiableList(Arrays.asList(controls));
        this.id = name == null ? "" : idOf(name);
    }

    static String idOf(Text name) { return name.isData() ? name.get() : name.key(); }

    @Override
    public Row id(String name) {
        id = name;
        return this;
    }

    @Override
    public Row icon(Icon before) {
        icon = before;
        return this;
    }

    @Override
    public Row opens(Runnable action) {
        open = action;
        return this;
    }

    @Override
    public Row chosen(boolean now) {
        chosen = now;
        return this;
    }

    @Override
    public Row inside(Row... rows) {
        inside = new ArrayList<>();
        for (Row row : rows) inside.add((RowData) row);
        return this;
    }

    @Override
    public Row detail(String technicalName) {
        detail = technicalName;
        return this;
    }

    @Override
    public Row quiet() {
        quiet = true;
        return this;
    }

    @Override
    public Row wrong() {
        wrong = true;
        return this;
    }

    @Override
    public Row drawn(Drawn picture) {
        drawn = picture;
        return this;
    }

    @Override
    public Row sample(Drawn line) {
        sample = line;
        return this;
    }
}

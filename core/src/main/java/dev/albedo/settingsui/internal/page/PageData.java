// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

public final class PageData implements Page {
    public static final class Tab {
        public final Text name;
        public final int count;
        public final List<String> path;

        Tab(Text name, int count, String[] path) {
            this.name = name;
            this.count = count;
            this.path = Arrays.asList(path);
        }
    }

    public final List<RowData> rows = new ArrayList<>(), beside = new ArrayList<>();
    public final List<Tab> tabs = new ArrayList<>();
    public final List<Button> buttons = new ArrayList<>();
    public List<String> back;
    public Text title;
    public Value<String> titleField;
    public Predicate<String> titleValid;
    public boolean ordered, removable;
    public Runnable up, down, remove;
    public Drawing drawing;
    public Pointer pointer;

    @Override
    public Page add(Row... more) {
        for (Row row : more) rows.add((RowData) row);
        return this;
    }

    @Override
    public Page tab(Text name, String... path) {
        return tab(name, 0, path);
    }

    @Override
    public Page tab(Text name, int count, String... path) {
        tabs.add(new Tab(name, count, path));
        return this;
    }

    @Override
    public Page back(String... path) {
        back = Arrays.asList(path);
        return this;
    }

    @Override
    public Page title(Text text) {
        title = text;
        return this;
    }

    @Override
    public Page title(Value<String> name, Predicate<String> valid) {
        titleField = name;
        titleValid = valid;
        return this;
    }

    @Override
    public Page order(Runnable moveUp, Runnable moveDown) {
        ordered = true;
        up = moveUp;
        down = moveDown;
        return this;
    }

    @Override
    public Page remove(Runnable action) {
        removable = true;
        remove = action;
        return this;
    }

    @Override
    public Page picture(Drawing picture) {
        return picture(picture, null);
    }

    @Override
    public Page picture(Drawing picture, Pointer point) {
        drawing = picture;
        pointer = point;
        return this;
    }

    @Override
    public Page beside(Row... more) {
        for (Row row : more) beside.add((RowData) row);
        return this;
    }

    @Override
    public Page button(Button button) {
        buttons.add(button);
        return this;
    }
}

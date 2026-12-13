// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.page.PageData;
import dev.albedo.settingsui.internal.page.PlaceData;
import dev.albedo.settingsui.internal.page.RowData;
import dev.albedo.settingsui.internal.page.RowData.Kind;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The page with everything that the player changed. It is found again only when the settings are not the same any more. */
final class Changes {
    private final Pages pages;
    private Object settings;
    private List<RowData> rows;
    private int count;

    Changes(Pages pages) {
        this.pages = pages;
    }

    int count(Object now, List<Place> places) {
        if (rows == null || settings != now) {
            rows = find(places);
            settings = now;
            count = (int) rows.stream().filter(RowData::canReset).count();
        }
        return count;
    }

    Page page(Object now, List<Place> places) {
        boolean none = count(now, places) == 0;
        // A mod can keep a row that the player just set back, so that it does not vanish under the mouse.
        if (rows.stream().allMatch(row -> row.kind == Kind.HEADING || row.kind == Kind.NOTE))
            return Page.of(Row.note(Text.of("albedo.ui.no_changes")));
        List<RowData> all = new ArrayList<>(rows);
        Button reset = Button.of(Text.of("albedo.ui.reset_all"), none ? null : () -> {
            for (RowData row : all) if (row.canReset()) row.reset();
        });
        Page page = Page.of(Row.buttons(reset).id("reset_all"));
        for (RowData row : all) page.add(row);
        return page;
    }

    private List<RowData> find(List<Place> places) {
        List<Row> found = new ArrayList<>();
        Set<List<String>> seen = new HashSet<>();
        for (Place each : places) {
            PlaceData place = (PlaceData) each;
            if (place.path.isEmpty() || place.isChanges() || !seen.add(place.path)) continue;
            PageData page = (PageData) pages.page(place.path);
            if (page == null) continue;
            add(found, place.name, place.path, page);
            for (PageData.Tab tab : page.tabs) {
                PageData other = seen.add(tab.path) ? (PageData) pages.page(tab.path) : null;
                if (other != null) add(found, in(place.name, tab.name), tab.path, other);
            }
        }
        List<RowData> rows = new ArrayList<>();
        for (Row each : pages.changes(found)) {
            RowData row = (RowData) each;
            row.word = true;
            row.half = false;
            row.section = row.kind == Kind.HEADING;
            rows.add(row);
        }
        return rows;
    }

    private static Text in(Text place, Text tab) { return Text.of("albedo.ui.place_tab", place.get(), tab.get()); }

    private static void add(List<Row> found, Text name, List<String> path, PageData page) {
        List<RowData> rows = new ArrayList<>();
        addChanged(rows, page.beside);
        addChanged(rows, page.rows);
        if (rows.isEmpty()) return;
        found.add(Row.heading(name).id(String.join("/", path)));
        for (RowData row : rows) {
            // Two pages can have a row with the same name.
            row.id = String.join("/", path) + "/" + row.id;
            found.add(row);
        }
    }

    private static void addChanged(List<RowData> found, List<RowData> rows) {
        for (RowData row : rows) {
            if (row.kind == Kind.FOLD) addChanged(found, row.rows);
            else if (row.canReset()) found.add(row);
        }
    }
}

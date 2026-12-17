// Synced from settings-ui (Apache-2.0).
package dev.albedo.settingsui.api;

import dev.albedo.settingsui.internal.page.RowData;

public interface Row {
    static Row of(Text name, Control... controls) { return new RowData(name, controls); }

    static Row of(String id, Control... controls) { return new RowData(null, controls).id(id); }

    Row id(String id);

    Row icon(Icon icon);

    Row opens(Runnable open);

    Row chosen(boolean chosen);

    Row inside(Row... rows);

    Row detail(String technicalName);

    Row quiet();

    Row wrong();

    Row drawn(Drawn name);

    Row sample(Drawn line);

    interface Drawn {
        Image draw(int size, int room);
    }
}

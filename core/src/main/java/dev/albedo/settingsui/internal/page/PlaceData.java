// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Text;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class PlaceData implements Place {
    public final Text name;
    public final Icon icon;
    public final List<String> path;
    public boolean gap, first;

    public PlaceData(Text name, Icon icon, String[] path) {
        this.name = name;
        this.icon = icon;
        this.path = Collections.unmodifiableList(Arrays.asList(path.clone()));
    }

    @Override
    public Place gap() {
        gap = true;
        return this;
    }

    @Override
    public Place first() {
        first = true;
        return this;
    }
}

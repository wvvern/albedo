// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.page;

import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Swatch;
import dev.albedo.settingsui.api.Text;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class PlaceData implements Place {
    public static final List<String> CHANGES = Collections.singletonList("changes");

    public final Text name;
    // Empty for an action.
    public final List<String> path;
    public final Runnable action;
    public boolean gap, quiet, wrong;
    public Swatch swatch;

    public PlaceData(Text name, String[] path, Runnable action) {
        this.name = name;
        this.path = Collections.unmodifiableList(Arrays.asList(path));
        this.action = action;
    }

    public static Place changes() {
        return new PlaceData(Text.of("albedo.ui.changes"), CHANGES.toArray(new String[0]), null);
    }

    /** The path of the first place that has one. Empty when there is none. */
    public static List<String> first(List<Place> places) {
        for (Place place : places) if (!((PlaceData) place).path.isEmpty()) return ((PlaceData) place).path;
        return Collections.emptyList();
    }

    public boolean isChanges() { return path.equals(CHANGES); }

    @Override
    public Place gap() {
        gap = true;
        return this;
    }

    @Override
    public Place swatch(Swatch color) {
        swatch = color;
        return this;
    }

    @Override
    public Place quiet() {
        quiet = true;
        return this;
    }

    @Override
    public Place wrong() {
        wrong = true;
        return this;
    }
}

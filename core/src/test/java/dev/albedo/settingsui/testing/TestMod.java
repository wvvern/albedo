// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.testing;

import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Settings;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Text;

import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** Mods without settings, for pages that the example mod does not have. */
public final class TestMod {
    private TestMod() {}

    /** A mod with one place. */
    public static InstalledMod mod(Function<List<String>, Page> page) {
        return mod(Collections.singletonList(Place.of(Text.data("a"), Icon.BOX, "a")), page);
    }

    public static InstalledMod mod(List<Place> places, Function<List<String>, Page> page) {
        Store<Integer> store = Store.of(new Settings<Integer>() {
            @Override public Integer now() { return 0; }

            @Override public void show(Integer next) { }

            @Override public boolean keep() { return true; }
        });
        return new InstalledMod() {
            @Override public String id() { return "mod"; }

            @Override public Text name() { return Text.data("Mod"); }

            @Override public Icon icon() { return Icon.BOX; }

            @Override public boolean isOn() { return true; }

            @Override public void turn(boolean on) { }

            @Override
            public Pages pages(Menu menu) {
                return new Pages() {
                    @Override public Store<?> store() { return store; }

                    @Override public List<Place> places() { return places; }

                    @Override public Page page(List<String> path) { return page.apply(path); }
                };
            }
        };
    }
}

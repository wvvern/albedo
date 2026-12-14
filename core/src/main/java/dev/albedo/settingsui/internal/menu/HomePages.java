// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Settings;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;
import dev.albedo.settingsui.internal.meet.Meeting;
import dev.albedo.settingsui.internal.page.PageData;
import dev.albedo.settingsui.internal.page.RowData;
import dev.albedo.settingsui.internal.theme.Theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The first page: the installed mods, the theme and the key of the menu. */
final class HomePages implements Pages, Settings<HomePages.Home> {
    /** Everything that this page changes. */
    static final class Home {
        final Theme theme;
        final String key;
        /** Without the mods that cannot tell. */
        final Map<String, Boolean> on;

        Home(Theme theme, String key, Map<String, Boolean> on) {
            this.theme = theme;
            this.key = key;
            this.on = on;
        }

        Home withTheme(Theme next) { return new Home(next, key, on); }

        Home withKey(String next) { return new Home(theme, next, on); }

        Home with(String mod, boolean isOn) {
            Map<String, Boolean> next = new HashMap<>(on);
            next.put(mod, isOn);
            return new Home(theme, key, next);
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Home)) return false;
            Home home = (Home) other;
            return home.theme == theme && Objects.equals(home.key, key) && home.on.equals(on);
        }

        @Override public int hashCode() { return Objects.hash(theme, key, on); }
    }

    private final Host host;
    private final Store<Home> store = Store.of(this);
    private final ModPictures pictures;
    private Menu menu;

    HomePages(Host host) {
        this.host = host;
        this.pictures = new ModPictures(host::failed);
    }

    Pages in(Menu open) {
        menu = open;
        return this;
    }

    @Override
    public Home now() {
        Map<String, Boolean> on = new HashMap<>();
        for (Meeting.Mod mod : host.meeting.mods()) {
            Boolean isOn = mod.isOn();
            if (isOn != null) on.put(mod.id, isOn);
        }
        return new Home(host.looks.now(), host.game.menuKey(), on);
    }

    @Override
    public void show(Home next) {
        Home now = now();
        host.looks.show(next.theme);
        if (!Objects.equals(now.key, next.key)) host.game.setMenuKey(next.key);
        for (Meeting.Mod mod : host.meeting.mods()) {
            Boolean is = now.on.get(mod.id), wanted = next.on.get(mod.id);
            if (is != null && wanted != null && !is.equals(wanted) && !mod.turn(wanted)) failed(mod);
        }
    }

    private void failed(Meeting.Mod mod) { menu.say(Text.of("albedo.ui.mod_failed", mod.name)); }

    @Override public boolean keep() { return host.looks.keep(); }

    @Override public Store<?> store() { return store; }

    @Override public List<Place> places() { return Collections.emptyList(); }

    @Override
    public Page page(List<String> path) {
        List<Row> mods = new ArrayList<>();
        for (Meeting.Mod mod : host.meeting.mods()) mods.add(row(mod));
        Value<String> key = store.part(home -> home.key, Home::withKey);
        PageData page = (PageData) Page.of(Block.card(mods));
        page.foot = (RowData) Row.of(Text.of("albedo.ui.key"), Control.key(null, key));
        return page;
    }

    /** What the button in the bar at the top opens. */
    Popup themes() {
        Theme now = host.looks.now();
        List<Button> entries = new ArrayList<>();
        for (Theme theme : Theme.ALL) {
            entries.add(Button.of(Text.data(theme.name), () -> store.edit(home -> home.withTheme(theme))).chosen(theme == now));
        }
        return Popup.menu(entries);
    }

    private Row row(Meeting.Mod mod) {
        Button edit = Button.of(Text.of("albedo.ui.edit"), () -> {
            if (!mod.open(host.meeting::openHome)) failed(mod);
        }).icon(Icon.PENCIL);
        Value<Boolean> on = store.part(home -> home.on.get(mod.id), (home, isOn) -> home.with(mod.id, isOn));
        Text name = Text.data(mod.name);
        RowData row = on.get() == null ? new RowData(name, edit) : new RowData(name, Control.toggle(on), edit);
        row.picture = size -> pictures.of(mod, size);
        return row.icon(mod.icon).id(mod.id);
    }
}

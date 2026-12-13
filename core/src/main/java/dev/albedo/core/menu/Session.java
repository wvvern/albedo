package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Value;

import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;

/** What all pages need while the menu of Albedo is open. */
final class Session {
    final Albedo mod;
    final Menu menu;
    final Store<Config> store;
    final Pictures pictures;
    final TextureFilter filter;
    final Owners owners;
    final Drawings drawings;
    /** The profile in use. A change of a built-in one goes into a copy, and the menu says its name. */
    final Value<Profile> profile = new Value<Profile>() {
        @Override public Profile get() { return store.get().activeProfile(); }

        @Override public void set(Profile next) { edit(now -> next); }

        @Override
        public void edit(UnaryOperator<Profile> change) {
            String before = store.get().activeProfileName();
            store.edit(config -> config.withProfile(change.apply(config.activeProfile())));
            String after = store.get().activeProfileName();
            if (!after.equals(before)) menu.say(AlbedoMenu.word("profile.new", after));
        }
    };

    private Profile changed;
    private long changedAt;
    private List<Change> changes;

    Session(Albedo mod, AlbedoMenu album, Menu menu) {
        this.mod = mod;
        this.menu = menu;
        this.store = mod.settings();
        this.pictures = album.pictures;
        this.filter = album.filter;
        this.owners = album.owners;
        this.drawings = new Drawings(this);
    }

    Profile now() { return profile.get(); }

    /** The built-in profile that the open one began as, or null. */
    Profile base() { return Presets.baseOf(now()); }

    void edit(UnaryOperator<Profile> change) { profile.edit(change); }

    /** The newest first. */
    List<Change> changes() {
        Profile now = now();
        long time = mod.changeLog().time();
        if (changes == null || time != changedAt || !now.equals(changed) || !now.name().equals(changed.name())) {
            changes = Collections.unmodifiableList(mod.changeLog().of(now));
            changed = now;
            changedAt = time;
        }
        return changes;
    }

    /** The change of this exception, or null. */
    Change change(Category c, int exception) {
        for (Change each : changes()) if (each.category() == c && each.index() == exception) return each;
        return null;
    }

    /** Takes one change back, also when others were taken back since it was found. */
    void reset(String id) {
        edit(p -> {
            for (Change each : Changes.of(p)) if (each.id().equals(id)) return each.reset(p);
            return p;
        });
    }

    <T> Value<T> value(Setting<T> setting) {
        Value<T> value = profile.part(setting::get, setting::with);
        return new Value<T>() {
            @Override public T get() { return value.get(); }

            @Override public void set(T next) { value.set(next); }

            @Override public T base() { return Changes.base(setting, now()); }

            @Override public void reset() { Session.this.edit(p -> Changes.reset(setting, p)); }
        };
    }
}

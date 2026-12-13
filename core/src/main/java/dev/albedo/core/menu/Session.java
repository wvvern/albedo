package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Value;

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

    <T> Value<T> value(Setting<T> setting) {
        Value<T> value = profile.part(setting::get, setting::with);
        return new Value<T>() {
            @Override public T get() { return value.get(); }

            @Override public void set(T next) { value.set(next); }

            @Override public T base() { return Base.of(setting, now()); }
        };
    }
}

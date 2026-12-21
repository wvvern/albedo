package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Value;

import java.util.function.UnaryOperator;

final class Session {
    final Albedo mod;
    final Menu menu;
    final Store<Config> store;
    final Previews previews;
    final TextureFilter filter;
    final Owners owners;
    final Value<Profile> profile = new Value<Profile>() {
        @Override public Profile get() { return store.get().activeProfile(); }

        @Override public void set(Profile next) { edit(now -> next); }

        @Override
        public void edit(UnaryOperator<Profile> change) {
            String before = store.get().activeProfileName();
            store.edit(config -> {
                Profile current = config.activeProfile(), next = change.apply(current);
                return next.equals(current) ? config : config.withProfile(next).withEnabled(true);
            });
            String after = store.get().activeProfileName();
            if (!after.equals(before)) menu.say(AlbedoMenu.word("profile.new", ProfileNames.of(after)));
        }
    };

    Session(Albedo mod, AlbedoMenu album, Menu menu) {
        this.mod = mod;
        this.menu = menu;
        this.store = mod.settings();
        this.previews = album.previews;
        this.filter = album.filter;
        this.owners = album.owners;
    }

    Profile now() { return profile.get(); }

    Profile base() { return Presets.baseOf(now()); }

    void edit(UnaryOperator<Profile> change) { profile.edit(change); }

    <T> Value<T> value(Setting<T> setting) { return profile.part(setting::get, setting::with).withBase(() -> Base.of(setting, now())); }
}

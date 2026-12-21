package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.CategorySettings;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.ServerRule;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

final class ProfilePages {
    static final String PROFILES = "profiles";
    private static final int MOST_NAME = 32;

    private final Session session;

    ProfilePages(Session session) {
        this.session = session;
    }

    Page page() {
        Config config = session.store.get();
        List<Row> rows = new ArrayList<Row>();
        rows.add(Row.of(word("profile.off")).id("profile.off")
                .chosen(!config.enabled())
                .opens(() -> session.store.edit(now -> now.withEnabled(false))));
        for (Profile p : config.profiles().values()) {
            String name = p.name();
            List<Button> more = new ArrayList<Button>();
            boolean own = !Config.isBuiltIn(name);
            if (own) {
                more.add(Button.opens(word("rename"), () -> Popup.askChecked(word("rename"), word("name_hint"), name, to -> rename(name, to)))
                        .icon(Icon.PENCIL));
            }
            more.add(Button.of(word("copy"), () -> session.store.edit(now -> copied(now, name))).icon(Icon.COPY));
            more.add(Button.of(word("profile.export"), () -> export(p)).icon(Icon.SHARE));
            if (own) more.add(Button.of(word("delete"), () -> delete(name)).icon(Icon.TRASH).red().gap());
            Button menuButton = Button.more(more.toArray(new Button[0]));
            Row row = own ? Row.of(ProfileNames.of(name), menuButton)
                    : Row.of(ProfileNames.of(name), Control.word(word("profile.built_in")), menuButton).italic();
            rows.add(row.id("profile/" + name)
                    .chosen(config.enabled() && name.equals(config.activeProfileName()))
                    .opens(() -> session.store.edit(now -> now.withState(new Config.State(true, name)))));
        }
        Popup paste = Popup.pasteChecked(word("profile.import"), word("profile.paste"), this::load);
        return Page.of(Block.list(rows)).bottom(Block.bar(Button.of(word("profile.add"), this::add).icon(Icon.PLUS),
                Button.opens(word("profile.import"), () -> paste).icon(Icon.IMPORT)));
    }

    private Text rename(String from, String to) {
        String name = Config.normalizeName(to);
        if (name.isEmpty()) return word("name_empty");
        if (name.length() > MOST_NAME) return word("name_long", MOST_NAME);
        session.store.edit(now -> now.withRenamedProfile(from, name));
        return null;
    }

    private static Config copied(Config config, String from) {
        String name = config.freeProfileName(from + ProfileNames.COPY);
        return config.withProfile(config.profiles().get(from).renamed(name)).withState(new Config.State(true, name));
    }

    private void add() {
        session.store.edit(config -> {
            String name = config.freeProfileName(Config.normalizeName(word("profile.my").get()));
            return config.withProfile(new Profile(name, Collections.<Category, CategorySettings>emptyMap(), Profile.defaultToggles()))
                    .withState(new Config.State(true, name));
        });
    }

    private void delete(String name) {
        session.store.edit(config -> without(config, name));
        session.menu.sayWithUndo(word("deleted", name));
    }

    private static Config without(Config config, String name) {
        Profile base = Presets.baseOf(config.profiles().get(name));
        String after = base == null ? Config.defaults().activeProfileName() : base.name();
        Config next = config.activeProfileName().equals(name) ? config.withActiveProfile(after) : config;
        for (ServerRule rule : config.servers().values()) if (name.equals(rule.profile())) next = next.withServer(rule.withProfile(after));
        return next.withoutProfile(name);
    }

    private void export(Profile p) {
        try {
            session.mod.exportProfile(p);
            session.menu.say(word("profile.exported", ProfileNames.of(p.name())));
        } catch (IOException e) {
            session.mod.platform().warn("Cannot export the profile", e);
            session.menu.say(word("profile.not_exported"));
        }
    }

    private Text load(String text) {
        try {
            if (text.trim().isEmpty()) throw new IllegalArgumentException("empty");
            Profile profile = session.mod.importProfile(text);
            session.store.edit(config -> config.withImportedProfile(profile).withEnabled(true));
            return null;
        } catch (IllegalArgumentException e) {
            return word("profile.no_profile");
        }
    }
}

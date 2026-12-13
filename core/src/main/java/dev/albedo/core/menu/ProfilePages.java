package dev.albedo.core.menu;

import dev.albedo.core.config.Config;
import dev.albedo.core.config.Presets;
import dev.albedo.core.config.Profile;
import dev.albedo.core.config.ServerRule;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Cell;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.UnaryOperator;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The profiles, and which one each server has. */
final class ProfilePages {
    static final String PROFILES = "profiles", SERVERS = "servers";
    private static final int MOST_NAME = 32, NAME_WIDTH = 100;
    /** In place of a profile, for a server where the mod is off. */
    private static final String OFF = "";

    private final Session session;
    private final Value<String> typed = Value.of("");

    ProfilePages(Session session) {
        this.session = session;
    }

    Page page(boolean servers) {
        Page page = Page.of().tab(word("profiles"), PROFILES).tab(word("servers"), PROFILES, SERVERS);
        return servers ? servers(page) : profiles(page);
    }

    private Page profiles(Page page) {
        Config config = session.store.get();
        Collection<String> yours = config.userProfiles().keySet();
        String name = config.activeProfileName();
        Button copy = Button.of(word("profile.copy"), () -> session.store.edit(ProfilePages::copied));
        if (Config.isBuiltIn(name)) {
            page.beside(Row.buttons(copy));
        } else {
            Value<String> rename = session.store.part(Config::activeProfileName,
                    (now, text) -> now.withRenamedProfile(now.activeProfileName(), text));
            page.beside(Row.field(word("profile.name"), rename, text -> fits(config, name, text)),
                    Row.buttons(copy, Button.of(word("profile.delete"), () -> session.store.edit(ProfilePages::withoutActive)).red()));
        }
        if (!yours.isEmpty()) page.add(cells("profiles.yours", yours));
        List<String> builtIn = new ArrayList<String>(config.profiles().keySet());
        builtIn.removeAll(yours);
        return page.add(cells("profiles.built_in", builtIn).section()).picture(session.drawings.profile())
                .button(Button.of(word("profile.export"), this::export)).button(Button.of(word("profile.import"), this::load));
    }

    private Row cells(String id, Collection<String> names) {
        String now = session.store.get().activeProfileName();
        List<Cell> cells = new ArrayList<Cell>();
        for (String name : names) {
            cells.add(Cell.of(Text.data(name), () -> session.store.edit(config -> config.withActiveProfile(name))).chosen(name.equals(now)));
        }
        return Row.cells(word("profiles"), cells).id(id).columns(2, NAME_WIDTH).plain();
    }

    private static boolean fits(Config config, String from, String text) {
        String name = Config.normalizeName(text);
        return !name.isEmpty() && name.length() <= MOST_NAME && (name.equals(from) || config.freeProfileName(name).equals(name));
    }

    private static Config copied(Config config) {
        String name = config.freeProfileName(config.activeProfileName() + "-copy");
        return config.withProfile(config.activeProfile().renamed(name)).withActiveProfile(name);
    }

    /** The profile that it began as comes after it, also on the servers that had it. */
    private static Config withoutActive(Config config) {
        Profile gone = config.activeProfile(), base = Presets.baseOf(gone);
        Config next = config.withActiveProfile(base == null ? Config.defaults().activeProfileName() : base.name());
        for (ServerRule rule : config.servers().values()) {
            if (gone.name().equals(rule.profile())) next = next.withServer(rule.withProfile(next.activeProfileName()));
        }
        return next.withoutProfile(gone.name());
    }

    private void export() {
        try {
            session.mod.exportProfile(session.now());
            session.menu.say(word("profile.exported"));
        } catch (IOException e) {
            session.mod.platform().warn("Cannot export the profile", e);
            session.menu.say(word("profile.not_exported"));
        }
    }

    private void load() {
        String text = session.mod.platform().clipboard();
        try {
            if (text == null || text.trim().isEmpty()) throw new IllegalArgumentException("empty");
            Profile profile = session.mod.importProfile(text);
            session.store.edit(config -> config.withImportedProfile(profile));
            session.menu.say(word("profile.imported", session.store.get().activeProfileName()));
        } catch (IllegalArgumentException e) {
            session.menu.say(word("profile.no_profile"));
        }
    }

    // ---- servers

    private Page servers(Page page) {
        Config config = session.store.get();
        String here = session.mod.server(), host = ServerRule.host(typed.get());
        boolean offersHere = typed.get().isEmpty() && here != null && config.serverRule(here) == null;
        page.add(Row.filter(word("server.hint"), typed).id("server").enter(this::addTyped).with(
                offersHere ? Button.of(word("server.add_here", here), () -> add(here))
                        : Button.of(word("server.add"), host.isEmpty() ? null : this::addTyped)));
        List<String> names = new ArrayList<String>(config.profiles().keySet());
        names.add(OFF);
        boolean first = true;
        for (ServerRule rule : config.servers().values()) {
            String server = rule.server();
            Row row = Row.dropdown(Text.data(server), profileOn(rule), names, name -> name.equals(OFF) ? word("server.off") : Text.data(name))
                    .id("server/" + server).remove(() -> editRules(now -> now.withoutServer(server)));
            page.add(first ? row.section() : row);
            first = false;
        }
        return page;
    }

    private Value<String> profileOn(ServerRule rule) {
        Value<Config> rules = new Value<Config>() {
            @Override public Config get() { return session.store.get(); }

            @Override public void set(Config next) { editRules(now -> next); }
        };
        return rules.part(config -> {
            ServerRule now = config.servers().get(rule.server());
            return now == null || now.profile() == null ? OFF : now.profile();
        }, (config, name) -> config.withServer(rule.withProfile(name.equals(OFF) ? null : name)));
    }

    private void editRules(UnaryOperator<Config> change) {
        session.store.edit(now -> session.mod.withRuledState(change.apply(now)));
    }

    private void addTyped() {
        String host = ServerRule.host(typed.get());
        if (!host.isEmpty()) add(host);
    }

    private void add(String server) {
        editRules(config -> config.servers().containsKey(ServerRule.host(server)) ? config
                : config.withServer(new ServerRule(server, config.activeProfileName())));
        typed.set("");
    }
}

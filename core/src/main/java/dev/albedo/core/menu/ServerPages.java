package dev.albedo.core.menu;

import dev.albedo.core.config.Config;
import dev.albedo.core.config.ServerRule;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** Which profile each server has. */
final class ServerPages {
    static final String SERVERS = "servers";
    /** In place of a profile, for a server where the mod is off. */
    private static final String OFF = "";

    /** A row keeps what the player types, also while it is empty or the address of another row, and then it stands for no server. */
    private static final class Line {
        final int id;
        String text, profile;

        Line(int id, String text, String profile) {
            this.id = id;
            this.text = text;
            this.profile = profile;
        }
    }

    private final Session session;
    private final List<Line> lines = new ArrayList<Line>();
    private int made;

    ServerPages(Session session) {
        this.session = session;
    }

    Page page() {
        follow(session.store.get());
        List<String> names = new ArrayList<String>(session.store.get().profiles().keySet());
        names.add(OFF);
        List<Row> rows = new ArrayList<Row>();
        for (Line line : lines) {
            rows.add(Row.of(id(line), Control.field(word("server.hint"), address(line)),
                    Control.picker(profile(line), names, name -> name.equals(OFF) ? word("server.off") : Text.data(name)),
                    Button.of(word("delete"), () -> remove(line)).small(Icon.TRASH)));
        }
        List<Block> blocks = new ArrayList<Block>();
        SettingRows.addCard(blocks, rows);
        blocks.add(Block.bar("add", Button.of(word("server.add"), this::add).icon(Icon.PLUS)));
        return Page.of(blocks);
    }

    private static String id(Line line) { return "server/" + line.id; }

    private static String host(Line line) { return ServerRule.host(line.text); }

    /** Takes over what Undo, the file, or the page of the profiles changed. */
    private void follow(Config config) {
        for (Line line : lines) {
            if (line.profile != null && !config.profiles().containsKey(line.profile)) line.profile = config.activeProfileName();
        }
        List<String> seen = new ArrayList<String>();
        for (Iterator<Line> i = lines.iterator(); i.hasNext();) {
            Line line = i.next();
            String host = host(line);
            ServerRule rule = config.servers().get(host);
            if (host.isEmpty() || seen.contains(host)) continue;
            if (rule == null) i.remove();
            else line.profile = rule.profile();
            seen.add(host);
        }
        for (ServerRule rule : config.servers().values()) {
            if (!seen.contains(rule.server())) lines.add(new Line(made++, rule.server(), rule.profile()));
        }
    }

    /** The first line with an address is the one that counts. */
    private void save() {
        session.store.edit(now -> {
            Config next = now;
            for (String server : now.servers().keySet()) next = next.withoutServer(server);
            for (Line line : lines) {
                String host = host(line);
                if (!host.isEmpty() && !next.servers().containsKey(host)) next = next.withServer(new ServerRule(host, line.profile));
            }
            return session.mod.withRuledState(next);
        });
    }

    private Value<String> address(Line line) {
        return new Value<String>() {
            @Override public String get() { return line.text; }

            @Override
            public void set(String next) {
                line.text = next;
                save();
            }
        };
    }

    private Value<String> profile(Line line) {
        return new Value<String>() {
            @Override public String get() { return line.profile == null ? OFF : line.profile; }

            @Override
            public void set(String next) {
                line.profile = next.equals(OFF) ? null : next;
                save();
            }
        };
    }

    private void remove(Line line) {
        lines.remove(line);
        save();
    }

    /** The first one is the server that the player is on. */
    private void add() {
        Config config = session.store.get();
        String here = session.mod.server();
        boolean isNew = here != null && config.serverRule(here) == null;
        Line line = new Line(made++, isNew ? here : "", config.activeProfileName());
        lines.add(line);
        if (isNew) save();
        session.menu.edit(id(line));
    }
}

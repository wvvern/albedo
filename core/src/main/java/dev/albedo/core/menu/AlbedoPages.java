package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Config;
import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Text;

import java.util.Arrays;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

final class AlbedoPages implements Pages {
    private static final String TEAMS = "teams", WORLD = "world", KEYS = "keys";

    private final Session session;
    private final SettingRows rows;
    private final LookPages looks;
    private final ExceptionPages exceptions;
    private final SkyPages skies;
    private final ProfilePages profiles;
    private final ServerPages servers;

    AlbedoPages(Session session) {
        this.session = session;
        rows = new SettingRows(session);
        looks = new LookPages(session);
        exceptions = new ExceptionPages(session, looks);
        skies = new SkyPages(session);
        profiles = new ProfilePages(session);
        servers = new ServerPages(session);
    }

    @Override public Store<?> store() { return session.store; }

    @Override
    public List<Place> places() {
        return Arrays.asList(
                Place.of(word("profiles"), Icon.USER, ProfilePages.PROFILES),
                Place.of(word("servers"), Icon.SERVER, ServerPages.SERVERS),
                look(Category.BLOCKS, Icon.BOX).first().gap(),
                look(Category.ITEMS, Icon.SWORD),
                look(Category.PARTICLES, Icon.SPARKLES),
                look(Category.ENTITIES, Icon.GHOST),
                look(Category.PLAYERS, Icon.USERS),
                Place.of(word("place.sky"), Icon.CLOUD, SkyPages.SKY).gap(),
                Place.of(word("world"), Icon.GLOBE, WORLD),
                Place.of(word("keys"), Icon.KEYBOARD, KEYS).gap());
    }

    private static Place look(Category c, Icon icon) { return Place.of(Text.of(Places.text(c)), icon, Places.id(c)); }

    @Override
    public Page page(List<String> path) {
        switch (path.get(0)) {
            case ProfilePages.PROFILES: return profiles.page();
            case ServerPages.SERVERS: return servers.page();
            case SkyPages.SKY: return skies.page(path);
            case WORLD:
                return Page.of(rows.card("world.fullbright", "world.shading", "world.shadows", "world.foliage"),
                        rows.card("world.armor", "world.cape", "world.nameTags"),
                        rows.card("world.titles", "world.actionBar", "world.bossBars", "world.scoreboard"));
            case KEYS:
                return Page.of(Block.card(key(Config.KeyBinds.Action.TOGGLE, "key.toggle"),
                        key(Config.KeyBinds.Action.CYCLE_PROFILE, "key.cycle_profile")));
            default: return look(Places.byId(path.get(0)), path);
        }
    }

    private Page look(Category place, List<String> path) {
        String tab = path.size() > 1 ? path.get(1) : "";
        boolean excepts = tab.equals(ExceptionPages.EXCEPTIONS);
        if (excepts && path.size() > 2) return exceptions.page(place, path.get(2));
        Category c = tab.isEmpty() ? place : Places.byId(tab);
        Page page = excepts ? exceptions.list(place) : tab.equals(TEAMS) ? looks.teams() : c == null ? null : looks.page(c);
        if (page == null) return null;
        for (Category each : Places.together(place)) page.tab(Text.of(Places.text(each)), Places.path(each).toArray(new String[0]));
        if (place == Category.PLAYERS) page.tab(word("teams"), Places.id(place), TEAMS);
        int groups = 0;
        for (Category each : Places.together(place)) groups += session.now().get(each).rules().size();
        Text label = groups > 0 ? word("exceptions.count", groups) : word("exceptions");
        return page.sideTab(label, Places.id(place), ExceptionPages.EXCEPTIONS);
    }

    private Row key(Config.KeyBinds.Action action, String name) {
        return Row.of(word(name), Control.key(AlbedoMenu.useOf(action), AlbedoMenu.key(session.mod, action))).id(name);
    }
}

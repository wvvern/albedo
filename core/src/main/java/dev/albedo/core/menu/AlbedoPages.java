package dev.albedo.core.menu;

import dev.albedo.core.Category;
import dev.albedo.core.config.Config;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.albedo.core.menu.AlbedoMenu.word;

/** The list at the side, and which page each path opens. */
final class AlbedoPages implements Pages {
    private static final String WORLD = "world", KEYS = "keys";
    private static final List<Category> LOOKS = Arrays.asList(Category.BLOCKS, Category.ITEMS, Category.PARTICLES, Category.ENTITIES,
            Category.PLAYERS);

    private final Session session;
    private final SettingRows rows;
    private final LookPages looks;
    private final ExceptionPages exceptions;
    private final SkyPages skies;
    private final ProfilePages profiles;

    AlbedoPages(Session session) {
        this.session = session;
        rows = new SettingRows(session);
        looks = new LookPages(session);
        exceptions = new ExceptionPages(session, looks);
        skies = new SkyPages(session);
        profiles = new ProfilePages(session);
    }

    @Override public Store<?> store() { return session.store; }

    @Override
    public List<Place> places() {
        List<Place> places = new ArrayList<Place>();
        places.add(Place.of(word("profiles"), ProfilePages.PROFILES));
        for (Category c : LOOKS) {
            Place place = Place.of(Text.of(Places.text(c)), Places.id(c)).swatch(looks.swatch(c));
            places.add(c == Category.BLOCKS || c == Category.ENTITIES ? place.gap() : place);
        }
        places.add(Place.of(word("place.sky"), SkyPages.SKY).swatch(skies.swatch()).gap());
        places.add(Place.of(word("world"), WORLD));
        places.add(Place.of(word("keys"), KEYS).gap());
        return places;
    }

    @Override
    public Page page(List<String> path) {
        String place = path.isEmpty() ? "" : path.get(0), tab = path.size() > 1 ? path.get(1) : "";
        switch (place) {
            case ProfilePages.PROFILES: return profiles.page(tab.equals(ProfilePages.SERVERS));
            case SkyPages.SKY: return skies.page(path);
            case WORLD: return world();
            case KEYS:
                return Page.of(key(Config.KeyBinds.Action.TOGGLE, "key.toggle"), key(Config.KeyBinds.Action.CYCLE_PROFILE, "key.cycle_profile"));
            default:
                Category c = Places.byId(place);
                return c == null || !LOOKS.contains(c) ? null : look(c, tab, path);
        }
    }

    private Page look(Category place, String tab, List<String> path) {
        if (tab.equals(LookPages.EXCEPTIONS)) {
            if (path.size() < 4) return exceptions.list(place);
            return exceptions.page(Places.byId(path.get(2)), Integer.parseInt(path.get(3)));
        }
        if (place == Category.PLAYERS) {
            return (tab.equals(LookPages.TEAMS) ? looks.teams() : looks.page(place))
                    .tab(Text.of(Places.text(place)), Places.id(place)).tab(word("teams"), Places.id(place), LookPages.TEAMS);
        }
        Category c = tab.isEmpty() ? place : Places.byId(tab);
        if (c == null) return null;
        Page page = looks.page(c);
        if (place == Category.BLOCKS) for (Category each : Places.together(place)) page.tab(Text.of(Places.text(each)), path(each));
        return page;
    }

    private static String[] path(Category c) { return Places.path(c).toArray(new String[0]); }

    private Page world() {
        Page page = Page.of().picture(session.drawings.world());
        for (Setting<?> s : ProfileSettings.on(Arrays.asList(WORLD))) {
            Row row = rows.row(s).half();
            page.add(s.text().endsWith(".name_tags") || s.text().endsWith(".scoreboard") ? row.section() : row);
        }
        return page;
    }

    private Row key(Config.KeyBinds.Action action, String name) {
        return Row.key(word(name), AlbedoMenu.useOf(action), AlbedoMenu.key(session.mod, action));
    }
}

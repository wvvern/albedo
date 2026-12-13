// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.harness;

import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Cell;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Settings;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Swatch;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** An example mod that shows every part of the menu in every state, for the tests and the walk. Its keys are its words. */
public final class Gallery implements InstalledMod {
    private static final List<String> STYLES = Arrays.asList("Vanilla", "Tint", "Flat", "One color", "Hide");
    private static final List<String> FONTS = Arrays.asList("Inter", "Noto Serif", "A font with a very long name Semibold Condensed", "Iosevka",
        "Rubik");
    private static final List<String> PROFILES = IntStream.rangeClosed(1, 100)
        .mapToObj(i -> i % 10 == 5 ? "a-profile-with-a-long-name-" + i : "Profile " + i).collect(Collectors.toList());
    private static final int SOUNDS = 1900, WHITE = 0xFFFFFFFF;
    private static final List<String> FAMILIES = Arrays.asList("Footsteps", "Breaking, placing", "Hits", "Explosions", "Pickups, experience",
        "Note blocks", "Doors, chests", "Pistons, buttons", "Anvils", "Portals", "Villagers", "Dragon, Wither", "Rain, thunder", "Music");

    private final String id;
    private final String name;
    private Map<String, Object> state = new HashMap<>();
    private boolean on = true;
    private final Map<Integer, Image> names = new HashMap<>();
    /** For tests. */
    public boolean canSave = true, failsToTurn;
    public int kept, left, asked;

    private final Store<Map<String, Object>> store = Store.of(new Settings<Map<String, Object>>() {
        @Override public Map<String, Object> now() { return state; }

        @Override public void show(Map<String, Object> next) { state = next; }

        @Override
        public boolean keep() {
            kept++;
            return canSave;
        }

        @Override public void left() { left++; }
    });

    public Gallery(String id, String name) {
        this.id = id;
        this.name = name;
    }

    @Override public String id() { return id; }

    @Override public Text name() { return Text.of(name); }

    @Override public boolean isOn() { return on; }

    @Override
    public void turn(boolean next) {
        if (failsToTurn) throw new IllegalStateException("cannot turn");
        on = next;
    }

    @Override public Pages pages(Menu menu) { return new All(menu); }

    @Override
    public Map<Text, String> keys() {
        Map<Text, String> keys = new LinkedHashMap<>();
        keys.put(Text.of(name + " on, off"), value("key", "key.keyboard.f6").get());
        keys.put(Text.of("Next profile"), value("next key", "key.keyboard.f7").get());
        return keys;
    }

    /** One setting by its name. */
    @SuppressWarnings("unchecked")
    public <T> Value<T> value(String key, T usual) {
        Value<T> value = store.part(all -> all.containsKey(key) ? (T) all.get(key) : usual, (all, next) -> {
            Map<String, Object> with = new HashMap<>(all);
            if (next != null && next.equals(usual)) with.remove(key);
            else with.put(key, next);
            return with;
        });
        return value.withBase(() -> usual);
    }

    private Text word(String text) { return Text.of(text); }

    private static Page page(Row... rows) { return Page.of(rows); }

    private final class All implements Pages {
        private final Menu menu;
        private final Value<String> filter = Value.of(""), address = Value.of("");
        private boolean plays;

        All(Menu menu) {
            this.menu = menu;
        }

        @Override public Store<?> store() { return store; }

        @Override
        public List<Place> places() {
            return Arrays.asList(
                Place.of(word("Profiles"), "profiles"),
                Place.of(word("Blocks"), "blocks").gap().swatch(Swatch.of(value("blocks color", 0xFF1E88E5).get())),
                Place.of(word("Items"), "items").swatch(Swatch.EMPTY),
                Place.of(word("Mobs"), "mobs").swatch(Swatch.HIDDEN),
                Place.of(word("Sky"), "sky").gap(),
                Place.of(word("World"), "world"),
                Place.of(word("Font"), "font").wrong(),
                Place.of(word("+ Add a font"), "add").quiet(),
                Place.of(word("Sounds"), "sounds").gap(),
                Place.of(word("All"), "all"),
                Place.changes().gap(),
                Place.of(word("Keys"), "keys"));
        }

        @Override
        public Page page(List<String> path) {
            asked++;
            switch (path.get(0)) {
                case "profiles":
                    return path.size() > 1 ? tabs(servers()) : tabs(profiles());
                case "blocks":
                    return path.size() > 1 ? exceptions() : blocks();
                case "items":
                    return picker();
                case "mobs":
                    return broken();
                case "sky":
                    return sky(path);
                case "world":
                    return world();
                case "font":
                    return font(path.size() > 1);
                case "add":
                    return Gallery.page(Row.filter(word("Filter"), filter).id("filter"), Row.note(word("No fonts")));
                case "sounds":
                    return sounds();
                case "all":
                    return all();
                case "keys":
                    return Page.of(
                        Row.key(word("On, off"), word(name + " on, off"), value("key", "key.keyboard.f6")),
                        Row.key(word("Next profile"), word("Next profile"), value("next key", "key.keyboard.f7")),
                        Row.choice(word("Server icons"), value("icons", "Keep"), Arrays.asList("Keep", "Replace"), Text::of).section());
                default:
                    return null;
            }
        }

        private Page broken() {
            if (Boolean.TRUE.equals(state.get("mobs fail"))) throw new IllegalStateException("a page that fails");
            return Gallery.page(
                Row.problem(word("Did not load")).with(Button.of(word("Try again"), () -> menu.say(Text.of("Still not")))),
                Row.problem(word("Not found")).id("gone"), Row.note(word("No sound")), Row.fact(word("Characters"), Text.data("U+3040-30FF")));
        }

        private Page tabs(Page page) {
            return page.tab(word("Profiles"), "profiles").tab(word("Servers"), 2, "profiles", "servers");
        }

        private Page profiles() {
            Value<String> profile = value("profile", "pastel");
            return Gallery.page(
                cells("Yours", profile, Arrays.asList("my-own", "my-own-2")).plain(),
                cells("Built in", profile, Arrays.asList("pastel", "october", "blue-hour", "quake", "quake-white", "bedwars", "woodblock", "night",
                    "a-profile-with-a-long-name", "glass", "ink", "paper", "lines", "neon")).plain().section())
                .picture(picture(0.5625f))
                .beside(
                    Row.field(word("Name"), value("rename", "my-own"), text -> !text.trim().isEmpty()),
                    Row.buttons(Button.of(word("Copy"), () -> menu.say(Text.of("Copied"))),
                        Button.of(word("Delete"), () -> profile.set("pastel")).red()))
                .button(Button.of(word("Export"), () -> menu.say(Text.of("Saved and copied"))))
                .button(Button.of(word("Import"), () -> menu.say(Text.of("No profile on the clipboard"))));
        }

        private Row cells(String title, Value<String> chosen, List<String> names) {
            List<Cell> cells = new ArrayList<>();
            for (String each : names) cells.add(Cell.of(Text.data(each), () -> chosen.set(each)).chosen(each.equals(chosen.get())));
            return Row.cells(word(title), cells).columns(2, 100);
        }

        private Page servers() {
            String typed = address.get().trim();
            List<Cell> cells = new ArrayList<>();
            for (String each : STYLES) cells.add(Cell.of(Text.data(each), () -> menu.say(Text.of(each))));
            return Gallery.page(
                Row.filter(Text.data("hypixel.net"), address).id("address")
                    .with(Button.of(word("Add"), typed.isEmpty() ? null : () -> menu.say(Text.data(typed)))),
                Row.dropdown(Text.data("mc.example.net"), value("server profile", "Profile 1"), PROFILES, Text::data)
                    .remove(() -> menu.say(Text.of("Removed"))).section());
        }

        private Page blocks() {
            Value<String> style = value("blocks style", "Tint");
            Value<Integer> color = value("blocks color", 0xFF1E88E5);
            return Page.of(
                Row.choice(word("Style"), style, STYLES, Text::of),
                Row.color(word("Color"), color),
                Row.link(word("Exceptions"), () -> menu.go("blocks", "own")).value(Text.number(28)),
                Row.more(
                    Row.slider(word("Texture detail"), value("detail", 100), 0, 100).shown(Text::percent),
                    Row.slider(word("Original shading"), value("shading", 0), 0, 100).shown(Text::percent),
                    Row.slider(word("Outline"), value("outline", 20), 0, 100).shown(Text::percent),
                    Row.color(word("Outline color"), value("outline color", 0x80FFFFFF)).opacity(),
                    Row.slider(word("Contrast"), value("contrast", 0), -100, 100).shown(Text::signed),
                    Row.toggle(word("See-through"), value("see-through", false)).half(),
                    Row.toggle(word("Connected"), value("connected", true)).half()))
                .picture(picture(0.3f));
        }

        private Page exceptions() {
            return Gallery.page(
                Row.buttons(Button.of(word("New exception"), () -> menu.go("items")), Button.of(word("Remove all"), null)),
                Row.link(Text.data("Wool"), () -> menu.say(Text.of("Wool"))).value(word("16 textures")).swatch(Swatch.of(0xE53935)).section()
                    .changed(true, () -> menu.say(Text.of("Back"))),
                Row.link(Text.data("Glass"), () -> menu.say(Text.of("Glass"))).value(word("2 textures")).swatch(Swatch.HIDDEN),
                Row.link(word("Removed"), null).value(word("Removed")))
                .back("blocks").title(word("Exceptions"));
        }

        private Page picker() {
            List<Cell> cells = new ArrayList<>();
            for (int i = 0; i < 120; i++) {
                String each = "Texture " + (i + 1);
                if (!each.toLowerCase().contains(filter.get().toLowerCase())) continue;
                Cell cell = Cell.of(Text.data(each), () -> value("texture", "").set(each)).swatch(Swatch.of(i * 0x2F1B07));
                cell.chosen(each.equals(value("texture", "").get())).note(i % 5 == 0 ? Text.data("Wool") : null);
                cells.add(cell.detail("block/texture_" + i));
            }
            return Gallery.page(
                Row.filter(word("Filter"), filter).id("filter"),
                cells.isEmpty() ? Row.note(word("No texture")) : Row.cells(word("Textures"), cells).columns(3, 145))
                .title(value("group name", "New"), text -> !text.trim().isEmpty()).order(null, () -> menu.say(Text.of("Down")))
                .remove(() -> menu.go("blocks")).back("blocks", "own");
        }

        private Page sky(List<String> path) {
            Value<Double> turn = value("turn", 0.25), height = value("height", 0.5);
            String tab = path.size() > 1 ? path.get(1) : "";
            return Page.of(
                cells("Ready-made skies", value("sky", "Vanilla"),
                    Arrays.asList("Vanilla", "One color", "Milky Way", "Aurora", "Nebula", "Crystal"))
                    .columns(5, 98).changed(!value("sky", "Vanilla").get().equals("Vanilla"), () -> value("sky", "Vanilla").set("Vanilla")),
                Row.toggle(word("Sun, moon, stars"), value("sun", true)).half().section(),
                Row.toggle(word("Dark at night"), value("night" + tab, false)).half(),
                Row.slider(word("Star trails"), value("trails", 0), 0, 90).shown(Text::degrees))
                .picture(new PointPicture(turn, height), (x, y) -> {
                    turn.set((double) x);
                    height.set((double) y);
                })
                .tab(word("Sky"), "sky").tab(word("Layers"), "sky", "layers")
                .tab(word("Motion"), "sky", "motion").tab(word("Weather"), "sky", "weather");
        }

        private Page world() {
            List<Row> rows = new ArrayList<>();
            for (String each : Arrays.asList("Shadows", "Shading", "Full brightness", "Plants", "Capes", "Armor", "Names", "Boss bar", "Titles",
                "Action bar", "Scoreboard", "Fire overlay")) {
                Row row = Row.toggle(word(each), value(each, true)).half();
                rows.add(each.equals("Names") ? row.section() : row);
            }
            return Page.of(rows).picture(picture(0.25f));
        }

        private Page font(boolean second) {
            Page page;
            if (second) {
                List<Cell> cells = new ArrayList<>();
                for (String each : FONTS) {
                    Cell cell = Cell.of(Text.data(each), () -> value("font", "Inter").set(each)).chosen(each.equals(value("font", "Inter").get()));
                    cells.add(each.equals("Rubik") ? cell.drawn(this::drawnName) : cell);
                }
                page = Gallery.page(
                    Row.filter(word("Filter"), filter).id("filter").with(Button.of(word("Open folder"), () -> menu.say(Text.of("config/fonts"))),
                        Button.of(word("Rescan"), () -> menu.say(Text.of("5 fonts")))),
                    Row.cells(word("Font"), cells).columns(3, 145));
            } else {
                page = Gallery.page(
                    Row.choice(word("Style"), value("face", "Regular"), Arrays.asList("Thin", "Light", "Regular", "Medium", "Semibold", "Bold",
                        "Black", "Italic", "Bold Italic"), Text::data),
                    Row.slider(word("Size"), value("size", 9d), 5, 16, 0.5),
                    Row.slider(word("Weight"), value("weight", 0), -100, 100).shown(Text::signed),
                    Row.color(word("Color"), value("font color", WHITE)),
                    Row.more(Row.slider(word("Slant"), value("slant", 0), -20, 20).shown(Text::signed),
                        Row.slider(word("Shadow"), value("shadow", 50), 0, 100).shown(Text::percent)).open());
            }
            return page.picture(sample()).tab(word("Style"), "font").tab(word("Font"), "font", "font")
                .order(() -> menu.say(Text.of("Up")), null).remove(() -> menu.say(Text.of("Removed")));
        }

        /** Stripes that fade to the right. */
        private Image drawnName(int scale, int room) {
            return names.computeIfAbsent(scale, each -> {
                int[] argb = new int[60 * each * 9 * each];
                for (int i = 0; i < argb.length; i++) {
                    int x = i % (60 * each) / each;
                    argb[i] = x % 4 == 3 ? 0xFFFFFF : 255 - x * 3 << 24 | 0xFFFFFF;
                }
                return new Image(60 * each, 9 * each, argb);
            });
        }

        private Row level(String title, int usual) {
            return Row.slider(word(title), value("level " + title, usual), 0, 100).shown(Text::percent).mute(value("mute " + title, false)).id(title);
        }

        private Page sounds() {
            Page page = Gallery.page(level("All sounds", 100).mixed(true));
            for (String each : FAMILIES) page.add(each.equals("Footsteps") ? level(each, 100).section() : level(each, 100));
            return page;
        }

        private Page all() {
            List<Integer> found = new ArrayList<>();
            for (int i = 0; i < SOUNDS; i++) if (("sound " + i).contains(filter.get())) found.add(i);
            return Gallery.page(Row.filter(word("Filter"), filter).id("filter"), Row.list(found.size(), index -> {
                int sound = found.get(index);
                String name = "Sound " + sound + (sound % 7 == 3 ? ": on a line of its own" : "");
                Row row = level(name, 100).detail("entity.example.sound_" + sound);
                if (sound % 5 == 0) return row.opens(sound == 0, () -> menu.say(Text.of("Opens")));
                return row.depth(1).action(word(plays ? "Stop" : "Play"), plays, () -> plays = !plays);
            }).section());
        }
    }

    private static Drawing picture(float ratio) {
        return new Drawing() {
            @Override
            public float height(float width, float menuHeight) { return Math.min(width * ratio, menuHeight < 240 ? 56 : menuHeight / 3); }

            @Override
            public void draw(Canvas canvas, float width, float height) {
                canvas.image("wall", WALL, 0, 0, width, height);
                canvas.fill(4, height - 14, 51, height - 3, 0x90000000);
                canvas.gameText("Picture", 6, height - 12, WHITE, true);
            }
        };
    }

    private static final Image WALL = wall();

    private static Image wall() {
        int w = 64, h = 36;
        int[] argb = new int[w * h];
        for (int i = 0; i < argb.length; i++) {
            int x = i % w, y = i / w;
            argb[i] = 0xFF000000 | (x / 4 + y / 4) % 2 * 0x101010 + (40 + y * 3 << 16 | 70 + x << 8 | 120);
        }
        return new Image(w, h, argb);
    }

    private static Drawing sample() {
        return new Drawing() {
            @Override public float height(float width, float menuHeight) { return menuHeight < 240 ? 52 : 60; }

            @Override
            public void draw(Canvas canvas, float width, float height) {
                canvas.fill(0, 0, width, height, canvas.color(Canvas.Role.RAISED));
                canvas.gameText("The quick brown fox", 10, 10, WHITE, true);
                canvas.gameText("0123456789", 10, 24, WHITE, false);
            }
        };
    }

    private static final class PointPicture implements Drawing {
        private final Value<Double> x, y;

        PointPicture(Value<Double> x, Value<Double> y) {
            this.x = x;
            this.y = y;
        }

        @Override public float height(float width, float menuHeight) { return menuHeight < 240 ? 48 : 72; }

        @Override
        public void draw(Canvas canvas, float width, float height) {
            canvas.image("sky", WALL, 0, 0, width, height);
            float left = (float) (x.get() * width), top = (float) (y.get() * height);
            canvas.fill(left - 3, top - 3, left + 3, top + 3, WHITE);
        }
    }

    /** Each path that the menu can show, for a walk over all of them. */
    public static List<List<String>> paths() {
        List<List<String>> paths = new ArrayList<>();
        for (String path : Arrays.asList("profiles", "profiles/servers", "blocks", "blocks/own", "items", "mobs", "sky", "sky/layers", "world",
            "font", "font/font", "sounds", "all", "changes", "keys")) paths.add(Arrays.asList(path.split("/")));
        return Collections.unmodifiableList(paths);
    }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.harness;

import dev.albedo.settingsui.api.Block;
import dev.albedo.settingsui.api.Button;
import dev.albedo.settingsui.api.Canvas;
import dev.albedo.settingsui.api.Control;
import dev.albedo.settingsui.api.Drawing;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.Image;
import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Page;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Place;
import dev.albedo.settingsui.api.Popup;
import dev.albedo.settingsui.api.Row;
import dev.albedo.settingsui.api.Settings;
import dev.albedo.settingsui.api.Store;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Tile;
import dev.albedo.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public final class Gallery implements InstalledMod {
    private static final List<String> STYLES = Arrays.asList("Vanilla", "Flat", "Tint", "Average", "Gray", "Hide");
    private static final List<String> LAYERS = Arrays.asList("Gradient", "Glow", "Noise", "Fractal", "Galaxy", "Stars", "Far galaxies", "Meteors",
        "Aurora", "Blur", "Pixels");
    private static final List<String> COLORS = Arrays.asList("White", "Orange", "Magenta", "Light blue", "Yellow", "Lime", "Pink", "Gray",
        "Light gray",
        "Cyan", "Purple", "Blue", "Brown", "Green", "Red", "Black");
    private static final List<String> PROFILES = Arrays.asList("Vanilla", "PvP", "My profile",
        "A profile with a name that has no room in a row of it");
    private static final List<String> SOUNDS = Collections.unmodifiableList(IntStream.range(0, 1900).mapToObj(i -> "Sound " + i)
        .collect(Collectors.toList()));
    private static final int TEXTURES = 600, MOST_LAYERS = 10, BLUE = 0xFF7AA2F7;

    private final String id, name;
    private final Map<Integer, Image> textures = new HashMap<>();
    private Map<String, Object> state = new HashMap<>();
    private boolean on = true;
    public boolean canSave = true, failsToTurn, failsToRead;
    public int kept, left, asked;

    private final Store<Map<String, Object>> store = Store.of(new Settings<Map<String, Object>>() {
        @Override
        public Map<String, Object> now() {
            if (failsToRead) throw new IllegalStateException("The settings cannot be read");
            return state;
        }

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

    @Override public Icon icon() { return Icon.PALETTE; }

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
        keys.put(Text.of("Turn " + name + " on and off"), key().get());
        return keys;
    }

    private Value<String> key() { return value("key", "key.keyboard.f6"); }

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

    private static Text word(String text) { return Text.of(text); }

    private static List<String> with(List<String> list, Consumer<List<String>> change) {
        List<String> next = new ArrayList<>(list);
        change.accept(next);
        return next;
    }

    private Image texture(int number) {
        return textures.computeIfAbsent(number, key -> {
            int[] argb = new int[16 * 16];
            int base = new Random(number).nextInt(0x1000000) & 0x7F7F7F;
            Random random = new Random(number + 1);
            for (int i = 0; i < argb.length; i++) argb[i] = 0xFF303030 + base + random.nextInt(5) * 0x080808;
            return new Image(16, 16, argb);
        });
    }

    private Drawing textures(int from, int most) {
        return (canvas, width, height) -> {
            int apart = Math.round(14 * canvas.scale()), between = apart / 2, rows = most;
            int step = (height - between * (rows + 1)) / rows / 16;
            if (step < 3) {
                rows = 1;
                step = 3;
            }
            int size = 16 * step, columns = (width - apart) / (size + apart), left = (width - columns * (size + apart) + apart) / 2;
            int top = (height - rows * (size + between) + between) / 2;
            for (int i = 0; i < rows * columns; i++) {
                canvas.image(texture(from + i), left + i % columns * (size + apart), top + i / columns * (size + between), size, size);
            }
        };
    }

    private final class All implements Pages {
        private final Menu menu;
        private final Value<String> part = Value.of("Look"), filter = Value.of(""), sound = Value.of("");
        private String layer;
        private int made = 100;

        All(Menu menu) {
            this.menu = menu;
        }

        @Override public Store<?> store() { return store; }

        @Override
        public List<Place> places() {
            return Arrays.asList(
                Place.of(word("Profiles"), Icon.USER, "profiles"),
                Place.of(word("Servers"), Icon.SERVER, "servers"),
                Place.of(word("Blocks"), Icon.BOX, "blocks").gap(),
                Place.of(word("Items"), Icon.SWORD, "items"),
                Place.of(word("Players"), Icon.USERS, "players"),
                Place.of(word("Sky"), Icon.CLOUD, "sky").gap(),
                Place.of(word("Fonts"), Icon.TYPE, "fonts"),
                Place.of(word("Main"), Icon.SLIDERS, "main").gap(),
                Place.of(word("All sounds"), Icon.LIST, "sounds"),
                Place.of(word("Keys"), Icon.KEYBOARD, "keys").gap());
        }

        @Override
        public Page page(List<String> path) {
            asked++;
            switch (path.get(0)) {
                case "profiles":
                    return profiles();
                case "servers":
                    return servers();
                case "blocks":
                    return path.size() == 1 ? tabs(look("blocks", "Flat")) : path.size() == 2 ? tabs(exceptions()) : exception(path.get(2));
                case "items":
                    if (Boolean.TRUE.equals(state.get("items fail"))) throw new IllegalStateException("a page that fails");
                    return look("items", "Vanilla");
                case "players":
                    return teams();
                case "sky":
                    return sky();
                case "fonts":
                    return path.size() == 1 ? fonts() : newFont();
                case "main":
                    return main();
                case "sounds":
                    return sounds();
                case "keys":
                    return Page.of(Block.card(
                        Row.of(word("Turn " + name + " on and off"), Control.key(word("Turn " + name + " on and off"), key())),
                        Row.of(word("Next profile"), Control.key(word("Next profile"), value("next key", null)))));
                default:
                    return null;
            }
        }

        private Page profiles() {
            Value<List<String>> all = value("profiles", PROFILES);
            Value<String> current = value("profile", "PvP");
            List<Row> rows = new ArrayList<>();
            for (String each : all.get()) {
                Button remove = Button.of(word("Delete"), () -> {
                    all.edit(list -> with(list, next -> next.remove(each)));
                    menu.sayWithUndo(Text.data(each + " deleted"));
                }).icon(Icon.TRASH).red().gap();
                Button rename = Button.opens(word("Rename"), () -> Popup.ask(word("Rename"), word("Name"), each, name -> {
                    if (name.isEmpty()) return false;
                    all.edit(list -> with(list, next -> next.set(next.indexOf(each), name)));
                    return true;
                })).icon(Icon.PENCIL);
                Row row = Row.of(Text.data(each), Button.more(rename, Button.of(word("Export"), () -> menu.say(word("Copied"))).icon(Icon.SHARE),
                    remove))
                    .chosen(each.equals(current.get())).opens(() -> current.set(each));
                rows.add(each.equals("Vanilla") ? row.italic() : row);
            }
            return Page.of(Block.list(rows)).bottom(Block.bar(
                Button.of(word("New profile"), () -> all.edit(list -> with(list, next -> next.add("Profile " + made++)))).icon(Icon.PLUS),
                Button.opens(word("Import"), () -> Popup.paste(word("Import"), word("Paste a profile"), text -> {
                    menu.say(word("This is not a profile"));
                    return false;
                })).icon(Icon.IMPORT)));
        }

        private Page servers() {
            Value<List<String>> all = value("servers", Collections.singletonList("server 1"));
            List<Row> rows = new ArrayList<>();
            for (String each : all.get()) {
                rows.add(Row.of(each, Control.field(word("Address"), value(each, "")), Control.picker(value(each + " use", "PvP"), PROFILES,
                    Text::data),
                    Button.of(word("Delete"), () -> all.edit(list -> with(list, next -> next.remove(each)))).small(Icon.TRASH)));
            }
            return Page.of(Block.card(rows), Block.bar(Button.of(word("Add server"), () -> {
                String added = "server " + made++;
                all.edit(list -> with(list, next -> next.add(added)));
                menu.edit(added);
            }).icon(Icon.PLUS)));
        }

        private Page tabs(Page page) { return page.tab(word("Blocks"), "blocks").tab(word("Exceptions"), "blocks", "exceptions"); }

        private Page look(String of, String usual) {
            return Page.of(settings(of, usual)).top(style(of, usual), preview(of, usual));
        }

        private Block style(String of, String usual) {
            return Block.card(Row.of(word("Style"), Control.choice(value(of + " style", usual), STYLES, Text::of)));
        }

        private Block preview(String of, String usual) {
            boolean alone = value(of + " style", usual).get().equals("Vanilla");
            return Block.preview(Block.Size.NORMAL, textures(of.hashCode() & 63, alone ? 4 : 2));
        }

        private List<Block> settings(String of, String usual) {
            String style = value(of + " style", usual).get();
            if (style.equals("Vanilla") || style.equals("Hide")) return Collections.emptyList();
            List<Row> color = new ArrayList<>();
            if (style.equals("Flat") || style.equals("Tint")) color.add(Row.of(word("Color"), Control.color(value(of + " color", BLUE))));
            color.add(percent("Opacity", of, 100));
            if (style.equals("Tint") || style.equals("Gray")) color.add(percent("Texture detail", of, 60));
            Value<Boolean> outline = value(of + " outline", true), rainbow = value(of + " rainbow", false);
            List<Row> moving = new ArrayList<>();
            moving.add(Row.of(word("Rainbow"), Control.toggle(rainbow)));
            if (rainbow.get()) moving.add(percent("Strength", of, 60));
            return Arrays.asList(Block.card(color), Block.card(
                outline.get() ? Row.of(word("Outline"), Control.seeThrough(Control.color(value(of + " outline color", 0xFF101014))),
                    Control.toggle(outline))
                    : Row.of(word("Outline"), Control.toggle(outline)),
                Row.of(word("Raised edge"), Control.toggle(value(of + " edge", true))),
                Row.of(word("See-through"), Control.choice(value(of + " see", "Normal"), Arrays.asList("Normal", "Hard edge", "Solid"), Text::of))),
                Block.card(moving));
        }

        private Row percent(String name, String of, int usual) {
            return Row.of(word(name), Control.slider(value(of + " " + name, usual), 0, 100, Text::percent));
        }

        private Page exceptions() {
            Value<List<String>> all = value("exceptions", Arrays.asList("1", "2", "3"));
            Button add = Button.of(word("Add exception"), () -> {
                String added = String.valueOf(made++);
                all.edit(list -> with(list, next -> next.add(added)));
                menu.go("blocks", "exceptions", added);
                menu.edit("Name");
            }).icon(Icon.PLUS);
            if (all.get().isEmpty()) return Page.of(Block.empty(word("No exceptions yet"), add.main()));
            List<Row> rows = new ArrayList<>();
            for (String each : all.get()) {
                List<Image> pictures = IntStream.range(0, 7).mapToObj(i -> texture(each.hashCode() + i)).collect(Collectors.toList());
                Runnable open = () -> menu.go("blocks", "exceptions", each);
                rows.add(Row.of(Text.data(nameOf(each).get()), Control.pictures(pictures), Control.word(word(value(each + " style", "Flat").get())),
                    Button.of(word("Edit"), open).icon(Icon.PENCIL), Button.more(remove(all, each))).id(each).opens(open));
            }
            return Page.of(Block.ordered(rows, (from, to) -> all.edit(list -> with(list, next -> next.add(to, next.remove(from))))), Block.bar(add));
        }

        private Button remove(Value<List<String>> all, String each) {
            return Button.of(word("Delete"), () -> {
                all.edit(list -> with(list, next -> next.remove(each)));
                menu.sayWithUndo(Text.data(nameOf(each).get() + " deleted"));
            }).icon(Icon.TRASH).red().gap();
        }

        private Value<String> nameOf(String exception) { return value(exception + " name", "Exception " + exception); }

        private Page exception(String each) {
            if (!value("exceptions", Arrays.asList("1", "2", "3")).get().contains(each)) return null;
            Block head = Block.bar(Button.of(word("Exceptions"), () -> menu.go("blocks", "exceptions")).icon(Icon.LEFT),
                Control.field(word("Name"), nameOf(each)), Control.choice(part, Arrays.asList("Look", "Textures"), Text::of),
                Button.of(word("Delete"), () -> menu.go("blocks", "exceptions")).small(Icon.TRASH));
            Text title = Text.data(nameOf(each).get());
            if (part.get().equals("Look")) return Page.of(settings(each, "Flat")).top(head, style(each, "Flat"), preview(each, "Flat")).title(title);
            List<Integer> found = IntStream.range(0,
                TEXTURES).filter(i -> ("texture " + i).contains(filter.get())).boxed().collect(Collectors.toList());
            Block tiles = found.isEmpty() ? Block.empty(word("Nothing found")) : Block.tiles(found.size(), i -> tile(each, found.get(i)));
            return Page.of(tiles).title(title).top(head, Block.bar(Control.search(word("Search"), filter), Button.of(word("Add all"),
                null)));
        }

        private Tile tile(String of, int number) {
            Value<Boolean> chosen = value(of + " texture " + number, number < 3);
            return Tile.of(Text.data("texture " + number), texture(number), chosen.get(), () -> chosen.edit(now -> !now));
        }

        private Page teams() {
            List<Row> rows = new ArrayList<>();
            for (int i = 0; i < COLORS.size(); i++) {
                Text name = word(COLORS.get(i));
                rows.add(Row.of(name, Control.chip(name, value("team " + i, 0xFF000000 | i * 0x1F3D5B)), Control.toggle(value("team on " + i,
                    i != 1))));
            }
            return Page.of(Block.card(Row.of(word("Style"), Control.choice(value("team style", "Flat"), Arrays.asList("Flat", "Tint"), Text::of))),
                Block.grid(rows)).top(Block.card(Row.of(word("Team colors"), Control.toggle(value("teams", true)))),
                    Block.moving(Block.Size.NORMAL, bars()));
        }

        private Drawing bars() {
            return (canvas, width, height) -> {
                int step = Math.round(8 * canvas.scale()), moved = (int) (System.nanoTime() / 50_000_000 % 16);
                for (int x = 0; x * step < width; x++) canvas.fill(x * step, 0, step, height, 0xFF000000 | (x + moved) % 16 * 0x100804);
            };
        }

        private Page sky() {
            Value<List<String>> all = value("layers", Arrays.asList("Stars", "Galaxy", "Gradient"));
            List<String> layers = all.get();
            if (!layers.contains(layer)) layer = layers.isEmpty() ? null : layers.get(0);
            List<Row> rows = new ArrayList<>();
            for (String each : layers) {
                Value<Boolean> shown = value(each + " shown", true);
                Button eye = Button.of(word(shown.get() ? "Hide" : "Show"), () -> shown.edit(now -> !now)).small(shown.get() ? Icon.EYE
                    : Icon.EYE_OFF);
                Row row = Row.of(word(each), eye, Button.more(Button.of(word("Copy"), null).icon(Icon.COPY),
                    Button.of(word("Delete"), () -> all.edit(list -> with(list, next -> next.remove(each)))).icon(Icon.TRASH).red().gap()))
                    .chosen(each.equals(layer)).opens(() -> layer = each);
                rows.add(shown.get() ? row : row.quiet());
            }
            Button add = Button.opens(word("Add layer"), () -> Popup.menu(LAYERS.stream().filter(each -> !layers.contains(each)).map(each ->
                Button.of(word(each), () -> all.edit(list -> with(list, next -> next.add(0, each))))).collect(Collectors.toList()))).icon(Icon.PLUS);
            List<Block> left = new ArrayList<>(), right = new ArrayList<>();
            if (!rows.isEmpty()) left.add(Block.ordered(rows, (from, to) -> all.edit(list -> with(list, next -> next.add(to, next.remove(from))))));
            left.add(Block.bar(layers.size() < MOST_LAYERS ? add : Button.of(word("Add layer"), null).icon(Icon.PLUS)));
            if (layer != null) {
                Text color = word("Color");
                right.add(Block.card(Row.of(word("Colors"), Control.chip(color, value(layer + " 1", 0xFF8F86FF)),
                    Control.chip(color, value(layer + " 2", 0xFF5CC6FF)), Control.chip(color, value(layer + " 3", 0xFFFFE3B0))),
                    percent("Count", layer, 55), percent("Twinkle", layer, 50)));
                right.add(Block.card(percent("Strength", layer, 90), Row.of(word("Direction"),
                    Control.slider(value(layer + " direction", 180), 0, 360, Text::degrees)), Row.of(word("Mix"),
                        Control.picker(value(layer + " mix", "Glow"),
                    Arrays.asList("Cover", "Glow", "Lighten", "Darken"), Text::of))));
            }
            Button ready = Button.opens(word("Ready-made"), () -> Popup.menu(Button.of(word("Dusk"), () -> all.set(LAYERS.subList(0, 3))),
                Button.of(word("Aurora"), () -> all.set(LAYERS.subList(5, 9)))));
            return Page.of(Block.card(Row.of(word("Sky"), Control.choice(value("sky", "Custom"), Arrays.asList("Vanilla", "One color", "Custom"),
                Text::of),
                ready)), Block.split(left, right)).top(Block.preview(Block.Size.HIGH, (canvas, width, height) -> stars(canvas, width, height)));
        }

        private void stars(Canvas canvas, int width, int height) {
            int size = canvas.pixel();
            canvas.fill(0, 0, width, height, 0xFF0A1230);
            for (int i = 0; i < 90; i++) {
                int x = i * 7919 % width, y = i * 104729 % height;
                canvas.fill(x, y, size, size, 0xC0FFFFFF);
            }
        }

        private Page fonts() {
            List<String> fonts = Arrays.asList("Geist", "Noto Serif", "Iosevka with a long name Condensed");
            Value<String> chosen = value("font", "Geist");
            List<Row> rows = new ArrayList<>();
            for (String each : fonts) rows.add(Row.of(Text.data(each),
                Button.more()).chosen(each.equals(chosen.get())).opens(() -> chosen.set(each)));
            rows.get(2).wrong();
            Block list = Block.ordered(rows, (from, to) -> { }), add = Block.bar(Button.of(word("Add font"), () -> menu.go("fonts",
                "add")).icon(Icon.PLUS));
            List<Block> right = Arrays.asList(
                Block.notice(Icon.ALERT, word("Missing font"), Button.of(word("Retry"), () -> menu.sayError(word("Failed"))).icon(Icon.REFRESH)),
                Block.card(percent("Size", "font", 100),
                    Row.of(word("Slant"), Control.slider(value("slant", -5), -20, 20, Text::degrees)),
                    Row.of(word("Pixelated"), Control.toggle(value("pixelated", false))).subtitle(word("Crisp pixels")),
                    Row.of(word("Hinting"), Control.toggle(value("hinting", true))).disabled(word("Locked"))));
            return Page.of(Block.split(Arrays.asList(list, add), right)).top(Block.preview(Block.Size.LOW, (canvas, width, height) -> {
                canvas.gameText("The quick brown fox jumps 0123", height / 3, height / 3, canvas.pixel(), -1, true);
                canvas.text("Geist", Math.round(12 * canvas.scale()), Math.round(8 * canvas.scale()), 0xFF9AA5CE);
            }));
        }

        private Page newFont() {
            List<String> languages = Arrays.asList("English", "Japanese", "Russian");
            return Page.of(Block.rows(40, i -> {
                Row row = Row.of(Text.data("Font " + i), i == 0 ? Control.note(Icon.CHECK, word("Added")) : Button.of(word("Add"), () -> {
                    menu.go("fonts");
                    menu.sayWithUndo(Text.data("Font " + i + " added"));
                }).icon(Icon.PLUS));
                return row.sample((size, room) -> sample(i, size));
            })).title(word("Add font")).top(Block.bar(Button.of(word("Fonts"), () -> menu.go("fonts")).icon(Icon.LEFT),
                Control.search(word("Search"), filter), Control.picker(value("language", "English"), languages, Text::data),
                Button.of(word("Open folder"), () -> menu.say(Text.data("/home/player/fonts"))).icon(Icon.FOLDER)));
        }

        private Image sample(int font, int size) {
            return textures.computeIfAbsent(-1 - font * 1000 - size, key -> {
                int[] argb = new int[size * 12 * size];
                for (int i = 0; i < argb.length; i++) argb[i] = i % (size * 12) % (font + 4) < 3 ? -1 : 0xFFFFFF;
                return new Image(size * 12, size, argb);
            });
        }

        private Page main() {
            List<Block> groups = new ArrayList<>();
            for (String group : Arrays.asList("Music", "Ambience", "Blocks", "Mobs")) {
                groups.add(Block.card(volume(group, false).icon(Icon.MUSIC).inside(volume("Steps of " + group, true), volume("Other " + group,
                    true))));
            }
            return Page.of(groups);
        }

        private Row volume(String of, boolean plays) {
            Value<Integer> value = value(of + " volume", of.equals("Mobs") ? 0 : 100);
            boolean off = value.get() == 0;
            Button mute = Button.of(word(off ? "Unmute" : "Mute"), () -> value.set(off ? 100 : 0)).small(off ? Icon.MUTE : Icon.VOLUME);
            Control slider = Control.slider(value, 0, 100, Text::percent), sound = off ? mute.red() : mute;
            Button play = Button.of(word("Play"), () -> menu.say(word("Played"))).small(Icon.PLAY);
            Row row = plays ? Row.of(word(of), slider, sound, play) : Row.of(word(of), slider, sound);
            return off ? row.quiet() : row;
        }

        private Page sounds() {
            List<String> found = SOUNDS.stream().filter(each -> each.contains(sound.get())).collect(Collectors.toList());
            return Page.of(found.isEmpty() ? Block.empty(word("Nothing found")) : Block.rows(found.size(), i ->
                volume(found.get(i), true).detail("block.example." + found.get(i)))).top(Block.bar(Control.search(word("Search"), sound)));
        }
    }

    public static List<List<String>> paths() { return Arrays.asList(Arrays.asList("blocks", "exceptions", "1"), Arrays.asList("fonts", "add")); }
}

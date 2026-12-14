// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.testing;

import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.internal.meet.Meeting;
import dev.albedo.settingsui.internal.menu.Host;
import dev.albedo.settingsui.internal.menu.MenuView;
import dev.albedo.settingsui.internal.port.Game;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The menu without a game: opens the pages of mods, uses them as a player does, and takes pictures. */
public final class TestMenu implements Game {
    private static final int WORLD = 0xFF6E8F5A;

    public final Map<String, Host> hosts = new HashMap<>();
    public final List<String> said = new ArrayList<>(), log = new ArrayList<>();
    public final Map<String, String> gameKeys = new HashMap<>();
    public String menuKey = "key.keyboard.f9", inventoryKey = "key.keyboard.e", clipboard = "";
    /** The keys that the player holds. */
    public final Set<String> down = new HashSet<>();
    public boolean typing;
    /** In milliseconds. */
    public long time = 1000;
    private final Map<Object, Object> place = new HashMap<>();
    private final Path folder;
    private final PixelSurface surface;
    /** The picture of the game behind the menu. */
    public final int[] world;
    private View view;
    private float mouseX = -1, mouseY = -1;

    /** width and height: of the window in real pixels. scale: of the game, which the menu does not follow. */
    public TestMenu(Path folder, int width, int height, int scale, InstalledMod... mods) {
        this.folder = folder;
        surface = new PixelSurface(width, height, scale);
        world = new int[width * height];
        Arrays.fill(world, WORLD);
        for (InstalledMod mod : mods) {
            Meeting meeting = new Meeting(place, this::log);
            hosts.put(mod.id(), new Host(mod, meeting, this, () -> time * 1_000_000, this::log));
        }
    }

    private void log(String text, Throwable problem) { log.add(text + (problem == null ? "" : " " + problem)); }

    public TestMenu home() {
        hosts.values().iterator().next().keyPressed();
        return frame();
    }

    public TestMenu open(String mod, String... path) {
        hosts.get(mod).open(null);
        if (path.length > 0) menu().open(Arrays.asList(path));
        return frame();
    }

    public MenuView menu() { return (MenuView) view; }

    public boolean isOpen() { return view != null; }

    public TestMenu frame() {
        if (view == null) return this;
        surface.start(world);
        view.draw(surface, mouseX, mouseY);
        return this;
    }

    /** As long as the menu needs to ask for the page again. */
    public TestMenu tick() {
        for (int i = 0; i < 5 && view != null; i++) view.tick();
        return frame();
    }

    public TestMenu move(float x, float y) {
        mouseX = x;
        mouseY = y;
        return frame();
    }

    public TestMenu move(String id) {
        float[] at = middle(id);
        return move(at[0], at[1]);
    }

    private float[] middle(String id) {
        float[] at = menu().middleOf(id);
        if (at == null) throw new AssertionError("no " + id + " in " + menu().parts().keySet());
        return at;
    }

    /** Clicks on a part by its id. */
    public TestMenu click(String id) { return press(id).release(); }

    public TestMenu press(String id) {
        float[] at = middle(id);
        return pressAt(at[0], at[1]);
    }

    public TestMenu pressAt(float x, float y) {
        move(x, y);
        view.press(x, y);
        return frame();
    }

    public TestMenu pressRight(String id) {
        move(id);
        view.pressRight(mouseX, mouseY);
        return frame();
    }

    public TestMenu drag(float x, float y) {
        mouseX = x;
        mouseY = y;
        view.drag(x, y);
        return frame();
    }

    public TestMenu release() {
        if (view != null) view.release();
        return frame();
    }

    public TestMenu wheel(float rows) {
        view.wheel(rows);
        return frame();
    }

    /** "tab", "ctrl z", "shift tab". */
    public TestMenu keys(String... names) {
        for (String name : names) {
            String key = "key.keyboard." + name.substring(name.lastIndexOf(' ') + 1);
            view.key(key, name.startsWith("ctrl "), name.startsWith("shift "));
            frame();
        }
        return this;
    }

    /** A button of the mouse at its side. */
    public TestMenu pressOther(String button) {
        view.pressOther(button);
        return frame();
    }

    /** As the game does it: the key of each letter first, then the letter. */
    public TestMenu type(String text) {
        text.codePoints().forEach(letter -> {
            view.key(letter == ' ' ? "key.keyboard.space" : "key.keyboard." + new String(Character.toChars(letter)).toLowerCase(Locale.ROOT), false,
                false);
            view.type(new String(Character.toChars(letter)));
        });
        return frame();
    }

    /** How often the menu gave pixels or rectangles to the game in the last frame. */
    public List<String> calls() { return surface.calls; }

    public int width() { return surface.width; }

    public int height() { return surface.height; }

    public List<int[]> fills() { return surface.fills; }

    /** The pictures that the game holds now. */
    public long pictures() { return surface.textures().stream().filter(name -> name.startsWith("image")).count(); }

    public Set<String> textures() { return surface.textures(); }

    /** As with a graphics card that cannot. */
    public void stopBlur() { surface.canBlur = false; }

    public void failToFreePictures() { surface.failsToFree = true; }

    public int pixel(int x, int y) { return surface.pixels()[y * surface.width + x]; }

    public TestMenu save(String name) throws IOException {
        Path file = Paths.get("build/pictures/" + name + ".png");
        Files.createDirectories(file.getParent());
        Files.write(file, surface.png());
        return this;
    }

    @Override public Path configFolder() { return folder; }

    @Override public String translate(String key) { return null; }

    @Override
    public void show(View next) {
        View before = view;
        view = next;
        if (before != null) before.left();
    }

    @Override public void close() { show(null); }

    @Override public String inventoryKey() { return inventoryKey; }

    @Override public boolean isDown(String key) { return down.contains(key); }

    @Override public String menuKey() { return menuKey; }

    @Override public void setMenuKey(String key) { menuKey = key; }

    @Override
    public String nameOf(String key) {
        String name = key.substring(key.lastIndexOf('.') + 1);
        return name.substring(0, 1).toUpperCase() + name.substring(1);
    }

    @Override
    public List<String> usesOf(String key) {
        return gameKeys.containsKey(key) ? Collections.singletonList(gameKeys.get(key)) : Collections.emptyList();
    }

    @Override public String clipboard() { return clipboard; }

    @Override public void copy(String text) { clipboard = text; }

    @Override public void say(String text) { said.add(text); }

    @Override public void typing(float[] place) { typing = place != null; }
}

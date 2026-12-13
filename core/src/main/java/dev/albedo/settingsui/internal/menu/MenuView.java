// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.page.History;
import dev.albedo.settingsui.internal.port.Game;
import dev.albedo.settingsui.internal.port.Surface;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** The menu of one mod, or the first page. */
public final class MenuView implements Game.View, Menu {
    private final Host host;
    private final Pages pages;
    private final History<?> store;
    private final Memory memory;
    private final Runnable back;
    private int frames;

    /** back: to the page before this menu. Null for the first page, which closes to the game. */
    MenuView(Host host, Function<Menu, Pages> pages, Memory memory, Runnable back) {
        this.host = host;
        this.memory = memory;
        this.back = back;
        this.pages = pages.apply(this);
        this.store = (History<?>) this.pages.store();
    }

    @Override public void go(String... path) { memory.path = Arrays.asList(path); }

    @Override public void edit(String id) { }

    @Override public void say(Text text) { host.game.say(text.get()); }

    @Override public void sayWithUndo(Text text) { say(text); }

    @Override
    public void draw(Surface surface, float mouseX, float mouseY) {
        frames++;
        host.shows = this;
    }

    @Override public void tick() { host.tick(); }

    @Override public void press(float x, float y) { }

    @Override public void drag(float x, float y) { }

    @Override public void release() { }

    @Override public void wheel(int rows) { }

    @Override
    public boolean key(String key, boolean ctrl, boolean shift) {
        if (!key.equals(Keys.ESCAPE)) return false;
        if (back == null) host.game.close();
        else back.run();
        return true;
    }

    @Override public boolean takesKey() { return false; }

    @Override public void type(String text) { }

    @Override public void left() { store.left(); }

    /** How often it was drawn. */
    public int frames() { return frames; }

    public List<String> path() { return memory.path; }

    /** The places, and the tabs of the open page. */
    public List<List<String>> paths() { return Collections.emptyList(); }

    public void open(List<String> path) { memory.path = path; }

    /** What the narrator would say of each part that takes the mouse, by its id. */
    public Map<String, String> parts() { return Collections.emptyMap(); }

    /** The middle of a part in GUI units of the game, or null when it is not on the screen. */
    public float[] middleOf(String id) { return null; }

    public String notice() { return null; }

    public List<String> overlaps() { return Collections.emptyList(); }

    public List<String> cuts() { return Collections.emptyList(); }
}

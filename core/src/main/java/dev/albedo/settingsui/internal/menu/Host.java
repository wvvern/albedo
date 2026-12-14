// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.internal.menu;

import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.internal.draw.Painter;
import dev.albedo.settingsui.internal.meet.Family;
import dev.albedo.settingsui.internal.meet.Meeting;
import dev.albedo.settingsui.internal.port.Game;
import dev.albedo.settingsui.internal.text.Words;
import dev.albedo.settingsui.internal.theme.Looks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

/** The library in one mod: what stays when a menu closes. */
public final class Host {
    private static final int LOOK_EVERY = 20;

    final Game game;
    final Looks looks;
    final Meeting meeting;
    final Painter painter = new Painter();
    final LongSupplier clock;
    /** The menu whose picture the painter has, or null. */
    MenuView shows;
    private final InstalledMod mod;
    private final BiConsumer<String, Throwable> log;
    private final Memory memory = new Memory(), homeMemory = new Memory();
    private final Set<String> logged = new HashSet<>();
    final HomePages home;
    private int ticks;

    /** clock: in nanoseconds. */
    public Host(InstalledMod mod, Meeting meeting, Game game, LongSupplier clock, BiConsumer<String, Throwable> log) {
        this.mod = mod;
        this.meeting = meeting;
        this.game = game;
        this.clock = clock;
        this.log = log;
        Words.install(mod.id(), game::translate, missing -> log.accept(missing, null));
        looks = new Looks(game.configFolder().resolve("settings-ui").resolve(Family.NAME + ".json"), problem -> log.accept(problem, null));
        home = new HomePages(this);
        meeting.add(mod, this::open, this::openHome, () -> shows != null, () -> shows.origin());
    }

    public static Host join(InstalledMod mod, Game game, BiConsumer<String, Throwable> log) {
        return new Host(mod, Meeting.create(log), game, System::nanoTime, log);
    }

    public void keyPressed() { meeting.openHome(); }

    Text name() { return mod.name(); }

    public Game game() { return game; }

    /** The menu that was shown last, or null. */
    public MenuView view() { return shows; }

    /** The menu of this mod. back: to the page before. Null: to the home page. */
    public void open(Runnable back) { game.show(menu(back)); }

    /** The same, for a game that opens the screen by itself. */
    public MenuView menu(Runnable back) {
        looks.reload();
        return new MenuView(this, mod::pages, memory, back == null ? meeting::openHome : back, back);
    }

    private void openHome() {
        looks.reload();
        game.show(new MenuView(this, home::in, homeMemory, null, null));
    }

    /** Another copy or the player can have changed the look. */
    void tick() {
        if (++ticks % LOOK_EVERY == 0) looks.reload();
    }

    void failed(String what, Throwable problem) {
        if (logged.add(what + problem)) log.accept(what, problem);
    }

    /** What a key does in the game besides its use here. use: null for the key of the menu. */
    List<String> usesOf(String key, String use) {
        List<String> uses = new ArrayList<>(meeting.usesOf(key));
        if (use != null) {
            uses.remove(use);
            if (key.equals(game.menuKey())) uses.add(0, Text.of("albedo.ui.menu_key").get());
        }
        uses.addAll(game.usesOf(key));
        return uses;
    }
}

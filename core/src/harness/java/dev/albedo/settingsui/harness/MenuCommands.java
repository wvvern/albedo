// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.harness;

import dev.albedo.settingsui.internal.meet.Family;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.management.JMException;
import javax.management.ObjectName;

/**
 * The verb "menu" of the harness of a mod. A part of the menu is named by its id, such as "blocks" or "done". The commands reach the menu by
 * reflection, because another mod, also a release jar, may have drawn it.
 */
public final class MenuCommands {
    /** The left button of the real mouse, in GUI units. */
    public interface Mouse {
        void button(int x, int y, boolean down);
    }

    private static final String USAGE = "menu gallery|home|open <a/b>|click <part>|part <part> = <words>|at <a/b>|notice <words>|fits|"
        + "walk [<a/b>...]|press <X key>|screen <class or none>|controls [<text>]|bind <key>|size <width> <height> <scale>|break";
    private final MenuGame game;
    private final Mouse mouse;
    private final Consumer<String> log, picture;
    private MenuWalk walk;

    /** log: a line that starts with "!" is a failure. picture: saves a screenshot under a name. */
    public MenuCommands(MenuGame game, Mouse mouse, Consumer<String> log, Consumer<String> picture) {
        this.game = game;
        this.mouse = mouse;
        this.log = log;
        this.picture = picture;
    }

    /** Returns false when the command is not done: call it again with the same text in the next tick. */
    public boolean run(String command) {
        String[] words = command.split(" ", 2);
        String rest = words.length < 2 ? "" : words[1];
        switch (words[0]) {
            case "gallery":
                game.addGallery();
                break;
            case "home":
                game.home();
                break;
            case "open":
                if (game.view() == null) game.open();
                if (!rest.isEmpty()) call("open", new Class<?>[] {List.class}, Arrays.asList(rest.split("/")));
                break;
            case "click":
                click(rest);
                break;
            case "part":
                String[] both = rest.split(" = ", 2);
                expect("part " + both[0], both[1], String.valueOf(((Map<?, ?>) call("parts")).get(both[0])));
                break;
            case "at":
                expect("at", rest, String.join("/", this.<List<String>>call("path")));
                break;
            case "notice":
                expect("notice", rest, String.valueOf(this.<Object>call("notice")));
                break;
            case "fits":
                expect("fits", "[][]", "" + this.<Collection<?>>call("overlaps") + this.<Collection<?>>call("cuts"));
                break;
            case "walk":
                return walk(rest);
            default:
                around(words[0], rest);
        }
        return true;
    }

    /** What is around the menu: the key, the controls, other mods. */
    private void around(String verb, String rest) {
        switch (verb) {
            case "press":
                press(rest);
                break;
            case "screen":
                String open = game.screen();
                if (!open.contains(rest)) throw new IllegalArgumentException("menu screen: " + open + ", expected " + rest);
                log.accept("PASS menu screen: " + open);
                break;
            case "controls":
                if (rest.isEmpty()) game.openControls();
                else expect("controls", rest, game.controls());
                break;
            case "bind":
                game.bind(rest);
                break;
            case "size":
                String[] size = rest.split(" ");
                game.size(Integer.parseInt(size[0]), Integer.parseInt(size[1]), Integer.parseInt(size[2]));
                break;
            case "break":
                addBrokenMods();
                break;
            default:
                throw new IllegalArgumentException(USAGE);
        }
    }

    private boolean walk(String pages) {
        if (walk == null) {
            List<List<String>> more = new ArrayList<>();
            if (pages.equals("gallery")) more.addAll(Gallery.paths());
            else if (!pages.isEmpty()) for (String path : pages.split(" ")) more.add(Arrays.asList(path.split("/")));
            walk = new MenuWalk(game, picture, more);
        }
        if (walk.step()) return false;
        for (String problem : walk.problems()) log.accept("! menu walk: " + problem);
        if (walk.problems().isEmpty()) log.accept("PASS menu walk");
        walk = null;
        return true;
    }

    private void expect(String what, String wanted, String found) {
        if (!found.equals(wanted)) throw new IllegalArgumentException("menu " + what + ": found \"" + found + "\", expected \"" + wanted + "\"");
        log.accept("PASS menu " + what + ": " + found);
    }

    /** A real press through the X server, held for some ticks, so that mods that ask the window for the key see it too. */
    private static void press(String key) {
        try {
            new ProcessBuilder("python3", System.getProperty("menu.press"), key).inheritIO().start();
        } catch (IOException e) {
            throw new IllegalArgumentException("menu press: " + e);
        }
    }

    private void click(String part) {
        float[] at = call("middleOf", new Class<?>[] {String.class}, part);
        if (at == null) throw new IllegalArgumentException("menu: no part " + part + " in " + this.<Map<?, ?>>call("parts").keySet());
        mouse.button((int) at[0], (int) at[1], true);
        mouse.button((int) at[0], (int) at[1], false);
    }

    private <T> T call(String method) { return call(method, new Class<?>[0]); }

    @SuppressWarnings("unchecked")
    private <T> T call(String method, Class<?>[] types, Object... arguments) {
        Object view = game.view();
        if (view == null) throw new IllegalArgumentException("menu: it is not open, but " + game.screen());
        try {
            return (T) view.getClass().getMethod(method, types).invoke(view, arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("menu " + method + ": " + e + " " + e.getCause());
        }
    }

    /** Mods from the future whose callbacks throw: "broken" in all but its name and state, the other two in these. */
    private static void addBrokenMods() {
        Map<Object, Object> place;
        try {
            @SuppressWarnings("unchecked")
            Map<Object, Object> shared = (Map<Object, Object>) ManagementFactory.getPlatformMBeanServer()
                .getAttribute(new ObjectName("settingsui:type=mods,family=" + Family.NAME), "mods");
            place = shared;
        } catch (JMException e) {
            throw new IllegalArgumentException("menu break: " + e);
        }
        place.put("broken", broken(() -> "Broken", () -> true));
        place.put("broken-name", broken(() -> {
            throw new NoSuchMethodError("name");
        }, () -> true));
        place.put("broken-on", broken(() -> "Broken state", () -> {
            throw new StackOverflowError("on");
        }));
        place.put("broken-types", Collections.singletonMap("name", "no Supplier"));
        place.put(7, "no entry");
    }

    private static Map<String, Object> broken(Supplier<String> name, BooleanSupplier on) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("version", Integer.MAX_VALUE);
        entry.put("name", name);
        entry.put("on", on);
        entry.put("open", (Consumer<Runnable>) back -> {
            throw new NoClassDefFoundError("open");
        });
        entry.put("turn", (Consumer<Boolean>) to -> {
            throw new IllegalStateException("turn");
        });
        entry.put("home", (Runnable) () -> {
            throw new AbstractMethodError("home");
        });
        return entry;
    }
}

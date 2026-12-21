// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.internal.meet.Family;
import dev.albedo.settingsui.internal.meet.KeyPress;
import dev.albedo.settingsui.internal.meet.SharedPlace;
import dev.albedo.settingsui.internal.menu.Host;
import dev.albedo.settingsui.internal.port.MouseButtons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.launchwrapper.Launch;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public final class SettingsMenu {
    private static final KeyPress PRESS = new KeyPress();
    private static InstalledMod joined;
    private static Host host;
    private static BiConsumer<String, Throwable> log;
    private static Throwable problem;

    private SettingsMenu() {}

    public static String shareKey() { return SharedPlace.KEY; }

    public static void share(Map<Object, Object> place) { SharedPlace.use(place); }

    @SuppressWarnings("unchecked")
    private static void shareBlackboard() {
        Map<String, Object> board = Launch.blackboard;
        if (board == null) return;
        synchronized (board) {
            Object existing = board.get(SharedPlace.KEY);
            if (existing instanceof Map) {
                SharedPlace.use((Map<Object, Object>) existing);
                return;
            }
            Map<Object, Object> created = new ConcurrentHashMap<>();
            board.put(SharedPlace.KEY, created);
            SharedPlace.use(created);
        }
    }

    public static KeyBinding[] withKey(KeyBinding[] keys) {
        try {
            if (keyIn(keys) != null) return keys;
            KeyBinding[] more = Arrays.copyOf(keys, keys.length + 1);
            more[keys.length] = new KeyBinding(Family.KEY, KeyIds.code(Family.DEFAULT_KEY), "key.categories.misc");
            return more;
        } catch (Exception | LinkageError failed) {
            fail(failed);
            return keys;
        }
    }

    public static void join(InstalledMod mod, BiConsumer<String, Throwable> logger) {
        joined = mod;
        host = null;
        log = logger;
        if (problem != null) fail(problem);
    }

    public static Host host() {
        if (joined == null) return host;
        InstalledMod mod = joined;
        joined = null;
        try {
            shareBlackboard();
            host = Host.join(mod, new MinecraftGame(), log);
        } catch (Exception | LinkageError failed) {
            fail(failed);
        }
        return host;
    }

    private static void fail(Throwable failed) {
        host = null;
        problem = failed;
        if (log != null) log.accept("The settings menu cannot run", failed);
    }

    public static void tick() {
        if (host() == null) return;
        try {
            KeyBinding key = keyIn(settings().keyBindings);
            if (key == null) return;
            boolean clicked = false;
            while (key.isPressed()) clicked = true;
            boolean pressed = PRESS.pressed(clicked, isDown(key.getKeyCode()), current() != null);
            if (pressed && !isDown(Keyboard.KEY_F3)) host.keyPressed();
        } catch (Exception | LinkageError failed) {
            fail(failed);
        }
    }

    public static GuiScreen screen(GuiScreen parent) { return host() == null ? parent : new MenuScreen(parent); }

    public static void takeKey(String id) {
        KeyBinding key = keyIn(settings().keyBindings);
        if (key != null && key.getKeyCode() == key.getKeyCodeDefault()) set(key, id);
    }

    public static boolean isDown(String id) { return isDown(KeyIds.code(id)); }

    static boolean isDown(int code) {
        if (code > 0) return code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
        int button = MouseButtons.of(KeyIds.of(code));
        return button >= 0 && Mouse.isCreated() && button < Mouse.getButtonCount() && Mouse.isButtonDown(button);
    }

    static void set(KeyBinding key, String id) {
        settings().setOptionKeyBinding(key, KeyIds.code(id));
        KeyBinding.resetKeyBindingArrayAndHash();
    }

    static KeyBinding keyIn(KeyBinding[] keys) {
        for (KeyBinding key : keys) if (key.getKeyDescription().equals(Family.KEY)) return key;
        return null;
    }

    static GameSettings settings() { return Minecraft.getMinecraft().gameSettings; }

    public static GuiScreen current() { return Minecraft.getMinecraft().currentScreen; }

    public static void show(GuiScreen screen) { Minecraft.getMinecraft().displayGuiScreen(screen); }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.internal.meet.Family;
import dev.albedo.settingsui.internal.meet.KeyPress;
import dev.albedo.settingsui.internal.menu.Host;
import dev.albedo.settingsui.internal.port.MouseButtons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.Arrays;
import java.util.function.BiConsumer;

/**
 * What a mod calls: withKey from a mixin at the head of GameSettings.loadOptions, join when it starts, tick at the end of each client tick,
 * and screen for the button that the mod list has. Forge 1.8.9 wants a class there: MenuScreen.
 */
public final class SettingsMenu {
    private static final KeyPress PRESS = new KeyPress();
    /** Joined, but without a host yet. */
    private static InstalledMod joined;
    private static Host host;
    private static BiConsumer<String, Throwable> log;
    private static Throwable problem;

    private SettingsMenu() {}

    /** Before the game reads options.txt, so that it finds and keeps the key of the player. The first mod adds the key, the others find it. */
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

    /** logger: gets a text and a problem, which can be null. The menu comes with the first tick. */
    public static void join(InstalledMod mod, BiConsumer<String, Throwable> logger) {
        joined = mod;
        host = null;
        log = logger;
        if (problem != null) fail(problem);
    }

    /** Null before join, and when the menu cannot run. The game goes on without it then. */
    public static Host host() {
        if (joined == null) return host;
        InstalledMod mod = joined;
        joined = null;
        try {
            host = Host.join(mod, new MinecraftGame(), log);
        } catch (Exception | LinkageError failed) {
            fail(failed);
        }
        return host;
    }

    /** Before join nobody can write it down. */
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

    /** The settings of this mod. Its back arrow goes to parent. */
    public static GuiScreen screen(GuiScreen parent) { return host() == null ? parent : new MenuScreen(parent); }

    /** Makes the old settings key of a mod the shared key, when the player chose that and left the shared one as it was. Call it once. */
    public static void takeKey(String id) {
        KeyBinding key = keyIn(settings().keyBindings);
        if (key != null && key.getKeyCode() == key.getKeyCodeDefault()) set(key, id);
    }

    /** For the keys of a mod, such as "key.keyboard.f6". False for null. */
    public static boolean isDown(String id) { return isDown(KeyIds.code(id)); }

    /** The code of a mouse button is below 0. */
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

    /** Also null, for none. */
    public static void show(GuiScreen screen) { Minecraft.getMinecraft().displayGuiScreen(screen); }
}

// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import com.mojang.blaze3d.platform.InputConstants;
import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.internal.meet.Family;
import dev.albedo.settingsui.internal.meet.KeyPress;
import dev.albedo.settingsui.internal.meet.SharedPlace;
import dev.albedo.settingsui.internal.menu.Host;
import dev.albedo.settingsui.internal.port.MouseButtons;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;

import java.util.Arrays;
import java.util.Map;
import java.util.function.BiConsumer;

public final class SettingsMenu {
    private static final KeyPress PRESS = new KeyPress();
    private static final String DEBUG_KEY = "key.keyboard.f3";
    private static InstalledMod joined;
    private static Host host;
    private static BiConsumer<String, Throwable> log;
    private static Throwable problem;

    private SettingsMenu() {}

    /** Key under which this mod family shares its menu registry with sibling mods. */
    public static String shareKey() { return SharedPlace.KEY; }

    /** Installs the loader-provided cross-mod registry map before the first client tick. */
    public static void share(Map<Object, Object> place) { SharedPlace.use(place); }

    public static KeyMapping[] withKey(KeyMapping[] keys) {
        try {
            if (keyIn(keys) != null) return keys;
            KeyMapping[] more = Arrays.copyOf(keys, keys.length + 1);
            more[keys.length] = new KeyMapping(Family.KEY, InputConstants.getKey(Family.DEFAULT_KEY).getValue(),
                    //? if >=1.21.9 {
                    KeyMapping.Category.MISC);
                    //?} else {
                    /*"key.categories.misc");
                    *///?}
            return more;
        } catch (Exception | LinkageError failed) {
            fail(failed);
            return keys;
        }
    }

    /** logger: gets a text and a problem, which can be null. NeoForge starts the mods before there is a game,
        so the menu comes with the first tick. */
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
            host = Host.join(mod, new MinecraftGame(mod.id()), log);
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
            KeyMapping key = keyIn(Minecraft.getInstance().options.keyMappings);
            if (key == null) return;
            boolean clicked = false;
            while (key.consumeClick()) clicked = true;
            boolean pressed = PRESS.pressed(clicked, isDown(key.saveString()), current() != null);
            if (pressed && !isDown(DEBUG_KEY)) host.keyPressed();
        } catch (Exception | LinkageError failed) {
            fail(failed);
        }
    }

    /** The settings of this mod. Its back arrow goes to parent. */
    public static Screen screen(Screen parent) {
        return host() == null ? parent : new MenuScreen(host.menu(() -> show(parent)), surface());
    }

    /** Makes the old settings key of a mod the shared key, when the player chose that and left the shared one as it was. Call it once. */
    public static void takeKey(String id) {
        KeyMapping key = keyIn(Minecraft.getInstance().options.keyMappings);
        if (key != null && key.isDefault()) set(key, id);
    }

    /** For the keys of a mod, such as "key.keyboard.f6". False for null. */
    public static boolean isDown(String id) {
        int button = MouseButtons.of(id);
        if (button >= 0) return button < MouseButtons.GLFW_MOST && isButtonDown(button);
        InputConstants.Key key = id == null ? InputConstants.UNKNOWN : keyOf(id);
        if (key.getType() == InputConstants.Type.MOUSE || key.getValue() <= 0) return false;
        //? if >=26.3 {
        return InputConstants.isKeyDown(key.getValue());
        //?} elif >=1.21.9 {
        /*return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key.getValue());
        *///?} else {
        /*return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key.getValue());
        *///?}
    }

    /** button: as GLFW counts. */
    private static boolean isButtonDown(int button) {
        //? if >=26.3 {
        return MouseButtons.isDownIn(org.lwjgl.sdl.SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer) null, (java.nio.FloatBuffer) null), button);
        //?} elif >=1.21.9 {
        /*return org.lwjgl.glfw.GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().handle(), button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        *///?} else {
        /*return org.lwjgl.glfw.GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(), button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        *///?}
    }

    static void set(KeyMapping key, String id) {
        Options options = Minecraft.getInstance().options;
        key.setKey(id == null ? InputConstants.UNKNOWN : keyOf(id));
        options.save();
        KeyMapping.resetMapping();
    }

    static KeyMapping keyIn(KeyMapping[] keys) {
        for (KeyMapping key : keys) if (key.getName().equals(Family.KEY)) return key;
        return null;
    }

    static InputConstants.Key keyOf(String id) {
        try {
            return InputConstants.getKey(id);
        } catch (RuntimeException unknown) {
            return InputConstants.UNKNOWN;
        }
    }

    static GameSurface surface() { return ((MinecraftGame) host.game()).surface; }

    public static Screen current() {
        //? if >=26.2 {
        return Minecraft.getInstance().gui.screen();
        //?} else {
        /*return Minecraft.getInstance().screen;
        *///?}
    }

    /** Also null, for none. */
    public static void show(Screen screen) {
        //? if >=26.2 {
        Minecraft.getInstance().gui.setScreen(screen);
        //?} else {
        /*Minecraft.getInstance().setScreen(screen);
        *///?}
    }
}

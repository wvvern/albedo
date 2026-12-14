// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import dev.albedo.settingsui.internal.port.Game;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class MinecraftGame implements Game {
    final GameSurface surface;
    private final Minecraft mc = Minecraft.getInstance();

    MinecraftGame(String mod) {
        surface = new GameSurface(mod);
    }

    @Override public Path configFolder() { return mc.gameDirectory.toPath().resolve("config"); }

    @Override public String translate(String key) { return Language.getInstance().getOrDefault(key); }

    @Override public void show(View view) { SettingsMenu.show(new MenuScreen(view, surface)); }

    @Override public void close() { SettingsMenu.show(null); }

    @Override public String inventoryKey() { return idOf(mc.options.keyInventory); }

    @Override public boolean isDown(String id) { return SettingsMenu.isDown(id); }

    private static String idOf(KeyMapping key) { return key == null || key.isUnbound() ? null : key.saveString(); }

    @Override public String menuKey() { return idOf(SettingsMenu.keyIn(mc.options.keyMappings)); }

    @Override
    public void setMenuKey(String id) {
        KeyMapping key = SettingsMenu.keyIn(mc.options.keyMappings);
        if (key != null) SettingsMenu.set(key, id);
    }

    @Override
    public String nameOf(String id) {
        String name = SettingsMenu.keyOf(id).getDisplayName().getString();
        // Minecraft 1.16.5 has small letters.
        return name.length() == 1 ? name.toUpperCase(Locale.ROOT) : name;
    }

    @Override
    public List<String> usesOf(String id) {
        List<String> uses = new ArrayList<>();
        KeyMapping ours = SettingsMenu.keyIn(mc.options.keyMappings);
        for (KeyMapping key : mc.options.keyMappings) {
            if (key != ours && !needsF3(key.getName()) && !key.isUnbound() && key.saveString().equals(id)) uses.add(translate(key.getName()));
        }
        return uses;
    }

    /** Newer versions list the second keys of F3 among the controls. Alone they do nothing. */
    private static boolean needsF3(String name) {
        return name.startsWith("key.debug.") && !name.equals("key.debug.modifier") && !name.equals("key.debug.overlay");
    }

    @Override public String clipboard() { return mc.keyboardHandler.getClipboard(); }

    @Override public void copy(String text) { mc.keyboardHandler.setClipboard(text); }

    @Override
    public void say(String text) {
        //? if >=1.21.6 {
        mc.getNarrator().saySystemNow(text);
        //?} elif >=1.19 {
        /*mc.getNarrator().sayNow(text);
        *///?} else {
        /*net.minecraft.client.gui.chat.NarratorChatListener.INSTANCE.sayNow(text);
        *///?}
    }

    @Override
    public void typing(float[] place) {
        //? if >=26.1 {
        com.mojang.blaze3d.platform.TextInputManager input = mc.textInputManager();
        boolean starts = surface.typing == null && place != null, ends = surface.typing != null && place == null;
        if (place != null) input.setTextInputArea((int) place[0], (int) place[1], (int) place[2], (int) place[3]);
        //? if >=26.3 {
        if (starts) input.startTextInput(this);
        if (ends) input.stopTextInput(this);
        //?} else {
        /*if (starts) input.startTextInput();
        if (ends) input.stopTextInput();
        *///?}
        surface.typing = place;
        //?}
    }
}

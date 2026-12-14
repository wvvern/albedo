// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.game;

import dev.albedo.settingsui.internal.port.Game;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class MinecraftGame implements Game {
    final GameSurface surface = new GameSurface();

    @Override public Path configFolder() { return Version.gameFolder().toPath().resolve("config"); }

    @Override public String translate(String key) { return Version.translate(key); }

    @Override public void show(View view) { SettingsMenu.show(new MenuScreen(view, surface)); }

    @Override public void close() { SettingsMenu.show(null); }

    @Override public String inventoryKey() { return KeyIds.of(SettingsMenu.settings().keyBindInventory.getKeyCode()); }

    @Override public boolean isDown(String id) { return SettingsMenu.isDown(id); }

    @Override
    public String menuKey() {
        KeyBinding key = SettingsMenu.keyIn(SettingsMenu.settings().keyBindings);
        return key == null ? null : KeyIds.of(key.getKeyCode());
    }

    @Override
    public void setMenuKey(String id) {
        KeyBinding key = SettingsMenu.keyIn(SettingsMenu.settings().keyBindings);
        if (key != null) SettingsMenu.set(key, id);
    }

    @Override public String nameOf(String id) { return GameSettings.getKeyDisplayString(KeyIds.code(id)); }

    @Override
    public List<String> usesOf(String id) {
        List<String> uses = new ArrayList<>();
        KeyBinding[] keys = SettingsMenu.settings().keyBindings;
        KeyBinding ours = SettingsMenu.keyIn(keys);
        for (KeyBinding key : keys) {
            if (key != ours && id.equals(KeyIds.of(key.getKeyCode()))) uses.add(Version.translate(key.getKeyDescription()));
        }
        return uses;
    }

    @Override public String clipboard() { return GuiScreen.getClipboardString(); }

    @Override public void copy(String text) { GuiScreen.setClipboardString(text); }

    @Override public void say(String text) { Version.say(text); }

    /** These versions always send letters. */
    @Override public void typing(float[] place) {}
}

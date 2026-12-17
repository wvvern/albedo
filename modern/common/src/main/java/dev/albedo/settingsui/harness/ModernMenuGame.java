// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.harness;

import com.mojang.blaze3d.platform.InputConstants;
import dev.albedo.settingsui.game.GameSurface;
import dev.albedo.settingsui.game.SettingsMenu;
import dev.albedo.settingsui.internal.meet.Family;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
//? if >=1.21 {
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
//?} elif >=1.18 {
/*import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
*///?} else {
/*import net.minecraft.client.gui.screens.controls.ControlsScreen;
*///?}
import net.minecraft.client.resources.language.I18n;

import java.util.function.BiConsumer;

public final class ModernMenuGame implements MenuGame {
    private final BiConsumer<String, Throwable> log;

    public ModernMenuGame(BiConsumer<String, Throwable> log) {
        this.log = log;
    }

    private static Options options() { return Minecraft.getInstance().options; }

    @Override
    public Object view() {
        Object screen = SettingsMenu.current();
        try {
            return screen == null ? null : screen.getClass().getMethod("view").invoke(screen);
        } catch (ReflectiveOperationException noMenu) {
            return null;
        }
    }

    @Override public String screen() { return SettingsMenu.current() == null ? "none" : SettingsMenu.current().getClass().getName(); }

    @Override
    public void addGallery() {
        SettingsMenu.join(new Gallery("other", "Other mod"), log);
        SettingsMenu.host();
        SettingsMenu.join(new Gallery("lamps", "Lamps"), log);
    }

    @Override public void home() { SettingsMenu.host().keyPressed(); }

    @Override public void open() { SettingsMenu.host().open(null); }

    @Override
    public void size(int width, int height, int scale) {
        GameSurface.width = width;
        GameSurface.height = height;
        //? if >=1.19 {
        options().guiScale().set(scale);
        //?} else {
        /*options().guiScale = scale;
        *///?}
        //? if >=26.1 {
        Minecraft.getInstance().resizeGui();
        //?} else {
        /*Minecraft.getInstance().resizeDisplay();
        *///?}
    }

    @Override
    public String controls() {
        int entries = 0;
        String shown = "";
        for (KeyMapping key : options().keyMappings) {
            if (!key.getName().equals(Family.KEY)) continue;
            entries++;
            shown = I18n.get(key.getName()) + " = " + key.getTranslatedKeyMessage().getString();
        }
        return shown + ", " + entries + " entry";
    }

    @Override
    public void openControls() {
        //? if >=1.18 {
        SettingsMenu.show(new KeyBindsScreen(null, options()));
        //?} else {
        /*SettingsMenu.show(new ControlsScreen(null, options()));
        *///?}
    }

    @Override
    public void bind(String name) {
        for (KeyMapping key : options().keyMappings) {
            if (key.getName().equals(Family.KEY)) key.setKey(InputConstants.getKey(name));
        }
        KeyMapping.resetMapping();
        options().save();
    }
}

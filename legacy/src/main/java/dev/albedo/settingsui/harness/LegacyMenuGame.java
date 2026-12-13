// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.albedo.settingsui.harness;

import dev.albedo.settingsui.game.GameSurface;
import dev.albedo.settingsui.game.SettingsMenu;
import dev.albedo.settingsui.internal.meet.Family;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

import java.util.function.BiConsumer;

public final class LegacyMenuGame implements MenuGame {
    private final BiConsumer<String, Throwable> log;

    public LegacyMenuGame(BiConsumer<String, Throwable> log) {
        this.log = log;
    }

    private static GameSettings options() { return Minecraft.getMinecraft().gameSettings; }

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
        options().guiScale = scale;
    }

    @Override
    public String controls() {
        int entries = 0;
        String shown = "";
        for (KeyBinding key : options().keyBindings) {
            if (!key.getKeyDescription().equals(Family.KEY)) continue;
            entries++;
            shown = I18n.format(key.getKeyDescription()) + " = " + GameSettings.getKeyDisplayString(key.getKeyCode());
        }
        return shown + ", " + entries + " entry";
    }

    @Override public void openControls() { SettingsMenu.show(new GuiControls(null, options())); }

    /** The id goes the way of takeKey, because the codes of these versions are no names. */
    @Override public void bind(String id) { SettingsMenu.host().game().setMenuKey(id); }
}

package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.Keys;
import dev.albedo.core.config.Config;
import dev.albedo.core.config.Presets;
import dev.albedo.settingsui.api.Icon;
import dev.albedo.settingsui.api.InstalledMod;
import dev.albedo.settingsui.api.Menu;
import dev.albedo.settingsui.api.Pages;
import dev.albedo.settingsui.api.Text;
import dev.albedo.settingsui.api.Value;

import java.util.LinkedHashMap;
import java.util.Map;

/** Albedo in the settings menu. Its pictures stay between two visits. */
public final class AlbedoMenu implements InstalledMod {
    private static final String NO_KEY = "NONE";

    private final Albedo mod;
    final Previews previews;
    final TextureFilter filter;
    final Owners owners;

    public AlbedoMenu(Albedo mod) {
        this.mod = mod;
        previews = new Previews(mod.thumbnails(), () -> mod.settings().get().activeProfile(),
                e -> mod.platform().warn("Cannot make a picture of the menu", e));
        filter = new TextureFilter(mod::catalog, p -> mod.idle(Category.PARTICLES, p.get(Category.PARTICLES)));
        owners = new Owners(mod);
    }

    static Text word(String key, Object... args) { return Text.of(Albedo.MOD_ID + "." + key, args); }

    /** Built-in profiles and the copies that the mod makes of them have a name to read, others the one that the player typed. */
    static Text profile(String name) {
        if (Config.isBuiltIn(name)) return Text.of(Texts.builtIn(name));
        String from = Presets.copiedFrom(name);
        if (from == null) return Text.data(name);
        String number = name.substring(name.lastIndexOf('-') + 1);
        return number.equals("custom") ? word("profile.mine", profile(from)) : word("profile.mine_more", profile(from), number);
    }

    static Text useOf(Config.KeyBinds.Action action) {
        return word(action == Config.KeyBinds.Action.TOGGLE ? "key.toggle_use" : "key.cycle_profile_use");
    }

    @Override public String id() { return Albedo.MOD_ID; }

    @Override public Text name() { return word("name"); }

    @Override public Icon icon() { return Icon.PALETTE; }

    @Override public boolean isOn() { return mod.config().enabled(); }

    @Override public void turn(boolean on) { mod.turn(on); }

    @Override public Pages pages(Menu menu) { return new AlbedoPages(new Session(mod, this, menu)); }

    @Override
    public Map<Text, String> keys() {
        Map<Text, String> out = new LinkedHashMap<Text, String>();
        for (Config.KeyBinds.Action a : Config.KeyBinds.Action.values()) out.put(useOf(a), key(mod, a).get());
        return out;
    }

    static Value<String> key(Albedo mod, Config.KeyBinds.Action action) {
        return mod.settings().part(config -> Keys.idOf(config.keys().get(action)),
                (config, key) -> config.withKeys(config.keys().with(action, key == null ? NO_KEY : Keys.nameOf(key))));
    }
}

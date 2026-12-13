package dev.albedo.core.menu;

import dev.albedo.core.Albedo;
import dev.albedo.core.Category;
import dev.albedo.core.Keys;
import dev.albedo.core.config.Config;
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
    final Pictures pictures;
    final TextureFilter filter;
    final Owners owners;

    /** @param photos reads the small photos of the built-in profiles */
    public AlbedoMenu(Albedo mod, Photos.Reader photos) {
        this.mod = mod;
        pictures = new Pictures(mod.thumbnails(), photos, e -> mod.platform().warn("Cannot make a picture of the menu", e));
        filter = new TextureFilter(mod::catalog, p -> mod.idle(Category.PARTICLES, p.get(Category.PARTICLES)));
        owners = new Owners(mod);
    }

    static Text word(String key, Object... args) { return Text.of(Albedo.MOD_ID + "." + key, args); }

    static Text useOf(Config.KeyBinds.Action action) {
        return word(action == Config.KeyBinds.Action.TOGGLE ? "key.toggle_use" : "key.cycle_profile_use");
    }

    @Override public String id() { return Albedo.MOD_ID; }

    @Override public Text name() { return word("name"); }

    @Override public boolean isOn() { return mod.config().enabled(); }

    @Override public void turn(boolean on) { mod.turn(on); }

    @Override public Pages pages(Menu menu) { return new AlbedoPages(new Session(mod, this, menu)); }

    @Override
    public Map<Text, String> keys() {
        Map<Text, String> out = new LinkedHashMap<Text, String>();
        for (Config.KeyBinds.Action a : new Config.KeyBinds.Action[]{Config.KeyBinds.Action.TOGGLE, Config.KeyBinds.Action.CYCLE_PROFILE}) {
            out.put(useOf(a), key(mod, a).get());
        }
        return out;
    }

    static Value<String> key(Albedo mod, Config.KeyBinds.Action action) {
        return mod.settings().part(config -> {
            Keys.Key key = Keys.byName(config.keys().get(action));
            return key == null ? null : key.minecraftName;
        }, (config, key) -> {
            String name = key == null ? NO_KEY : Keys.nameOf(key);
            return name == null ? config : config.withKeys(config.keys().with(action, name));
        });
    }
}

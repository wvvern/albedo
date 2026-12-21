package dev.albedo.neoforge;

import dev.albedo.core.Albedo;
import dev.albedo.modern.ModernHooks;
import dev.albedo.settingsui.game.SettingsMenu;
import net.neoforged.api.distmarker.Dist;
//? if >=1.20.5 {
import net.neoforged.fml.ModContainer;
//?} else {
/*import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.ConfigScreenHandler;
*///?}
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
//? if >=1.20.5 {
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
//?}
import org.spongepowered.asm.service.IGlobalPropertyService;
import org.spongepowered.asm.service.IPropertyKey;
import org.spongepowered.asm.service.MixinService;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** NeoForge entrypoint: bootstraps Albedo and registers the mod list config screen. */
//? if >=1.20.5 {
@Mod(value = Albedo.MOD_ID, dist = Dist.CLIENT)
public final class AlbedoNeoForge {
    public AlbedoNeoForge(ModContainer container) {
        shareMenu();
        ModernHooks.configure("NeoForge", id -> ModList.get().isLoaded(id));
        ModernHooks.bootstrap(FMLPaths.CONFIGDIR.get().toFile());
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> SettingsMenu.screen(parent));
    }

    @SuppressWarnings("unchecked")
    private static void shareMenu() {
        IGlobalPropertyService board = MixinService.getGlobalPropertyService();
        synchronized (board) {
            IPropertyKey key = board.resolveKey(SettingsMenu.shareKey());
            Object existing = board.getProperty(key);
            if (existing instanceof Map) {
                SettingsMenu.share((Map<Object, Object>) existing);
                return;
            }
            Map<Object, Object> created = new ConcurrentHashMap<>();
            board.setProperty(key, created);
            SettingsMenu.share(created);
        }
    }
}
//?} else {
/*@Mod(Albedo.MOD_ID)
public final class AlbedoNeoForge {
    public AlbedoNeoForge() {
        // A dedicated server loads the mod and does nothing.
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        shareMenu();
        ModernHooks.configure("NeoForge", id -> ModList.get().isLoaded(id));
        ModernHooks.bootstrap(FMLPaths.CONFIGDIR.get().toFile());
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> SettingsMenu.screen(parent)));
    }

    @SuppressWarnings("unchecked")
    private static void shareMenu() {
        IGlobalPropertyService board = MixinService.getGlobalPropertyService();
        synchronized (board) {
            IPropertyKey key = board.resolveKey(SettingsMenu.shareKey());
            Object existing = board.getProperty(key);
            if (existing instanceof Map) {
                SettingsMenu.share((Map<Object, Object>) existing);
                return;
            }
            Map<Object, Object> created = new ConcurrentHashMap<>();
            board.setProperty(key, created);
            SettingsMenu.share(created);
        }
    }
}
*///?}

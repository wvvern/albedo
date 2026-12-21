package dev.albedo.fabric;

import dev.albedo.modern.ModernHooks;
import dev.albedo.settingsui.game.SettingsMenu;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ObjectShare;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AlbedoFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricLoader loader = FabricLoader.getInstance();
        shareMenu(loader.getObjectShare());
        ModernHooks.configure("Fabric", loader::isModLoaded);
        ModernHooks.bootstrap(loader.getConfigDir().toFile());
    }

    @SuppressWarnings("unchecked")
    private static void shareMenu(ObjectShare share) {
        Map<Object, Object> created = new ConcurrentHashMap<>();
        Object existing = share.putIfAbsent(SettingsMenu.shareKey(), created);
        SettingsMenu.share(existing instanceof Map ? (Map<Object, Object>) existing : created);
    }
}

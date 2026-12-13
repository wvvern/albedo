package dev.albedo.modern;

import com.mojang.blaze3d.platform.NativeImage;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.Platform;
import dev.albedo.settingsui.game.SettingsMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.server.packs.resources.Resource;
//? if >=1.18 {
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
//?} else {
/*import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
*///?}

import java.io.File;
import java.io.IOException;
//? if >=1.19
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

final class ModernPlatform implements Platform {
    static final String MINECRAFT = /*$ minecraft*/ "26.3";
    //? if >=1.18 {
    private static final Logger LOG = LoggerFactory.getLogger("albedo");
    //?} else {
    /*// The game before 1.18 logs with Log4j and has no SLF4J provider in the Forge dev run.
    private static final Logger LOG = LogManager.getLogger("albedo");
    *///?}

    private final File loaderConfigDir;

    /** Takes the config folder of the loader, or null when a mixin starts the mod before the loader entrypoint. */
    ModernPlatform(File loaderConfigDir) {
        this.loaderConfigDir = loaderConfigDir;
    }

    @Override
    public String describe() {
        String loader = classExists("net.neoforged.fml.loading.FMLLoader") ? "NeoForge"
                : classExists("net.minecraftforge.fml.loading.FMLLoader") ? "Forge" : "Fabric";
        return loader + " " + MINECRAFT;
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name, false, ModernPlatform.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    @Override
    public File configDir() {
        if (loaderConfigDir != null) return loaderConfigDir;
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.gameDirectory != null ? new File(mc.gameDirectory, "config") : new File("config");
    }

    @Override public void info(String message) { LOG.info(message); }

    @Override public void warn(String message, Throwable error) { LOG.warn(message, error); }

    @Override
    public void reloadResources() {
        long start = System.nanoTime();
        Minecraft.getInstance().reloadResourcePacks()
                .thenRun(() -> info("Reloaded all resources in " + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) + " ms"));
    }

    @Override
    public boolean finishRepaint() {
        try {
            // The new sprites go into the colors that Albedo painted, which the Chroma pass copies at the start of the next frame.
            if (TextureUploads.pending()) ChromaAtlases.restore();
            TextureUploads.flush();
            return true;
        } catch (RuntimeException e) {
            warn("Cannot draw the repainted sprites", e);
            return false;
        }
    }

    @Override
    public void rebuildChunks() {
        // The same step as after a resource reload, which Sodium replaces with its own rebuild.
        //? if >=26.2 {
        Minecraft.getInstance().levelExtractor.allChanged();
        //?} else {
        /*Minecraft.getInstance().levelRenderer.allChanged();
        *///?}
    }

    @Override
    public void showMessage(String message) {
        Minecraft mc = Minecraft.getInstance();
        //? if >=26.1 {
        if (mc.player != null) mc.player.sendOverlayMessage(ModernScreens.text(message));
        //?} else {
        /*mc.gui.setOverlayMessage(ModernScreens.text(message), false);
        *///?}
    }

    @Override
    public PixelBuffer.Heap texture(String location) throws IOException {
        //? if >=1.19 {
        Resource file = Minecraft.getInstance().getResourceManager().getResource(ModIds.parse(location)).orElse(null);
        if (file == null) return null;
        try (InputStream in = file.open(); NativeImage image = NativeImage.read(in)) {
            return PixelBuffer.Heap.copyOf(new NativeImagePixels(image));
        }
        //?} else {
        /*if (!Minecraft.getInstance().getResourceManager().hasResource(ModIds.parse(location))) return null;
        try (Resource file = Minecraft.getInstance().getResourceManager().getResource(ModIds.parse(location));
                NativeImage image = NativeImage.read(file.getInputStream())) {
            return PixelBuffer.Heap.copyOf(new NativeImagePixels(image));
        }
        *///?}
    }

    @Override public boolean isKeyDown(String id) { return SettingsMenu.isDown(id); }

    @Override public void takeMenuKey(String id) { SettingsMenu.takeKey(id); }

    @Override
    public String currentServer() {
        Minecraft mc = Minecraft.getInstance();
        ServerData data = mc.getCurrentServer();
        return mc.level == null || mc.isLocalServer() || data == null ? null : data.ip;
    }

    @Override public void openSettings() { SettingsMenu.host().open(null); }

    @Override
    public String clipboard() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    @Override
    public void setClipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }
}

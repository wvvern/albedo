package dev.albedo.core;

import java.io.File;
import java.io.IOException;

/** The port each loader and version adapter implements, which is the only way the core reaches the game. */
public interface Platform {
    /** A name for logs, for example "Fabric 1.21.1". */
    String describe();

    /** The game's config folder, which gets a folder of the core inside. */
    File configDir();

    void info(String message);

    void warn(String message, Throwable error);

    /** Reloads all resources and rebuilds chunks on the client thread, for what a repaint cannot reach. */
    void reloadResources();

    /**
     * Sends the uploads of a repaint to the GPU on the client thread, also after a failed upload.
     *
     * @return false when the uploads could not be sent, which makes the core reload resources
     */
    default boolean finishRepaint() {
        return true;
    }

    /** Rebuilds the chunk meshes, which hold block tints and lighting, on the client thread. */
    void rebuildChunks();

    /** Shows a short message to the player above the hotbar, also while the profile hides the action bar, on the client thread. */
    void showMessage(String message);

    /**
     * Reads a texture of the resource packs on any thread, as the game would load it.
     *
     * @param location such as "minecraft:textures/entity/steve.png"
     * @return null when no resource pack has it
     */
    PixelBuffer.Heap texture(String location) throws IOException;

    /** @param id such as "key.keyboard.f6" */
    boolean isKeyDown(String id);

    /** Makes the key the one that opens the settings menu of all mods, unless the player chose one for it already. */
    void takeMenuKey(String id);

    /** The address of the multiplayer server the player is on, or null in single player and the menus. */
    String currentServer();

    /** Opens the settings menu on the pages of this mod. */
    void openSettings();

    String clipboard();

    void setClipboard(String text);

}

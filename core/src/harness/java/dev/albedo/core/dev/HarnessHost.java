package dev.albedo.core.dev;

import dev.albedo.core.Keys;
import dev.albedo.settingsui.harness.MenuGame;

import java.util.List;
import java.util.UUID;

/** The port from the development harness to the game; implemented next to each version's adapter. */
public interface HarnessHost {
    /** The entity ids of {@link #addPlayer}, far above the ids that the server gives. */
    int PLAYER_ID = 1_000_000, SNEAKING_PLAYER_ID = 1_000_001, ARMORED_PLAYER_ID = 1_000_002;

    boolean inWorld();

    /** Whether the game still shows its loading screen, where no command runs, because the models can be missing. */
    default boolean loading() { return false; }

    void openWorld(String name);

    void runCommand(String command);

    /**
     * Adds a player that only the client has, in front of the place where the scene puts the camera.
     *
     * @param id the entity id, where each player has its own
     * @param armored whether the player wears an iron chestplate
     */
    void addPlayer(int id, String name, double x, boolean sneaking, boolean armored);

    /** The profile id of an added player, which gives it the skin Steve on all versions: they take 6 of 18, or an even one of 2. */
    static UUID profileId(int id) {
        return new UUID(0x4000, 0x4000 ^ (18L * (id - PLAYER_ID) + 6)); // the version 4 of a real player
    }

    /** Shows the cracks of a stage from 0 to 9 on a block, as when a player breaks it, for about 20 seconds. */
    void crack(int x, int y, int z, int stage);

    void setHudVisible(boolean visible);

    /** Shows an aqua message of the server above the hotbar. */
    default void overlay(String text) {
        runCommand("title @p actionbar {\"text\":\"" + text + "\",\"color\":\"aqua\"}");
    }

    void closeScreen();

    /**
     * Moves the pointer to a GUI position and presses or releases the left button through the game's own mouse handler,
     * as a real mouse does, and returns false when this version cannot do that.
     */
    boolean mouseButton(int guiX, int guiY, boolean down);

    /**
     * Sends a press or a release of a key into the entry point of the game that the window events call, as a real
     * keyboard does, and returns false when this version cannot do that.
     *
     * @param ctrl whether a Control key is held, for the versions that read it from the event
     */
    boolean key(Keys.Key key, boolean down, boolean ctrl);

    /**
     * Sends one typed character into the entry point of the game that the window events call, and returns false when
     * the window would drop it, for example because the game did not start text input.
     *
     * @param afterKey whether the key of the character went down just before, else the window sends the character as
     *        typed text with no key, as for a character that needs Shift or AltGr
     */
    boolean character(char c, boolean afterKey);

    boolean settingsOpen();

    MenuGame menu();

    void quit();

    /**
     * Mutes sound, disables the narrator, keeps the game running without focus and keeps the camera where the harness
     * aims it, and must be cheap because it runs every tick.
     */
    void quiet();

    /** Sets the field of view in degrees, in the range of the game option. */
    void setFov(int degrees);

    /**
     * Makes the draws of {@code draw} with the sharp sky shader, and later gives the pixels and the GPU time of one
     * draw to {@code done}.
     *
     * @return false while the shader compiles, or when this version or GPU has no sharp sky
     */
    boolean drawSharpSky(Harness.SkyDraw draw, SkyDone done);

    /** A new GPU timer of this version for the times of the GPU pass of Chroma, on the render thread. */
    ChromaTiming.GpuTimer chromaTimer();

    /** Gives the pixels of the last frame that the game drew to {@code done}, on any thread. */
    void framePixels(Harness.FramePixels done);

    /** The names of the hooks of this version that can miss their target with no error, which {@code DevMode.hookRan} counts. */
    List<String> hookNames();

    /** Whether the next frame draws clouds with visible pixels, from the state that the renderer reads. */
    boolean cloudsDrawn();
}

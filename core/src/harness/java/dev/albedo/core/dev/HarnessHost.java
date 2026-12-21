package dev.albedo.core.dev;

import dev.albedo.core.Keys;
import dev.albedo.settingsui.harness.MenuGame;

import java.util.List;
import java.util.UUID;

public interface HarnessHost {
    int PLAYER_ID = 1_000_000, SNEAKING_PLAYER_ID = 1_000_001, ARMORED_PLAYER_ID = 1_000_002;

    boolean inWorld();

    default boolean loading() { return false; }

    void openWorld(String name);

    void runCommand(String command);

    void addPlayer(int id, String name, double x, boolean sneaking, boolean armored);

    static UUID profileId(int id) {
        return new UUID(0x4000, 0x4000 ^ (18L * (id - PLAYER_ID) + 6)); // the version 4 of a real player
    }

    void crack(int x, int y, int z, int stage);

    void setHudVisible(boolean visible);

    default void overlay(String text) {
        runCommand("title @p actionbar {\"text\":\"" + text + "\",\"color\":\"aqua\"}");
    }

    void closeScreen();

    boolean mouseButton(int guiX, int guiY, boolean down);

    boolean key(Keys.Key key, boolean down, boolean ctrl);

    boolean character(char c, boolean afterKey);

    boolean settingsOpen();

    MenuGame menu();

    void quit();

    void quiet();

    void setFov(int degrees);

    boolean drawSharpSky(Harness.SkyDraw draw, SkyDone done);

    default boolean skyBakePending() { return false; }

    ChromaTiming.GpuTimer chromaTimer();

    void framePixels(Harness.FramePixels done);

    List<String> hookNames();

    boolean cloudsDrawn();
}

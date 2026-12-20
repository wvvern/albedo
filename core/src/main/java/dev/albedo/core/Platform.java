package dev.albedo.core;

import java.io.File;
import java.io.IOException;

public interface Platform {
    String describe();

    File configDir();

    void info(String message);

    void warn(String message, Throwable error);

    void reloadResources();

    default boolean finishRepaint() {
        return true;
    }

    default boolean shaderPackInUse() {
        return false;
    }

    void rebuildChunks();

    void showMessage(String message);

    PixelBuffer.Heap texture(String location) throws IOException;

    boolean isKeyDown(String id);

    String currentServer();

    String clipboard();

    void setClipboard(String text);
}

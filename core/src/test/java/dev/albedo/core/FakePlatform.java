package dev.albedo.core;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class FakePlatform implements Platform {
    private static final String CLIPBOARD = "#123456";

    private final File dir;
    public int reloads, rebuilds, uploads;
    public boolean flushFails;
    public String server;
    public String message;
    public final List<String> warnings = new ArrayList<String>();
    public String clipboard = CLIPBOARD;

    public FakePlatform(File dir) {
        this.dir = dir;
    }

    public void resetCounters() {
        reloads = rebuilds = uploads = 0;
    }

    public void reset() {
        resetCounters();
        flushFails = false;
        clipboard = CLIPBOARD;
        warnings.clear();
    }

    @Override public String describe() { return "test"; }
    @Override public File configDir() { return dir; }
    @Override public void info(String message) {}
    @Override public void warn(String message, Throwable error) { warnings.add(message); }
    @Override public String currentServer() { return server; }
    @Override public void reloadResources() { reloads++; }
    @Override public boolean finishRepaint() { return !flushFails; }
    @Override public void rebuildChunks() { rebuilds++; }
    @Override public void showMessage(String message) { this.message = message; }
    @Override public PixelBuffer.Heap texture(String location) { return null; }
    @Override public boolean isKeyDown(String id) { return false; }
    @Override public String clipboard() { return clipboard; }
    @Override public void setClipboard(String text) { clipboard = text; }
}

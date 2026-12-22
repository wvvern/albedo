package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.texture.ChromaFrames;

import java.util.Map;

/** Calls for the in-game tests. In a release jar nothing implements them, and each one is empty. */
public interface DevHooks {
    DevHooks NONE = new DevHooks() {};

    default void tick() {}

    default void frame(double seconds) {}

    default void hookRan(String hook) {}

    default double skySeconds(double running) { return running; }

    default void teamPainted(TeamColor team, Teams.Part part, String texture, Appearance look, PixelBuffer.Heap pixels) {}

    default void chromaRecolorBegin() {}

    default void chromaRecolorEnd() {}

    default void chromaRecolorCpu(long nanos) {}

    default void chromaFrameEnd(Map<Object, ? extends ChromaFrames.Target<?>> targets) {}
}

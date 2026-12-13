package dev.albedo.core;

import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.texture.ChromaFrames;
import dev.albedo.core.ui.ScreenInput;

import java.util.Map;

/** What a development build plugs into the game. Release jars hold no implementation, so the game always gets {@link #NONE}. */
public interface DevHooks {
    DevHooks NONE = new DevHooks() {};

    default void tick() {}

    /** Called on the render thread at the end of each frame. */
    default void frame(double seconds) {}

    /** A new input source for a settings screen. */
    default ScreenInput screenInput() { return ScreenInput.NONE; }

    /** One run of a hook that can miss its target with no error, from any thread; see {@link DevMode#hookRan}. */
    default void hookRan(String hook) {}

    /** The time of the sky clock in seconds, from the time that the clock has when it runs on its own. */
    default double skySeconds(double running) { return running; }

    /**
     * After a texture that a player wears got its copy for a team, on the render thread.
     *
     * @param look the look that painted the copy
     * @param pixels the pixels that the game draws
     */
    default void teamPainted(TeamColor team, Teams.Part part, String texture, Appearance look, PixelBuffer.Heap pixels) {}

    /** Before the GPU work of the Chroma pass at the start of a frame, on the render thread. */
    default void chromaRecolorBegin() {}

    default void chromaRecolorEnd() {}

    /** The CPU time of the Chroma pass at the start of a frame that came to the recolor or failed. */
    default void chromaRecolorCpu(long nanos) {}

    /** Before the GPU work of the Chroma pass at the end of a frame, on the render thread. */
    default void chromaRestoreBegin() {}

    /**
     * After the GPU work of the Chroma pass at the end of each frame.
     *
     * @param cpuNanos the CPU time of the pass at the end of the frame
     * @param targets the GPU targets of the pass by atlas name
     */
    default void chromaRestoreEnd(long cpuNanos, Map<Object, ? extends ChromaFrames.Target<?>> targets) {}
}

package dev.albedo.core;

import dev.albedo.core.ui.ScreenInput;

import java.util.List;

/** What a development build plugs into the game. Release jars hold no implementation, so the game always gets {@link #NONE}. */
public interface DevHooks {
    DevHooks NONE = new DevHooks() {};

    default void tick() {}

    /** Called on the render thread at the end of each frame. */
    default void frame(double seconds) {}

    /** A new input source for a settings screen. */
    default ScreenInput screenInput() { return ScreenInput.NONE; }

    /**
     * @param frames per frame in nanoseconds: CPU time of the pass, GPU time at the start of the frame, GPU time at its end
     * @param bytes the GPU memory of the pass
     */
    default void chromaTimes(List<long[]> frames, long bytes, String atlases) {}
}

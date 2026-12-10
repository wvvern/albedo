package dev.albedo.core.dev;

import dev.albedo.core.texture.ChromaFrames;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The timing of the GPU pass of Chroma for the command chromatime, which the Chroma hooks of {@link Harness} drive around
 * the recolor at the start of a frame and the restore at its end, on the render thread.
 */
public final class ChromaTiming {
    /** The GPU time between {@link #begin} and {@link #end}, which the GPU gives some frames later. */
    public interface GpuTimer extends AutoCloseable {
        void begin();

        void end();

        /** The time in nanoseconds, or -1 while the GPU did not give it yet. */
        long nanos();

        @Override
        void close();
    }

    /** Takes the times of the measured frames. */
    interface TimesSink {
        /**
         * @param frames for each frame in nanoseconds: the CPU time of the pass, the GPU time of the recolor and the GPU
         *     time of the restore
         * @param bytes the GPU memory of the pass
         * @param atlases the names of the atlases that the pass turns
         */
        void accept(List<long[]> frames, long bytes, String atlases);
    }

    private static final int RECOLOR = 0, RESTORE = 1;

    private final Supplier<? extends GpuTimer> timers;
    private final TimesSink sink;
    private int timedLeft;
    /** The timers of the measured frames whose GPU times did not come yet, in the order of the frames. */
    private final List<GpuTimer[]> pending = new ArrayList<GpuTimer[]>();
    /** The times of the measured frames, where the last {@code pending.size()} rows have only the CPU time. */
    private final List<long[]> times = new ArrayList<long[]>();
    /** The timers of this frame, or null when this frame is not measured. */
    private GpuTimer[] frame;
    private long recolorCpu;
    /** Whether the pass turned the colors of some atlas in the last frame. */
    private boolean moving;

    ChromaTiming(Supplier<? extends GpuTimer> timers, TimesSink sink) {
        this.timers = timers;
        this.sink = sink;
    }

    /** Measures the next frames, and returns false when the pass did not turn the colors of an atlas in the last frame. */
    boolean start(int frames) {
        if (!moving) return false;
        // A measurement that did not end yet gives way to the new one, and its timers close.
        for (GpuTimer[] t : pending) close(t);
        if (frame != null) close(frame);
        frame = null;
        times.clear();
        pending.clear();
        timedLeft = frames;
        return true;
    }

    /** Makes the timers of this frame when the harness measures it, and starts the time of the recolor. */
    void recolorBegin() {
        if (timedLeft > 0) frame = new GpuTimer[]{timers.get(), timers.get()};
        if (frame != null) frame[RECOLOR].begin();
    }

    void recolorEnd() {
        if (frame != null) frame[RECOLOR].end();
    }

    /** The CPU time of the pass at the start of this frame. */
    void recolorCpu(long nanos) {
        recolorCpu = nanos;
    }

    void restoreBegin() {
        if (frame != null) frame[RESTORE].begin();
    }

    /**
     * Ends a frame after the restore, which took {@code restoreCpu} nanoseconds on the CPU, takes the GPU times that the
     * GPU gave, and gives all times to the sink when the last measured frame has its times.
     *
     * @param targets the GPU targets of the pass by atlas name
     */
    void restoreEnd(long restoreCpu, Map<Object, ? extends ChromaFrames.Target<?>> targets) {
        moving = !targets.isEmpty();
        if (frame != null) {
            frame[RESTORE].end();
            pending.add(frame);
            times.add(new long[]{recolorCpu + restoreCpu});
            frame = null;
            timedLeft--;
        }
        if (pending.isEmpty()) return;
        int done = times.size() - pending.size();
        for (Iterator<GpuTimer[]> it = pending.iterator(); it.hasNext(); done++) {
            GpuTimer[] t = it.next();
            long recolor = t[RECOLOR].nanos(), restore = t[RESTORE].nanos();
            if (recolor < 0 || restore < 0) return;
            times.set(done, new long[]{times.get(done)[0], recolor, restore});
            close(t);
            it.remove();
        }
        if (timedLeft > 0) return;
        long bytes = 0;
        StringBuilder names = new StringBuilder();
        for (Map.Entry<Object, ? extends ChromaFrames.Target<?>> e : targets.entrySet()) {
            bytes += e.getValue().bytes();
            names.append(names.length() == 0 ? "" : ", ").append(e.getKey());
        }
        sink.accept(times, bytes, names.toString());
        times.clear();
    }

    private static void close(GpuTimer[] timers) {
        for (GpuTimer t : timers) t.close();
    }
}

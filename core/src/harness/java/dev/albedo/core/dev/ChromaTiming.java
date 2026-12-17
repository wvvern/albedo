package dev.albedo.core.dev;

import dev.albedo.core.texture.ChromaFrames;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ChromaTiming {
    public interface GpuTimer extends AutoCloseable {
        void begin();

        void end();

        long nanos();

        @Override
        void close();
    }

    interface TimesSink {
        void accept(List<long[]> frames, long bytes, String atlases);
    }

    private final Supplier<? extends GpuTimer> timers;
    private final TimesSink sink;
    private int timedLeft;
    private final List<GpuTimer> pending = new ArrayList<GpuTimer>();
    private final List<long[]> times = new ArrayList<long[]>();
    private GpuTimer frame;
    private long recolorCpu;
    private boolean moving;

    ChromaTiming(Supplier<? extends GpuTimer> timers, TimesSink sink) {
        this.timers = timers;
        this.sink = sink;
    }

    boolean start(int frames) {
        if (!moving) return false;
        // A measurement that did not end yet gives way to the new one, and its timers close.
        for (GpuTimer t : pending) t.close();
        if (frame != null) frame.close();
        frame = null;
        times.clear();
        pending.clear();
        timedLeft = frames;
        return true;
    }

    void recolorBegin() {
        if (timedLeft > 0) frame = timers.get();
        if (frame != null) frame.begin();
    }

    void recolorEnd() {
        if (frame != null) frame.end();
    }

    void recolorCpu(long nanos) {
        recolorCpu = nanos;
    }

    void frameEnd(Map<Object, ? extends ChromaFrames.Target<?>> targets) {
        moving = !targets.isEmpty();
        if (frame != null) {
            pending.add(frame);
            times.add(new long[]{recolorCpu});
            frame = null;
            timedLeft--;
        }
        if (pending.isEmpty()) return;
        int done = times.size() - pending.size();
        for (Iterator<GpuTimer> it = pending.iterator(); it.hasNext(); done++) {
            GpuTimer t = it.next();
            long gpu = t.nanos();
            if (gpu < 0) return;
            times.set(done, new long[]{times.get(done)[0], gpu});
            t.close();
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
}

package dev.albedo.modern;

//? if device_chroma {
import dev.albedo.core.dev.ChromaTiming;

import java.util.OptionalLong;

// A GPU timer around the work of the device Chroma pass for the harness, which the game allows only one at a time on 1.21.11.
final class HarnessChromaTimer implements ChromaTiming.GpuTimer {
    // The nanos() while the GPU timer is in use.
    private static final long UNAVAILABLE = 0;
    // Null when the GPU timer is in use; the pass calls nanos() only after begin().
    private HarnessDeviceTimer query;

    @Override
    public void begin() {
        try {
            query = HarnessDeviceTimer.begin();
        } catch (IllegalStateException e) {
            query = null;
        }
    }

    @Override
    public void end() {
        if (query != null) query.end();
    }

    @Override
    public long nanos() {
        if (query == null) return UNAVAILABLE;
        OptionalLong t = query.value();
        return t.isPresent() ? t.getAsLong() : -1;
    }

    @Override
    public void close() {
        if (query != null) query.close();
    }
}
//?}

package dev.albedo.modern;

//? if device_sky || renderpearl {
//? if renderpearl {
import com.mojang.renderpearl.api.commands.GpuQueryPool;
//?} elif >=26.2 {
/*import com.mojang.blaze3d.systems.GpuQueryPool;
*///?} elif >=1.21.11 {
/*import com.mojang.blaze3d.systems.GpuQuery;
*///?}
//? if >=1.21.11 {
import com.mojang.blaze3d.systems.RenderSystem;
//?}

import java.util.OptionalLong;

// A GPU time query, of the timestamps of the device from 26.2, of its time query from 1.21.11 and of the GL before it.
final class HarnessDeviceTimer {
    //? if >=26.2 {
    private final GpuQueryPool pool = RenderSystem.getDevice().createTimestampQueryPool(2);

    private HarnessDeviceTimer() {
        RenderSystem.getDevice().createCommandEncoder().writeTimestamp(pool, 0);
    }

    void end() {
        RenderSystem.getDevice().createCommandEncoder().writeTimestamp(pool, 1);
    }

    // The GPU time in nanoseconds, or empty while the GPU does not have it.
    OptionalLong value() {
        OptionalLong[] t = pool.getValues(0, 2);
        if (!t[0].isPresent() || !t[1].isPresent()) return OptionalLong.empty();
        return OptionalLong.of((long) ((t[1].getAsLong() - t[0].getAsLong()) * RenderSystem.getDevice().getDeviceInfo().timestampPeriod()));
    }

    void close() {
        pool.close();
    }
    //?} elif >=1.21.11 {
    /*private final GpuQuery query;

    private HarnessDeviceTimer() {
        query = RenderSystem.getDevice().createCommandEncoder().timerQueryBegin();
    }

    void end() {
        RenderSystem.getDevice().createCommandEncoder().timerQueryEnd(query);
    }

    OptionalLong value() {
        return query.getValue();
    }

    void close() {
        query.close();
    }
    *///?} else {
    /*private final HarnessGlTimeQuery query = new HarnessGlTimeQuery();

    private HarnessDeviceTimer() {
        query.begin();
    }

    void end() {
        query.end();
    }

    OptionalLong value() {
        return query.value();
    }

    void close() {
        query.close();
    }
    *///?}

    // Starts a time, and throws IllegalStateException when the game allows no second time query now.
    static HarnessDeviceTimer begin() {
        return new HarnessDeviceTimer();
    }
}
//?}

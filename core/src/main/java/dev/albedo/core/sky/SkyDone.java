package dev.albedo.core.sky;

/** Receives an offscreen sky image drawn for the test harness. */
public interface SkyDone {
    /** @param gpuNanos the GPU time of one draw, or -1 when the GPU did not give it */
    void accept(int[] argb, long gpuNanos);

    void fail(String reason);
}

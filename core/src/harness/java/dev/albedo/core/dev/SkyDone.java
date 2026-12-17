package dev.albedo.core.dev;

public interface SkyDone {
    void accept(int[] argb, long gpuNanos);

    void fail(String reason);
}

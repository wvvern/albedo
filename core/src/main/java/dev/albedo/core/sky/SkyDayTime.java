package dev.albedo.core.sky;

public final class SkyDayTime {
    static final long MAX_STEP = 100;

    private long previous;
    private long current;

    public void tick(long dayTime) {
        previous = current;
        current = dayTime;
    }

    public double at(float partialTick) {
        long step = current - previous;
        return step < 0 || step > MAX_STEP ? current : previous + step * (double) partialTick;
    }
}

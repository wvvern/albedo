package dev.albedo.core.dev;

final class SkyClockHold {
    private static final class Phase {
        final boolean held;
        final float heldSeconds;
        final double behind;

        Phase(boolean held, float heldSeconds, double behind) {
            this.held = held;
            this.heldSeconds = heldSeconds;
            this.behind = behind;
        }
    }

    private volatile Phase phase = new Phase(false, 0f, 0);

    void hold(float seconds) {
        phase = new Phase(true, seconds, 0);
    }

    void run(double running) {
        Phase p = phase;
        if (p.held) phase = new Phase(false, 0f, running - p.heldSeconds);
    }

    double seconds(double running) {
        Phase p = phase;
        return p.held ? p.heldSeconds : running - p.behind;
    }
}

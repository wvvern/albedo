package dev.albedo.core.dev;

/** The sky clock of the command {@code skyclock}, which holds the clock still at a time or lets it run on from there. */
final class SkyClockHold {
    /** The clock runs behind the time that it has on its own, or the harness holds it still at a time. */
    private static final class Phase {
        final boolean held;
        final float heldSeconds;
        /** The seconds that the clock is behind its own time, so that it runs on from the time where it was held. */
        final double behind;

        Phase(boolean held, float heldSeconds, double behind) {
            this.held = held;
            this.heldSeconds = heldSeconds;
            this.behind = behind;
        }
    }

    private volatile Phase phase = new Phase(false, 0f, 0);

    /** Holds the clock still at a time in seconds, so that a screenshot of the moving layers is the same each time. */
    void hold(float seconds) {
        phase = new Phase(true, seconds, 0);
    }

    /** Lets the clock run again after {@link #hold}, on from the held time, where {@code running} is the time of the clock on its own. */
    void run(double running) {
        Phase p = phase;
        if (p.held) phase = new Phase(false, 0f, running - p.heldSeconds);
    }

    /** The time of the clock from the time that it has on its own. */
    double seconds(double running) {
        Phase p = phase;
        return p.held ? p.heldSeconds : running - p.behind;
    }
}

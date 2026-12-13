package dev.albedo.core.config;

import java.util.Objects;

public final class Chroma {
    public static final int DEFAULT_SPEED = 30, DEFAULT_SATURATION = 50, DEFAULT_BRIGHTNESS = 50;
    public static final int MAX_SPEED = 100;
    /** Packed vec4-aligned float count covering speeds 0..MAX_SPEED for the GPU uniform block. */
    public static final int TURN_FLOATS = (MAX_SPEED / 4 + 1) * 4;
    static final long SLOWEST_PERIOD_MS = 120_000, FASTEST_PERIOD_MS = 2_000;
    public static final Chroma OFF = new Chroma(0, DEFAULT_SPEED, DEFAULT_SATURATION, DEFAULT_BRIGHTNESS);

    private final int strength, speed, saturation, brightness;
    private final boolean edge;

    public Chroma(int strength, int speed, int saturation, int brightness) {
        this(strength, speed, saturation, brightness, false);
    }

    public Chroma(int strength, int speed, int saturation, int brightness, boolean edge) {
        this.strength = strength;
        this.speed = speed;
        this.saturation = saturation;
        this.brightness = brightness;
        this.edge = edge;
    }

    public static Chroma of(int strength) {
        return OFF.withStrength(strength);
    }

    public int strength() { return strength; }
    public int speed() { return speed; }
    public int saturation() { return saturation; }
    public int brightness() { return brightness; }
    public boolean edge() { return edge; }

    public boolean isOn() { return strength > 0; }

    public boolean moves() { return strength > 0 && speed > 0; }

    public Chroma withStrength(int s) { return new Chroma(s, speed, saturation, brightness, edge); }

    public Chroma withOptions(int newSpeed, int newSaturation, int newBrightness) {
        return new Chroma(strength, newSpeed, newSaturation, newBrightness, edge);
    }

    public Chroma withSpeed(int s) { return withOptions(s, saturation, brightness); }

    public Chroma withEdge(boolean e) { return new Chroma(strength, speed, saturation, brightness, e); }

    /** Log-scaled cycle period in milliseconds: 120 s at speed 1 down to 2 s at speed 100. */
    public static double periodMs(int speed) {
        double t = (Math.max(1, Math.min(MAX_SPEED, speed)) - 1) / 99.0;
        return SLOWEST_PERIOD_MS * Math.pow((double) FASTEST_PERIOD_MS / SLOWEST_PERIOD_MS, t);
    }

    private static double turn(int speed, double seconds) {
        double turns = seconds * 1000 / periodMs(speed);
        return turns - Math.floor(turns);
    }

    /** Fills {@code out[speed]} with the fractional cycle turn at {@code seconds} for GPU lookup. */
    public static void turns(double seconds, float[] out) {
        out[0] = 0;
        for (int s = 1; s <= MAX_SPEED && s < out.length; s++) out[s] = (float) turn(s, seconds);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Chroma)) return false;
        Chroma c = (Chroma) o;
        return strength == c.strength && speed == c.speed && saturation == c.saturation && brightness == c.brightness && edge == c.edge;
    }

    @Override
    public int hashCode() { return Objects.hash(strength, speed, saturation, brightness, edge); }

    @Override
    public String toString() {
        return "Chroma[" + strength + ", speed " + speed + ", saturation " + saturation + ", brightness " + brightness + (edge ? ", edge" : "") + "]";
    }
}

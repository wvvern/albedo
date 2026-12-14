package dev.albedo.core.config;

/** Sky dome rotation settings around a celestial pole; amount 0 keeps the sky still. */
public final class SkyTurning {
    public static final int MAX_SPEED = 10;
    public static final int MAX_POLE_HEIGHT = 90;
    public static final int MAX_POLE = 359;
    public static final int MAX_TRAILS = 90;
    public static final int TRAIL_LIGHT = 50;
    public static final int DEFAULT_POLE_HEIGHT = 45;
    public static final int FULL_AMOUNT = 100;

    public enum Clock implements FileKey {
        WORLD,
        REAL
    }

    public enum Direction implements FileKey {
        REVERSE,
        NORMAL
    }

    public static final SkyTurning STILL = new SkyTurning(0, 1, Clock.WORLD, DEFAULT_POLE_HEIGHT, Direction.NORMAL, 0);
    public static final SkyTurning DEFAULT = new SkyTurning(FULL_AMOUNT, 1, Clock.REAL, DEFAULT_POLE_HEIGHT, Direction.NORMAL, 0);

    private final int amount, speed, poleHeight, pole, trails, trailLight;
    private final Clock clock;
    private final Direction direction;

    public SkyTurning(int amount, int speed, Clock clock, int poleHeight, Direction direction, int pole) {
        this(amount, speed, clock, poleHeight, direction, pole, 0, TRAIL_LIGHT);
    }

    public SkyTurning(int amount, int speed, Clock clock, int poleHeight, Direction direction, int pole, int trails, int trailLight) {
        this.amount = Range.clamp(amount, 0, FULL_AMOUNT);
        this.speed = Range.clamp(speed, 1, MAX_SPEED);
        this.clock = clock;
        this.poleHeight = Range.clamp(poleHeight, 0, MAX_POLE_HEIGHT);
        this.direction = direction;
        this.pole = Range.clamp(pole, 0, MAX_POLE);
        this.trails = Range.clamp(trails, 0, MAX_TRAILS);
        this.trailLight = Range.clamp(trailLight, 0, 100);
    }

    public int amount() { return amount; }

    public int speed() { return speed; }

    public Clock clock() { return clock; }

    public int poleHeight() { return poleHeight; }

    public Direction direction() { return direction; }

    public int pole() { return pole; }

    public int trails() { return trails; }

    public int trailLight() { return trailLight; }

    public boolean turns() { return amount > 0; }

    public boolean showsTrails() { return turns() && trails > 0; }

    /** Canonical bake key retaining only pole, direction, and trail settings when trails are active. */
    public SkyTurning baked() {
        return showsTrails() ? new SkyTurning(FULL_AMOUNT, 1, Clock.WORLD, poleHeight, direction, pole, trails, trailLight) : STILL;
    }

    public double turnsPerDay() { return speed * amount / (double) FULL_AMOUNT; }

    /** A whole number from 1 on, else in hundredths. */
    public SkyTurning withTurnsPerDay(double turns) {
        return turns < 1 ? withSpeed(1).withAmount(Math.max(1, (int) Math.round(turns * FULL_AMOUNT)))
                : withSpeed((int) Math.round(turns)).withAmount(FULL_AMOUNT);
    }

    public SkyTurning withAmount(int a) { return new SkyTurning(a, speed, clock, poleHeight, direction, pole, trails, trailLight); }

    public SkyTurning withSpeed(int s) { return new SkyTurning(amount, s, clock, poleHeight, direction, pole, trails, trailLight); }

    public SkyTurning withClock(Clock c) { return new SkyTurning(amount, speed, c, poleHeight, direction, pole, trails, trailLight); }

    public SkyTurning withPoleHeight(int h) { return new SkyTurning(amount, speed, clock, h, direction, pole, trails, trailLight); }

    public SkyTurning withDirection(Direction d) { return new SkyTurning(amount, speed, clock, poleHeight, d, pole, trails, trailLight); }

    public SkyTurning withPole(int p) { return new SkyTurning(amount, speed, clock, poleHeight, direction, p, trails, trailLight); }

    public SkyTurning withTrails(int t) { return new SkyTurning(amount, speed, clock, poleHeight, direction, pole, t, trailLight); }

    public SkyTurning withTrailLight(int l) { return new SkyTurning(amount, speed, clock, poleHeight, direction, pole, trails, l); }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof SkyTurning)) return false;
        SkyTurning t = (SkyTurning) o;
        return t.amount == amount && t.speed == speed && t.clock == clock && t.poleHeight == poleHeight && t.direction == direction
                && t.pole == pole && t.trails == trails && t.trailLight == trailLight;
    }

    @Override
    public int hashCode() {
        int h = ((((amount * 31 + speed) * 31 + clock.ordinal()) * 31 + poleHeight) * 31 + direction.ordinal()) * 31 + pole;
        return (h * 31 + trails) * 31 + trailLight;
    }
}

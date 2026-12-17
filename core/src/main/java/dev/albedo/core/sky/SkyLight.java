package dev.albedo.core.sky;

import dev.albedo.core.config.SkyDesign;

public final class SkyLight {
    static final float NIGHT = 0.65f;
    static final double DAY_TICKS = 24000;

    private SkyLight() {}

    public static float brightness(double dayTime, float rain, float thunder) {
        float day = SkyMath.smooth(0, 1, (float) (Math.cos(sunAngle(dayTime) * 2 * Math.PI) * 2.0 + 0.5));
        float weather = (1 - 0.3f * rain) * (1 - 0.6f * thunder);
        return Math.max(NIGHT, (NIGHT + (1 - NIGHT) * day) * weather);
    }

    static double sunAngle(double dayTime) {
        double d = daysFromNoon(dayTime);
        d -= Math.floor(d);
        double e = 0.5 - Math.cos(d * Math.PI) / 2.0;
        return (d * 2.0 + e) / 3.0;
    }

    static double sunTurns(double dayTime) {
        return Math.floor(daysFromNoon(dayTime)) + sunAngle(dayTime) - 0.5;
    }

    private static double daysFromNoon(double dayTime) {
        return dayTime / DAY_TICKS - 0.25;
    }

    public static float of(SkyDesign design, double dayTime, float rain, float thunder) {
        return design.light() == SkyDesign.Light.DAY_NIGHT ? brightness(dayTime, rain, thunder) : 1f;
    }
}

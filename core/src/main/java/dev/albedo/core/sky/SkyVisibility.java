package dev.albedo.core.sky;

public final class SkyVisibility {
    private SkyVisibility() {}

    public static boolean skipped(CameraFluid fluid, boolean blind, boolean dark) {
        return fluid == CameraFluid.LAVA || fluid == CameraFluid.POWDER_SNOW || blind || dark;
    }

    public static boolean fogHidesSky(CameraFluid fluid, boolean blind, boolean dark) {
        return fluid == CameraFluid.WATER || skipped(fluid, blind, dark);
    }
}

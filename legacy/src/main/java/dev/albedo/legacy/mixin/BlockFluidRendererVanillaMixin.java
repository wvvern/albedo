package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.renderer.BlockFluidRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(BlockFluidRenderer.class)
public abstract class BlockFluidRendererVanillaMixin {
    @ModifyConstant(method = "renderFluid", require = 0,
            slice = @Slice(to = @At(value = "CONSTANT", args = "doubleValue=8.0", ordinal = 0)),
            constant = @Constant(floatValue = 0.5f))
    private float albedo$fluidBottomShade(float shade) {
        return LegacyHooks.faceBrightness(shade);
    }

    @ModifyConstant(method = "renderFluid", require = 0,
            constant = {@Constant(floatValue = 0.8f), @Constant(floatValue = 0.6f)})
    private float albedo$fluidSideShade(float shade) {
        return LegacyHooks.faceBrightness(shade);
    }
}

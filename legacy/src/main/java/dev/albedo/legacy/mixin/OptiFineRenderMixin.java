package dev.albedo.legacy.mixin;

import net.minecraft.client.renderer.BlockFluidRenderer;
import net.minecraft.client.renderer.BlockModelRenderer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({BlockModelRenderer.class, BlockFluidRenderer.class})
public abstract class OptiFineRenderMixin {
}

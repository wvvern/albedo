package dev.albedo.modern.mixin;

//? if <1.21.2 {
/*import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {
        "me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer",
        "me.jellysquid.mods.sodium.client.render.pipeline.BlockRenderer"
}, remap = false)
public abstract class SodiumTintRedirectMixin {
    @Inject(method = "getVertexColors", require = 0, at = @At("RETURN"))
    private void albedo$tint(CallbackInfoReturnable<int[]> cir) {
        ModernHooks.whiteVertexColors(cir.getReturnValue());
    }

    @ModifyVariable(method = {"renderQuad", "renderQuadList"}, require = 0, at = @At(value = "INVOKE_ASSIGN",
            target = "Lme/jellysquid/mods/sodium/client/model/quad/blender/ColorBlender;getColors"))
    private int[] albedo$blendedColors(int[] colors) {
        return ModernHooks.untintedColors(colors);
    }

    @ModifyVariable(method = "renderQuad", require = 0, at = @At(value = "INVOKE_ASSIGN",
            target = "Lme/jellysquid/mods/sodium/client/model/quad/blender/BiomeColorBlender;getColors"))
    private int[] albedo$biomeColors(int[] colors) {
        return ModernHooks.untintedColors(colors);
    }
}
*///?}

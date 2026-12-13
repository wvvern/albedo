package dev.albedo.modern.mixin;

//? if >=1.21.6 {
import dev.albedo.modern.ModernHooks;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item icons of the screens, which the game draws once into an item atlas and again only for an animated item. */
@Mixin(ItemStackRenderState.class)
public abstract class ItemIconMixin {
    @Shadow private int activeLayerCount;
    @Shadow private ItemStackRenderState.LayerRenderState[] layers;

    @Inject(method = "isAnimated", at = @At("RETURN"), cancellable = true, require = 0)
    private void albedo$chromaMoves(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) return;
        for (int i = 0; i < activeLayerCount; i++) {
            if (ModernHooks.itemIconMoves((ItemLayerAccessor) layers[i])) {
                cir.setReturnValue(true);
                return;
            }
        }
    }
}
//?}

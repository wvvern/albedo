package dev.albedo.modern.mixin;

//? if >=26.4 {
import dev.albedo.modern.ModernHooks;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AtlasManager.class)
public abstract class AtlasManagerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void albedo$tick(CallbackInfo ci) {
        ModernHooks.texturesTick();
    }
}
//?}

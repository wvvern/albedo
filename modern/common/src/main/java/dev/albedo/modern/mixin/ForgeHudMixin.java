package dev.albedo.modern.mixin;

//? if <1.20.5 {
/*import dev.albedo.core.config.Toggle;
import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Titles and action bar off in the HUD class of Forge (which has two names) and NeoForge, which replaces Gui.render. The methods
// are not in Minecraft, so they have no mapping, and Fabric has none of the classes.
@Pseudo
@Mixin(targets = {"net.minecraftforge.client.gui.ForgeIngameGui", "net.minecraftforge.client.gui.overlay.ForgeGui",
        "net.neoforged.neoforge.client.gui.overlay.ExtendedGui"}, remap = false, priority = 500) // as HudMixin
public abstract class ForgeHudMixin {
    @Inject(method = "renderTitle", require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$titles(CallbackInfo ci) {
        if (ModernHooks.hides(Toggle.TITLES)) ci.cancel();
    }

    @Inject(method = "renderRecordOverlay", require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$actionBar(CallbackInfo ci) {
        if (ModernHooks.hidesActionBar((HudAccessor) this)) ci.cancel();
    }
}
*///?}

package dev.albedo.legacy.mixin;

import dev.albedo.core.config.Toggle;
import dev.albedo.legacy.LegacyHooks;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiIngameForge.class, priority = 500) // before other mods, which then open nothing that they cannot close
public abstract class HudMixin {
    @Inject(method = "renderTitle", remap = false, at = @At("HEAD"), cancellable = true)
    private void albedo$titles(int width, int height, float partialTicks, CallbackInfo ci) {
        if (LegacyHooks.hides(Toggle.TITLES)) ci.cancel();
    }

    @Redirect(method = "renderGameOverlay", require = 0, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, remap = false,
            target = "Lnet/minecraftforge/client/GuiIngameForge;renderObjective:Z"))
    private boolean albedo$scoreboard() {
        return !LegacyHooks.hides(Toggle.SCOREBOARD) && GuiIngameForge.renderObjective;
    }
}

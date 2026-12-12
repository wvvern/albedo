package dev.albedo.legacy.mixin;

import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngame;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Action bar off: Forge skips the line above the hotbar, but not the name of the held item. */
@Mixin(value = GuiIngameForge.class, priority = 500) // as HudMixin
public abstract class ActionBarMixin extends GuiIngame {
    private ActionBarMixin(Minecraft mc) {
        super(mc);
    }

    @Inject(method = "renderRecordOverlay", remap = false, at = @At("HEAD"), cancellable = true)
    private void albedo$actionBar(int width, int height, float partialTicks, CallbackInfo ci) {
        if (LegacyHooks.hidesActionBar(overlayMessage)) ci.cancel();
    }
}

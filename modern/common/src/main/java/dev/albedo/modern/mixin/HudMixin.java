package dev.albedo.modern.mixin;

import dev.albedo.core.config.Toggle;
import dev.albedo.modern.ModernHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Titles, action bar and scoreboard off: the HUD skips them as if there were nothing to show. Forge and NeoForge before 1.20.5
 * draw the first two in their own HUD class ({@code ForgeHudMixin}). The low priority runs the cancels before the hooks of other
 * mods, which then open nothing that they cannot close, and lets a redirect of another mod win.
 */
//? if >=26.2 {
@Mixin(value = net.minecraft.client.gui.Hud.class, priority = 500)
//?} else {
/*@Mixin(value = net.minecraft.client.gui.Gui.class, priority = 500)
*///?}
public abstract class HudMixin {
    @Inject(method = "displayScoreboardSidebar", require = 0, at = @At("HEAD"), cancellable = true)
    private void albedo$scoreboard(CallbackInfo ci) {
        if (ModernHooks.hides(Toggle.SCOREBOARD)) ci.cancel();
    }

    //? if >=1.20.5 {
    //? if >=26.1 {
    @Inject(method = "extractTitle", require = 0, at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "renderTitle", require = 0, at = @At("HEAD"), cancellable = true)
    *///?}
    private void albedo$titles(CallbackInfo ci) {
        if (ModernHooks.hides(Toggle.TITLES)) ci.cancel();
    }

    //? if >=26.1 {
    @Inject(method = "extractOverlayMessage", require = 0, at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "renderOverlayMessage", require = 0, at = @At("HEAD"), cancellable = true)
    *///?}
    private void albedo$actionBar(CallbackInfo ci) {
        if (ModernHooks.hidesActionBar((HudAccessor) this)) ci.cancel();
    }
    //?} else {
    /*@org.spongepowered.asm.mixin.Shadow private net.minecraft.network.chat.Component title;

    // One large method draws the HUD, and the first read of each text is the null check that skips all of its drawing.
    @org.spongepowered.asm.mixin.injection.Redirect(method = "render", require = 0, at = @At(value = "FIELD", ordinal = 0,
            target = "Lnet/minecraft/client/gui/Gui;title:Lnet/minecraft/network/chat/Component;"))
    private net.minecraft.network.chat.Component albedo$titles(net.minecraft.client.gui.Gui gui) {
        return ModernHooks.hides(Toggle.TITLES) ? null : title;
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "render", require = 0, at = @At(value = "FIELD", ordinal = 0,
            target = "Lnet/minecraft/client/gui/Gui;overlayMessageString:Lnet/minecraft/network/chat/Component;"))
    private net.minecraft.network.chat.Component albedo$actionBar(net.minecraft.client.gui.Gui gui) {
        return ModernHooks.hidesActionBar((HudAccessor) this) ? null : ((HudAccessor) this).albedo$actionBar();
    }
    *///?}
}

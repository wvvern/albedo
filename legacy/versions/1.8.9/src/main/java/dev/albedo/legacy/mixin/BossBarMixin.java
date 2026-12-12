package dev.albedo.legacy.mixin;

import dev.albedo.core.config.Toggle;
import dev.albedo.legacy.LegacyHooks;
import net.minecraft.client.gui.GuiIngame;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boss bar off: the drawing stops after it counts the time of the bar down, because the boss music plays until that time is 0. */
@Mixin(value = GuiIngame.class, priority = 500) // as HudMixin
public abstract class BossBarMixin {
    @Inject(method = "renderBossHealth", require = 0, cancellable = true, at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
            target = "Lnet/minecraft/entity/boss/BossStatus;statusBarTime:I", shift = At.Shift.AFTER))
    private void albedo$bossBars(CallbackInfo ci) {
        if (LegacyHooks.hides(Toggle.BOSS_BARS)) ci.cancel();
    }
}

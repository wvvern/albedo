package dev.albedo.modern.mixin;

//? if gl_fixed {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.math.Matrix4f;
import dev.albedo.modern.FixedSky;
import dev.albedo.modern.ModernSky;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The sky hooks of the fixed function versions: the custom sky takes the place of the sky disc, and the sky that waits for the
// solid world draws after the cutout layer.
@Mixin(LevelRenderer.class)
public abstract class FixedSkyMixin {
    @Shadow @Nullable private VertexBuffer skyBuffer;
    @Shadow @Nullable private VertexBuffer starBuffer;
    @Shadow @Nullable private VertexBuffer darkBuffer;

    @Redirect(method = "renderSky", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;draw(Lcom/mojang/math/Matrix4f;I)V"))
    private void albedo$skyBuffer(VertexBuffer buffer, Matrix4f matrix, int mode) {
        if (buffer == skyBuffer) {
            if (!FixedSky.draw(matrix)) buffer.draw(matrix, mode);
        } else if (buffer == starBuffer) {
            if (!ModernSky.hidesStarsThisPass()) buffer.draw(matrix, mode);
        } else if (buffer == darkBuffer) {
            if (!ModernSky.replacedDisc()) buffer.draw(matrix, mode);
        } else {
            buffer.draw(matrix, mode);
        }
    }

    @Redirect(method = "renderSky", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/DimensionSpecialEffects;getSunriseColor(FF)[F"))
    private float[] albedo$sunrise(DimensionSpecialEffects effects, float timeOfDay, float partialTick) {
        return ModernSky.replacedDisc() ? null : effects.getSunriseColor(timeOfDay, partialTick);
    }

    @Inject(method = "renderChunkLayer", at = @At("TAIL"), require = 0)
    private void albedo$skyAfterSolid(RenderType type, PoseStack pose, double x, double y, double z, CallbackInfo ci) {
        FixedSky.afterLayer(type);
    }
}
*///?}

package dev.albedo.modern.mixin;

//? if gl_core {
/*import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.albedo.modern.GlSky;
import dev.albedo.modern.ModernSky;
import net.minecraft.client.renderer.ShaderInstance;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
//? if >=1.20.5 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//?} else {
/^import net.minecraft.client.renderer.DimensionSpecialEffects;
import org.spongepowered.asm.mixin.injection.Redirect;
^///?}
//? if >=1.19.3 {
import org.joml.Matrix4f;
//?} else {
/^import com.mojang.math.Matrix4f;
^///?}

// Draws the custom sky in place of the sky disc of renderSky, and leaves out the dark lower disc, the sunrise fan (the glow
// layers take its place) and the stars when the sky hides them.
@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class GlRenderSkyMixin {
    //? if >=1.19.3 {
    private static final String DRAW = "Lcom/mojang/blaze3d/vertex/VertexBuffer;drawWithShader(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;"
            + "Lnet/minecraft/client/renderer/ShaderInstance;)V";
    //?} else {
    /^private static final String DRAW = "Lcom/mojang/blaze3d/vertex/VertexBuffer;drawWithShader(Lcom/mojang/math/Matrix4f;Lcom/mojang/math/Matrix4f;"
            + "Lnet/minecraft/client/renderer/ShaderInstance;)V";
    ^///?}
    private static final String SUNRISE = "Lnet/minecraft/client/renderer/DimensionSpecialEffects;getSunriseColor(FF)[F";

    @Shadow @Nullable private VertexBuffer skyBuffer;
    @Shadow @Nullable private VertexBuffer starBuffer;
    @Shadow @Nullable private VertexBuffer darkBuffer;

    //? if >=1.20.5 {
    @WrapOperation(method = "renderSky", at = @At(value = "INVOKE", target = DRAW))
    private void albedo$skyBuffer(VertexBuffer buffer, Matrix4f modelView, Matrix4f projection, ShaderInstance shader,
                                  Operation<Void> original) {
        if (buffer == skyBuffer) {
            if (!GlSky.draw(modelView, projection)) original.call(buffer, modelView, projection, shader);
        } else if (buffer == starBuffer) {
            if (!ModernSky.hidesStarsThisPass()) original.call(buffer, modelView, projection, shader);
        } else if (buffer == darkBuffer) {
            if (!ModernSky.replacedDisc()) original.call(buffer, modelView, projection, shader);
        } else {
            original.call(buffer, modelView, projection, shader);
        }
    }

    @ModifyExpressionValue(method = "renderSky", at = @At(value = "INVOKE", target = SUNRISE))
    private float[] albedo$sunrise(float[] original) {
        return ModernSky.replacedDisc() ? null : original;
    }
    //?} else {
    /^@Redirect(method = "renderSky", at = @At(value = "INVOKE", target = DRAW))
    private void albedo$skyBuffer(VertexBuffer buffer, Matrix4f modelView, Matrix4f projection, ShaderInstance shader) {
        if (buffer == skyBuffer) {
            if (!GlSky.draw(modelView, projection)) buffer.drawWithShader(modelView, projection, shader);
        } else if (buffer == starBuffer) {
            if (!ModernSky.hidesStarsThisPass()) buffer.drawWithShader(modelView, projection, shader);
        } else if (buffer == darkBuffer) {
            if (!ModernSky.replacedDisc()) buffer.drawWithShader(modelView, projection, shader);
        } else {
            buffer.drawWithShader(modelView, projection, shader);
        }
    }

    @Redirect(method = "renderSky", at = @At(value = "INVOKE", target = SUNRISE))
    private float[] albedo$sunrise(DimensionSpecialEffects effects, float timeOfDay, float partialTick) {
        return ModernSky.replacedDisc() ? null : effects.getSunriseColor(timeOfDay, partialTick);
    }
    ^///?}
}
*///?}

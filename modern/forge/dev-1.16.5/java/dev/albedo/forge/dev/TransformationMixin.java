package dev.albedo.forge.dev;

import com.mojang.math.Transformation;
import net.minecraftforge.client.extensions.IForgeTransformationMatrix;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Transformation.class)
public abstract class TransformationMixin implements IForgeTransformationMatrix {
    public Transformation func_227987_b_() {
        return inverse();
    }

    public Transformation func_227985_a_(Transformation other) {
        return compose(other);
    }
}

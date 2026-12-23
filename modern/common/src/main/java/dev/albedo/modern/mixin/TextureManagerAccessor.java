package dev.albedo.modern.mixin;

//? if <26.4
/*import net.minecraft.client.renderer.texture.AbstractTexture;*/
import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(TextureManager.class)
public interface TextureManagerAccessor {
    //? if >=26.4 {
    @Accessor("byPath")
    Map<?, ?> albedo$byPath();
    //?} else {
    /*@Accessor("byPath")
    Map<?, AbstractTexture> albedo$byPath();
    *///?}
}

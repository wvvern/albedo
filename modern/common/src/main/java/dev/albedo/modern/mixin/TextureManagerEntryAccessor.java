package dev.albedo.modern.mixin;

//? if >=26.4 {
import net.minecraft.client.renderer.texture.TextureHandle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.renderer.texture.TextureManager$Entry")
public interface TextureManagerEntryAccessor {
    @Accessor("current")
    TextureHandle albedo$current();
}
//?}

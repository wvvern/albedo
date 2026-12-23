package dev.albedo.modern.mixin;

//? if <26.4 {
/*import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

//? if >=1.21.11 {
@Mixin(net.minecraft.client.renderer.texture.ReloadableTexture.class)
public interface TextureUploadInvoker {
    @Invoker("doLoad")
    void albedo$doLoad(NativeImage image);
}
//?} elif >=1.21.4 {
/^@Mixin(net.minecraft.client.renderer.texture.ReloadableTexture.class)
public interface TextureUploadInvoker {
    @Invoker("doLoad")
    void albedo$doLoad(NativeImage image, boolean blur, boolean clamp);
}
^///?} else {
/^@Mixin(net.minecraft.client.renderer.texture.SimpleTexture.class)
public interface TextureUploadInvoker {
    @Invoker("doLoad")
    void albedo$doLoad(NativeImage image, boolean blur, boolean clamp);
}
^///?}
*///?}

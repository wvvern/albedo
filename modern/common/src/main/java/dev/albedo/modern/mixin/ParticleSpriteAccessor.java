package dev.albedo.modern.mixin;

//? if <1.21.9 {
/*import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/^* The sprite of a particle, which each particle has since 1.21.9. ^/
@Mixin(TextureSheetParticle.class)
public interface ParticleSpriteAccessor {
    @Accessor("sprite")
    TextureAtlasSprite albedo$sprite();
}
*///?}

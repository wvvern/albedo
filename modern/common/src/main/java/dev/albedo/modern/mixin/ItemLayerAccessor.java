package dev.albedo.modern.mixin;

//? if >=1.21.6 {
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What one layer of an item draws. */
@Mixin(ItemStackRenderState.LayerRenderState.class)
public interface ItemLayerAccessor {
    //? if renderpearl {
    @Accessor("quads")
    net.minecraft.client.resources.model.geometry.ItemQuads albedo$quads();
    //?} elif >=26.1 {
    /*@Accessor("quads")
    java.util.List<net.minecraft.client.resources.model.geometry.BakedQuad> albedo$quads();
    *///?} else {
    /*@Accessor("quads")
    java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> albedo$quads();
    *///?}

    @Accessor("specialRenderer")
    SpecialModelRenderer<Object> albedo$specialRenderer();
}
//?}

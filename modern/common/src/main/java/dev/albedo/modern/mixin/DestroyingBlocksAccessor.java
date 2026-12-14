package dev.albedo.modern.mixin;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.server.level.BlockDestructionProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The blocks that break now, with the stage of their cracks. */
//? if >=26.2 {
@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
//?} else {
/*@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
*///?}
public interface DestroyingBlocksAccessor {
    @Accessor("destroyingBlocks")
    Int2ObjectMap<BlockDestructionProgress> albedo$destroyingBlocks();
}

package dev.albedo.modern;

import dev.albedo.core.Albedo;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.texture.Cracks;
import dev.albedo.core.texture.TextureStore;
import dev.albedo.modern.mixin.DestroyingBlocksAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.BlockDestructionProgress;

import java.util.BitSet;

final class WorldCracks {
    private static final Cracks CRACKS = new Cracks();
    private static final BitSet STAGES = new BitSet();

    private WorldCracks() {}

    static TextureStore.Upload upload(String location, TextureStore.Upload upload) {
        if (upload == null || !Cracks.is(location)) return upload;
        return new TextureStore.Upload() {
            @Override
            public boolean upload(PixelBuffer pixels) throws Exception {
                return upload.upload(pixels);
            }

            @Override
            public boolean gpuHue() {
                return ChromaAtlases.gpuHue();
            }
        };
    }

    static void frameStart() {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null) return;
        STAGES.clear();
        //? if >=26.2 {
        Object owner = game.level;
        //?} else {
        /*Object owner = game.levelRenderer;
        *///?}
        for (BlockDestructionProgress p : ((DestroyingBlocksAccessor) owner).albedo$destroyingBlocks().values()) {
            if (p.getProgress() >= 0) STAGES.set(p.getProgress());
        }
        Albedo.moveCracks(CRACKS, STAGES);
    }
}

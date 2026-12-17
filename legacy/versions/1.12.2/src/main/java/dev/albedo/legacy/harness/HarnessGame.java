package dev.albedo.legacy.harness;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import java.util.List;

public final class HarnessGame {
    private HarnessGame() {}

    public static EntityPlayerSP player() {
        return Minecraft.getMinecraft().player;
    }

    public static void openFlatWorld(String name) {
        WorldSettings settings = new WorldSettings(42L, GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands();
        Minecraft.getMinecraft().launchIntegratedServer(name, name, settings);
    }

    public static List<EntityPlayerMP> players(MinecraftServer server) {
        return server.getPlayerList().getPlayers();
    }

    public static void crack(int x, int y, int z, int stage) {
        BlockPos pos = new BlockPos(x, y, z);
        Minecraft.getMinecraft().world.sendBlockBreakProgress(pos.hashCode(), pos, stage);
    }

    public static void mute() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.getSoundLevel(SoundCategory.MASTER) != 0f) mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 0f);
    }
}

package dev.albedo.legacy.harness;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import java.util.List;

/** The calls of the harness into the game that differ by version. */
public final class HarnessGame {
    private HarnessGame() {}

    public static EntityPlayerSP player() {
        return Minecraft.getMinecraft().thePlayer;
    }

    /** Opens the save with this name, or makes it as a flat creative world with commands. */
    public static void openFlatWorld(String name) {
        WorldSettings settings = new WorldSettings(42L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands();
        Minecraft.getMinecraft().launchIntegratedServer(name, name, settings);
    }

    public static List<EntityPlayerMP> players(MinecraftServer server) {
        return server.getConfigurationManager().playerEntityList;
    }

    public static void mute() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.getSoundLevel(SoundCategory.MASTER) != 0f) mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 0f);
    }
}

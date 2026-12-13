package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/** Forge mod entrypoint for legacy versions. */
@Mod(modid = Albedo.MOD_ID, name = Albedo.NAME, useMetadata = true,
        clientSideOnly = true, guiFactory = "dev.albedo.legacy.GuiFactory",
        acceptedMinecraftVersions = "[" + net.minecraftforge.common.ForgeVersion.mcVersion + "]")
public class AlbedoForge {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LegacyHooks.bootstrap();
    }
}

package dev.albedo.legacy;

import dev.albedo.core.Albedo;
import dev.albedo.core.DevMode;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.texture.TeamTextures;
import dev.albedo.core.texture.TextureClassifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

/** Twin of modern {@code TeamLooks}, which swaps the textures that the game binds while it draws a player with a team look. */
public final class LegacyTeams {
    private static final TeamTextures<ResourceLocation> COPIES = new TeamTextures<ResourceLocation>(new Backend());
    /** The player with a team look that the game draws now, or null. */
    private static AbstractClientPlayer player;
    private static TeamColor team;
    /** The last texture that the game bound for the player, and what it got: each letter of a name tag binds the font again. */
    private static ResourceLocation last, bound;

    private LegacyTeams() {}

    /** The only place that makes and frees copies. */
    static void frameStart() {
        end(); // another mod can cancel the draw of a player after begin
        Albedo.updateTeams(COPIES);
    }

    public static void begin(AbstractClientPlayer drawn) {
        Teams teams = Albedo.currentPolicy().teams();
        EntityPlayer self = Game.player();
        team = teams.isOn() ? teams.shown(teamColor(drawn), teamColor(self), drawn == self) : null;
        player = team == null ? null : drawn;
        last = bound = null;
    }

    /** The same for the first-person arm, whose skin the game binds before it calls the player renderer. */
    public static void beginArm(AbstractClientPlayer drawn) {
        begin(drawn);
        if (player != null) textures().bindTexture(drawn.getLocationSkin());
    }

    public static void end() {
        player = null;
    }

    /** The texture to bind in place of {@code location}. */
    public static ResourceLocation texture(ResourceLocation location) {
        if (player == null || location == null) return location;
        if (location != last) {
            bound = find(location);
            last = location;
        }
        return bound;
    }

    private static ResourceLocation find(ResourceLocation location) {
        String name = name(location);
        boolean ownSkin = location.equals(player.getLocationSkin());
        // A head that the player wears or holds has the skin of someone else.
        boolean otherSkin = !ownSkin && TextureClassifier.isPlayerSkin(TextureClassifier.classify(name));
        ResourceLocation copy = otherSkin ? null : Albedo.teamTexture(COPIES, name, team);
        if (copy == null) return location;
        DevMode.hookRan(ownSkin ? LegacyHooks.TEAM_SKIN : LegacyHooks.TEAM_ARMOR);
        return copy;
    }

    /** The color to multiply the armor texture that the game bound last with, which is white for a copy of dyed leather. */
    public static int dye(int color) {
        if (player == null || bound == last || color == -1) return color; // 1.8.9: -1 is armor without dye
        DevMode.hookRan(LegacyHooks.TEAM_DYE);
        return 0xFFFFFF;
    }

    private static TeamColor teamColor(EntityPlayer p) {
        // The player of a menu can have no world, and so no scoreboard.
        if (p == null || p.getEntityWorld() == null || p.getTeam() == null) return null;
        // The color of the team itself colors no name in these versions.
        return TeamColor.of(p.getUniqueID(), null, TeamColor.after(null, Game.prefix(p.getTeam())));
    }

    /** The name that the core has for a texture. */
    private static String name(ResourceLocation location) {
        ITextureObject texture = textures().getTexture(location);
        String name = texture instanceof ThreadDownloadImageData ? ((DownloadedTextureUpload.State) texture).albedo$name() : null;
        return name == null ? location.toString() : name;
    }

    private static TextureManager textures() {
        return Minecraft.getMinecraft().getTextureManager();
    }

    /** The slots use the same locations again, because 1.8.9 keeps the entry of a deleted texture for ever. */
    private static final class Backend implements TeamTextures.Backend<ResourceLocation> {
        @Override
        public ResourceLocation make(int slot, PixelBuffer.Heap pixels) {
            ResourceLocation location = new ResourceLocation(Albedo.MOD_ID, "team/" + slot);
            textures().loadTexture(location, new DynamicTexture(BufferedImagePixels.toImage(pixels)));
            return location;
        }

        @Override
        public void free(ResourceLocation location) {
            textures().deleteTexture(location);
        }
    }
}

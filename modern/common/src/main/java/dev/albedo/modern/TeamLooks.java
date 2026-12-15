package dev.albedo.modern;

import dev.albedo.core.Albedo;
import dev.albedo.core.FrameMemo;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;
import dev.albedo.core.texture.TeamDyes;
import dev.albedo.core.texture.TeamTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;

import java.util.Optional;

/** The team copies of the textures that players wear, as textures of the game, for the player that draws now; all on the render thread. */
final class TeamLooks {
    private static final TeamTextures<Object> COPIES = new TeamTextures<>(new Backend());
    /** The team look of the player whose armor or elytra draws now, or null. */
    private static TeamColor wearer;
    private static final TeamDyes<Object> DYES = new TeamDyes<>();
    /** The skin, each armor piece and the wings ask for the team of the same player in each frame. */
    private static final FrameMemo<Player, TeamColor> COLORS = new FrameMemo<>(TeamLooks::teamColor);

    private TeamLooks() {}

    /** The only place that makes and frees copies: no render state of this frame draws after it, and those of the next frame do not exist. */
    static void frameEnd() {
        wear(null);
        COLORS.clear();
        Albedo.updateTeams(COPIES);
    }

    /** The team whose look a player gets now, or null. */
    static TeamColor shown(AbstractClientPlayer player) {
        Teams teams = Albedo.currentPolicy().teams();
        Minecraft mc = Minecraft.getInstance();
        // Other mods can ask for a skin on other threads.
        if (!teams.isOn() || !mc.isSameThread()) return null;
        return teams.shown(COLORS.get(player), mc.player == null ? null : COLORS.get(mc.player), player == mc.player);
    }

    private static TeamColor teamColor(Player player) {
        if (!(player.getTeam() instanceof PlayerTeam)) return null;
        PlayerTeam team = (PlayerTeam) player.getTeam();
        TeamColor[] prefix = {null};
        team.getPlayerPrefix().visit((style, text) -> {
            TeamColor start = style.getColor() == null ? prefix[0] : TeamColor.ofRgb(style.getColor().getValue());
            prefix[0] = TeamColor.after(start, text);
            return Optional.empty();
        }, Style.EMPTY);
        //? if >=26.2 {
        Integer rgb = team.getColor().map(net.minecraft.world.scores.TeamColor::rgb).orElse(null);
        //?} else {
        /*Integer rgb = team.getColor().getColor(); // null for RESET, the default
        *///?}
        return TeamColor.of(player.getUUID(), rgb == null ? null : TeamColor.ofRgb(rgb), prefix[0]);
    }

    /** The location of the copy of a texture for a team, or the same location while there is none. */
    static <T> T texture(T location, TeamColor team) {
        T copy = copy(location, team);
        return copy == null ? location : copy;
    }

    @SuppressWarnings("unchecked") // both have the location class of the game version
    private static <T> T copy(T location, TeamColor team) {
        return location == null ? null : (T) Albedo.teamTexture(COPIES, String.valueOf(location), team);
    }

    /** The player whose armor or elytra draws next, or null for another entity and at the end of the draw. */
    static void wear(AbstractClientPlayer player) {
        DYES.end();
        wearer = player == null ? null : shown(player);
    }

    static boolean worn() {
        return wearer != null;
    }

    static <T> T armor(T location) {
        return DYES.texture(location, copy(location, wearer));
    }

    static int dye(Object layer, int color) {
        return DYES.dye(wearer, layer, color);
    }

    private static final class Backend implements TeamTextures.Backend<Object> {
        @Override
        public Object make(int slot, PixelBuffer.Heap pixels) {
            return TextureUploads.register("team/" + slot, pixels);
        }

        @Override
        public void free(Object id) {
            TextureUploads.close(id);
            DYES.freed(id);
        }
    }
}

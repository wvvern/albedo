package dev.albedo.core.texture;

import dev.albedo.core.config.TeamColor;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The dye of armor on players with a team look, for the versions that ask for the dye of a piece before its texture. A team copy
 * has its color already, so the dye must be white on it, and only on it. A piece therefore draws with its copy from the second
 * draw on that has one, and until then keeps both its texture and its dye. Only the texture right after the dye belongs to it.
 *
 * @param <T> the texture of the adapter
 */
public final class TeamDyes<T> {
    /**
     * The copy that each dyed layer had in its last draw, by the layer object: the layers of leather leggings and of a leather
     * chestplate are equal, but have different textures.
     */
    private final Map<TeamColor, Map<Object, T>> undyed = new EnumMap<TeamColor, Map<Object, T>>(TeamColor.class);
    private TeamColor team;
    /** The layer whose texture the game asks for next, or null. */
    private Object layer;

    /**
     * The color to multiply the next texture with.
     *
     * @param layer the object that the game has for the dyed layer in each draw
     */
    public int dye(TeamColor team, Object layer, int color) {
        this.team = team;
        this.layer = layer;
        return layers(team).containsKey(layer) ? -1 : color;
    }

    /** The texture to draw with, from the one of the game and its copy, or null when it has none now. */
    public <S extends T> S texture(S own, S copy) {
        boolean ready = true; // a texture with no dye before it
        if (layer != null) {
            ready = copy == null ? layers(team).remove(layer) != null : layers(team).put(layer, copy) != null;
            layer = null;
        }
        return ready && copy != null ? copy : own;
    }

    /** Ends the armor of a player, so that a dye with no texture after it has no effect on the next player. */
    public void end() {
        layer = null;
    }

    /** Forgets a copy that its owner frees, so that no layer loses its dye for it. */
    public void freed(T copy) {
        for (Map<Object, T> layers : undyed.values()) layers.values().removeIf(copy::equals);
    }

    private Map<Object, T> layers(TeamColor team) {
        return undyed.computeIfAbsent(team, t -> new IdentityHashMap<Object, T>());
    }
}

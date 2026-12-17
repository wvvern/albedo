package dev.albedo.core.texture;

import dev.albedo.core.config.TeamColor;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;

public final class TeamDyes<T> {
    private final Map<TeamColor, Map<Object, T>> undyed = new EnumMap<TeamColor, Map<Object, T>>(TeamColor.class);
    private TeamColor team;
    private Object layer;

    public int dye(TeamColor team, Object layer, int color) {
        this.team = team;
        this.layer = layer;
        return layers(team).containsKey(layer) ? -1 : color;
    }

    public <S extends T> S texture(S own, S copy) {
        boolean ready = true; // a texture with no dye before it
        if (layer != null) {
            ready = copy == null ? layers(team).remove(layer) != null : layers(team).put(layer, copy) != null;
            layer = null;
        }
        return ready && copy != null ? copy : own;
    }

    public void end() {
        layer = null;
    }

    public void freed(T copy) {
        for (Map<Object, T> layers : undyed.values()) layers.values().removeIf(copy::equals);
    }

    private Map<Object, T> layers(TeamColor team) {
        return undyed.computeIfAbsent(team, t -> new IdentityHashMap<Object, T>());
    }
}

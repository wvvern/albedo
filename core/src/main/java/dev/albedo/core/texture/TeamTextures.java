package dev.albedo.core.texture;

import dev.albedo.core.DevMode;
import dev.albedo.core.PixelBuffer;
import dev.albedo.core.config.Appearance;
import dev.albedo.core.config.TeamColor;
import dev.albedo.core.config.Teams;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Queue;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Copies of the textures that players wear, one for each team color that the game draws a texture in, painted from its original.
 * This class decides when a copy is made and freed, and the adapter binds it in place of the texture for the draw at hand.
 *
 * @param <T> the texture of the adapter
 */
public final class TeamTextures<T> {
    /** Makes and frees the copies, on the render thread before the frame draws anything. */
    public interface Backend<T> {
        /** @param slot the lowest number that no live copy has, for a location that later copies use again */
        T make(int slot, PixelBuffer.Heap pixels);

        void free(T texture);
    }

    private static final class Copy<T> {
        final TextureStore.Entry source;
        final TeamColor team;
        /** Null until the copy is painted, and then at {@code slot}. */
        T texture;
        int slot;
        /** Whether a draw asked for the copy since the last sweep. */
        boolean used;

        Copy(TextureStore.Entry source, TeamColor team) {
            this.source = source;
            this.team = team;
        }
    }

    /** A frame paints at least one copy, and no more after this time, so that a full lobby does not stop the game. */
    static final long PAINT_NANOS = 2000000;
    /** The most bytes of pixels of all copies, which only resource packs with very large armor textures reach. */
    static final long MAX_BYTES = 64L << 20;
    static final long SWEEP_MS = 10000;

    private final Backend<T> backend;
    private final LongSupplier nanos;
    /** By the kept original, which a reload or a new download replaces, so that the copies of the old one go unused. */
    private final Map<TextureStore.Entry, Map<TeamColor, Copy<T>>> copies = new HashMap<TextureStore.Entry, Map<TeamColor, Copy<T>>>();
    private final Queue<Copy<T>> waiting = new ArrayDeque<Copy<T>>();
    private final BitSet slots = new BitSet();
    private Teams painted = Teams.OFF;
    private long bytes, sweptAt;

    public TeamTextures(Backend<T> backend) {
        this(backend, System::nanoTime);
    }

    TeamTextures(Backend<T> backend, LongSupplier nanos) {
        this.backend = backend;
        this.nanos = nanos;
    }

    /**
     * The copy of a texture in the look of a team, or null when the game draws its own texture: a texture that the store does not
     * keep, that players do not wear, that the filter leaves out or that its own look hides, and the first frame of a new copy.
     */
    public T get(TextureStore store, String name, TeamColor team) {
        TextureStore.Entry source = store.entry(name);
        if (source == null || source.part == null || !painted.has(source.part) || source.hidden()) return null;
        Copy<T> copy = copies.computeIfAbsent(source, s -> new EnumMap<TeamColor, Copy<T>>(TeamColor.class))
                .computeIfAbsent(team, t -> {
                    Copy<T> next = new Copy<T>(source, t);
                    waiting.add(next);
                    return next;
                });
        copy.used = true;
        return copy.texture;
    }

    /** Frees the copies that the settings changed or no draw used for a while, and paints some of the new ones. */
    public void update(Teams teams, long nowMs, BiConsumer<String, Throwable> warn) {
        if (!teams.equals(painted)) {
            Teams before = painted;
            painted = teams;
            freeIf(c -> !teams.isOn() || !teams.has(c.source.part) || !teams.lookOf(c.team).equals(before.lookOf(c.team)));
        }
        if (nowMs - sweptAt >= SWEEP_MS) {
            sweptAt = nowMs;
            freeIf(c -> !c.used);
            for (Map<TeamColor, Copy<T>> teamCopies : copies.values()) for (Copy<T> c : teamCopies.values()) c.used = false;
        }
        long start = nanos.getAsLong();
        while (!waiting.isEmpty() && bytes < MAX_BYTES) {
            Copy<T> copy = waiting.remove();
            try {
                paint(copy);
            } catch (RuntimeException | OutOfMemoryError e) { // the copy stays without a texture, so nothing tries again in each frame
                warn.accept("Cannot make the " + copy.team.key() + " team look of " + copy.source.layout.key(), e);
            }
            if (nanos.getAsLong() - start >= PAINT_NANOS) break;
        }
    }

    private void paint(Copy<T> copy) {
        PixelBuffer.Heap pixels = copy.source.original.copy();
        Appearance look = painted.lookOf(copy.team);
        copy.source.layout.paint(Collections.singletonList(look), pixels, false);
        int slot = slots.nextClearBit(0);
        copy.texture = backend.make(slot, pixels);
        copy.slot = slot;
        slots.set(slot);
        bytes += copy.source.bytes();
        if (DevMode.enabled()) DevMode.hooks().teamPainted(copy.team, copy.source.part, copy.source.layout.key().toString(), look, pixels);
    }

    private void freeIf(Predicate<Copy<T>> unwanted) {
        for (Iterator<Map<TeamColor, Copy<T>>> it = copies.values().iterator(); it.hasNext(); ) {
            Map<TeamColor, Copy<T>> teams = it.next();
            teams.values().removeIf(copy -> unwanted.test(copy) && free(copy));
            if (teams.isEmpty()) it.remove();
        }
    }

    private boolean free(Copy<T> copy) {
        waiting.remove(copy);
        if (copy.texture != null) {
            backend.free(copy.texture);
            slots.clear(copy.slot);
            bytes -= copy.source.bytes();
        }
        return true;
    }
}
